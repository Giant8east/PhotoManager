/** 相册同步入口：先列出整棵目录树，再把每个文件夹排成扫描任务，最后清掉磁盘上已不存在的记录。 */
package com.giant8east.photomanager.data.album

import android.os.SystemClock
import android.util.Log
import com.giant8east.photomanager.data.database.AlbumDao
import com.giant8east.photomanager.data.scan.DirectoryScanner
import com.giant8east.photomanager.data.task.FolderTask
import com.giant8east.photomanager.data.task.FolderTaskScheduler
import com.giant8east.photomanager.data.task.TaskKind
import com.giant8east.photomanager.data.task.TaskResult
import com.giant8east.photomanager.util.LocalPaths
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext

/** 单相册刷新的结果：区分仍有效、已无图移除、被同路径高优先级任务让位与扫描失败。 */
sealed interface RefreshAlbumResult {
    data object Updated : RefreshAlbumResult
    data object Removed : RefreshAlbumResult
    data object Cancelled : RefreshAlbumResult
    data class Failed(val message: String?) : RefreshAlbumResult
}

/**
 * 同步的唯一入口，分三个阶段，各管一件事：
 * 1. 遍历：只列出目录清单（[DirectoryScanner.collectDirectories]），不写库；
 * 2. 扫描：一个目录一个 [TaskKind.SCAN_REFRESH] 任务，任务之间平级，谁先跑都行；
 * 3. 清理：清单里没有、数据库里还留着的路径，说明目录已经被删掉了，直接删记录。
 *
 * 这样调度器只需要"入队 + 返回句柄"，同步入口只等待自己这一批句柄全部结束（不依赖全局队列空），
 * 删除与同步抢同一个文件夹时，仍由调度器的路径占用决定谁先来，而不是各写各的。
 */
@Singleton
class AlbumSyncData @Inject constructor(
    private val albumDao: AlbumDao,
    private val directoryScanner: DirectoryScanner,
    private val scheduler: FolderTaskScheduler
) {
    /** 同步一个扫描根目录：边遍历目录树边入队并发扫描 → 等待全部完成 → 清理消失的记录。 */
    suspend fun syncDirectory(rootPath: String) = withContext(Dispatchers.IO) {
        val startMs = SystemClock.elapsedRealtime()
        val normalizedRoot = LocalPaths.normalize(rootPath)
        val directories = ArrayList<String>()
        val handles = ArrayList<Deferred<TaskResult>>()
        val walkEndMs: Long
        val results: List<TaskResult>
        try {
            // 边遍历边入队：发现第一个目录即唤醒 DATA 车道 4 worker 并行扫描，与 DFS 遍历流水线重叠
            directoryScanner.walkDirectories(normalizedRoot) { directory ->
                directories.add(directory)
                handles.add(scheduler.enqueue(FolderTask(directory, TaskKind.SCAN_REFRESH)))
            }
            walkEndMs = SystemClock.elapsedRealtime()
            // 遍历时已有任务在并发执行，这里只能测到遍历结束后剩下的等待。
            results = handles.awaitAll()
        } catch (cancelled: CancellationException) {
            // 无论在遍历中途还是等待中途被取消，都立刻清掉调度器队列里积压的 SCAN_REFRESH
            withContext(NonCancellable) {
                scheduler.cancelPending(TaskKind.SCAN_REFRESH)
            }
            throw cancelled
        }
        val tasksEndMs = SystemClock.elapsedRealtime()
        val vanished = unindexVanished(normalizedRoot, directories)
        val endMs = SystemClock.elapsedRealtime()
        Log.e("SyncManager", "[BENCH] 1590b3d wallMs=${endMs - startMs} walkMs=${walkEndMs - startMs}" +
            " tailWaitMs=${tasksEndMs - walkEndMs} cleanupMs=${endMs - tasksEndMs}" +
            " dirs=${directories.size} enqueued=${handles.size} done=${results.count { it is TaskResult.Done }}" +
            " skipped=${results.count { it == TaskResult.Skipped }} failed=${results.count { it is TaskResult.Failed }}" +
            " cancelled=${results.count { it == TaskResult.Cancelled }} vanished=$vanished")
        Unit
    }

    /** 单相册刷新入口：走高优即时扫描，把调度器结果翻译成调用方可区分的四态结果。 */
    suspend fun refreshAlbum(path: String): RefreshAlbumResult {
        val task = FolderTask(LocalPaths.normalize(path), TaskKind.SCAN_IMMEDIATE)
        return when (val result = scheduler.enqueue(task).await()) {
            is TaskResult.Done -> RefreshAlbumResult.Updated
            TaskResult.Skipped -> RefreshAlbumResult.Removed
            TaskResult.Cancelled -> RefreshAlbumResult.Cancelled
            is TaskResult.Failed -> RefreshAlbumResult.Failed(result.message)
        }
    }

    /**
     * 移除一个扫描根在索引里的全部记录，等任务真正执行完再返回。
     *
     * 只删记录、不碰文件，所以用 [TaskKind.UNINDEX]（子树占用）：它会把同一路径下排队中的扫描
     * 任务作废，避免扫描把刚删掉的记录又写回来。
     */
    suspend fun unindexDirectory(path: String) {
        val task = FolderTask(LocalPaths.normalize(path), TaskKind.UNINDEX)
        scheduler.enqueue(task).await()
    }

    /**
     * 删掉"目录已经不存在、数据库里还留着"的记录。
     *
     * 目录清单是本次遍历的快照，清单里没有的相册路径只可能是磁盘上已经删掉的，
     * 所以这里能一次清干净整棵子树，不用每个文件夹各对一遍。
     *
     * 清单为空说明根目录本身没读到（被删掉、存储卡掉线或权限抖动）：这时一条记录都不动。
     * 相册记录里带着收藏、分组、排序和阅读位置，误删比留下几条陈旧记录代价大得多；
     * 真的删掉扫描根目录时走的是 SyncManager 的移除流程，不靠这里兜底。
     */
    private suspend fun unindexVanished(root: String, directories: List<String>): Int {
        if (directories.isEmpty()) return 0

        val onDisk = directories.toHashSet()
        val stalePaths = albumDao
            .queryAlbumPathsUnderPath(root, LocalPaths.childPrefix(root))
            .filter { it !in onDisk }
        for (path in stalePaths) {
            albumDao.deleteAlbumByPath(path)
        }
        return stalePaths.size
    }
}
