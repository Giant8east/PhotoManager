/** 相册同步入口，边遍历边提交扫描任务，完成整棵目录树后才清理消失的相册。 */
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
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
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
 * 目录发现与相册扫描并行进行。同步入口只等待本轮提交的任务，
 * 删除与同步抢同一个文件夹时，仍由调度器的路径占用决定执行顺序。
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
        // 触发：扫描根被移走或存储卡掉线时，保留原有索引，继续同步其他根目录。
        if (!File(normalizedRoot).isDirectory) {
            Log.e("SyncManager", "[BENCH] walk=skipped reason=root_unavailable")
            return@withContext
        }
        val directories: Set<String>
        val handles = ArrayList<Deferred<TaskResult>>()
        val walkEndMs: Long
        val results: List<TaskResult>
        try {
            directories = directoryScanner.walkDirectories(normalizedRoot) { directory ->
                handles.add(scheduler.enqueue(FolderTask(directory, TaskKind.SCAN_REFRESH)))
            }
            walkEndMs = SystemClock.elapsedRealtime()
            // 遍历时已有任务在并发执行，这里只能测到遍历结束后剩下的等待。
            results = handles.awaitAll()
        } catch (error: Exception) {
            // 遍历失败或同步取消时，撤销尚未执行的刷新任务，异常交给 SyncManager 处理。
            withContext(NonCancellable) {
                scheduler.cancelPending(TaskKind.SCAN_REFRESH)
            }
            throw error
        }
        val tasksEndMs = SystemClock.elapsedRealtime()
        val vanished = unindexVanished(normalizedRoot, directories)
        val endMs = SystemClock.elapsedRealtime()
        Log.e("SyncManager", "[BENCH] wallMs=${endMs - startMs} walkMs=${walkEndMs - startMs}" +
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

    /** 仅在本轮遍历成功后，用完整的规范路径集合清理消失的相册。 */
    private suspend fun unindexVanished(root: String, onDisk: Set<String>): Int {
        val stalePaths = albumDao
            .queryAlbumPathsUnderPath(root, LocalPaths.childPrefix(root))
            .filter { it !in onDisk }
        for (path in stalePaths) {
            albumDao.deleteAlbumByPath(path)
        }
        return stalePaths.size
    }
}
