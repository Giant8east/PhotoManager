/** 相册同步入口：先列出整棵目录树，再把每个文件夹排成扫描任务，最后清掉磁盘上已不存在的记录。 */
package com.giant8east.photomanager.data.album

import com.giant8east.photomanager.data.database.AlbumDao
import com.giant8east.photomanager.data.scan.DirectoryScanner
import com.giant8east.photomanager.data.task.FolderTask
import com.giant8east.photomanager.data.task.FolderTaskScheduler
import com.giant8east.photomanager.data.task.TaskKind
import com.giant8east.photomanager.data.task.TaskResult
import com.giant8east.photomanager.util.LocalPaths
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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
    /** 同步一个扫描根目录：1 次 SQL 预载快照 → 边遍历边并发 mtime 过滤入队 → 清理消失的记录。 */
    suspend fun syncDirectory(rootPath: String) = withContext(Dispatchers.IO) {
        val normalizedRoot = LocalPaths.normalize(rootPath)
        val existingSnapshots = albumDao
            .queryAlbumSyncSnapshotsUnderPath(normalizedRoot, LocalPaths.childPrefix(normalizedRoot))
            .associate { it.albumPath to it.modifiedAt }
        val visitedPaths = HashSet<String>()
        val mtimeGate = Semaphore(MTIME_CHECK_PARALLELISM)
        try {
            coroutineScope {
                directoryScanner.walkDirectories(normalizedRoot) { walked ->
                    visitedPaths.add(walked.path)
                    launch {
                        val action = mtimeGate.withPermit {
                            IncrementalSyncPlanner.decide(
                                walked = walked,
                                existingSnapshots = existingSnapshots,
                                readModifiedAt = { path -> directoryScanner.readDirectoryModifiedAt(File(path)) }
                            )
                        }
                        if (action == DirectorySyncAction.ENQUEUE_SCAN) {
                            scheduler.enqueue(FolderTask(walked.path, TaskKind.SCAN_REFRESH)).await()
                        }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            // 无论在遍历中途还是等待中途被取消，都立刻清掉调度器队列里积压的 SCAN_REFRESH
            withContext(NonCancellable) {
                scheduler.cancelPending(TaskKind.SCAN_REFRESH)
            }
            throw cancelled
        }
        unindexVanished(existingSnapshots.keys, visitedPaths)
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
    private suspend fun unindexVanished(existingPaths: Collection<String>, visitedPaths: Set<String>) {
        val stalePaths = IncrementalSyncPlanner.findVanishedPaths(existingPaths, visitedPaths)
        for (path in stalePaths) {
            albumDao.deleteAlbumByPath(path)
        }
    }

    private companion object {
        const val MTIME_CHECK_PARALLELISM = 8
    }
}
