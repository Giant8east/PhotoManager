/** 多合集目录原子拆分器：通过 Files.move 幂等归拢子目录，经调度器高优入库并继承原分组与收藏。 */
package com.giant8east.photomanager.data.split

import android.util.Log
import androidx.room.withTransaction
import com.giant8east.photomanager.data.database.PhotoDatabase
import com.giant8east.photomanager.data.media.ThumbGenerator
import com.giant8east.photomanager.data.task.FolderTask
import com.giant8east.photomanager.data.task.FolderTaskScheduler
import com.giant8east.photomanager.data.task.TaskKind
import com.giant8east.photomanager.data.task.TaskResult
import com.giant8east.photomanager.util.LocalPaths
import java.io.File
import java.io.IOException
import java.nio.file.Files
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext

data class FileMoveSummary(
    val createdDirectories: List<String>,
    val movedFiles: Int,
    val skippedExisting: Int,
    val failedFiles: Int
)

data class CollectionSplitResult(
    val splitCollections: Int,
    val movedFiles: Int,
    val skippedExisting: Int,
    val failedFiles: Int,
    val parentStillHasPhotos: Boolean
)

@Singleton
class CollectionSplitter @Inject constructor(
    private val database: PhotoDatabase,
    private val scheduler: FolderTaskScheduler
) {
    /**
     * 执行完整拆分：记录原分组与收藏 → 原子移动文件 → 经调度器高优重扫入库 → 新子相册继承分组与收藏。
     */
    suspend fun splitAlbum(
        plan: CollectionSplitPlan,
        includeSinglePage: Boolean,
        onCollectionProgress: (completedCollections: Int, movedFiles: Int, failedFiles: Int) -> Unit = { _, _, _ -> }
    ): CollectionSplitResult = withContext(Dispatchers.IO) {
        val parentPath = LocalPaths.normalize(plan.albumPath)
        val originalAlbum = database.albumDao().queryAlbumByPath(parentPath)
        val moveSummary = moveFiles(File(parentPath), plan, includeSinglePage, onCollectionProgress)

        // 先高优重扫所有新子目录与原目录，确保 Room 与磁盘完全对齐（并自动继承父目录作者标签）
        val childHandles = moveSummary.createdDirectories.map { childPath ->
            scheduler.enqueue(FolderTask(childPath, TaskKind.SCAN_IMMEDIATE))
        }
        val parentHandle = scheduler.enqueue(FolderTask(parentPath, TaskKind.SCAN_IMMEDIATE))
        childHandles.awaitAll()
        val parentResult = parentHandle.await()

        // 新拆出的子相册自动继承原画师目录的分组与收藏，避免拆分后掉回默认相册
        if (originalAlbum != null && (originalAlbum.groupId != null || originalAlbum.isFavorite)) {
            database.withTransaction {
                val albumDao = database.albumDao()
                val toUpdate = moveSummary.createdDirectories.mapNotNull { childPath ->
                    val child = albumDao.queryAlbumByPath(childPath) ?: return@mapNotNull null
                    child.copy(
                        groupId = originalAlbum.groupId,
                        isFavorite = originalAlbum.isFavorite,
                        favoriteSortOrder = if (originalAlbum.isFavorite) System.currentTimeMillis() else 0L
                    )
                }
                if (toUpdate.isNotEmpty()) {
                    albumDao.updateAlbums(toUpdate)
                }
            }
        }

        CollectionSplitResult(
            splitCollections = moveSummary.createdDirectories.size,
            movedFiles = moveSummary.movedFiles,
            skippedExisting = moveSummary.skippedExisting,
            failedFiles = moveSummary.failedFiles,
            parentStillHasPhotos = parentResult is TaskResult.Done
        )
    }

    companion object {
        private const val TAG = "CollectionSplitter"

        /**
         * 纯文件系统移动步骤（可独立 JVM 单测）：
         * 目标子目录已存在时直接复用，目标文件已存在时跳过不覆盖，确保中断重跑完全幂等。
         */
        internal fun moveFiles(
            parentDir: File,
            plan: CollectionSplitPlan,
            includeSinglePage: Boolean,
            onCollectionProgress: (completedCollections: Int, movedFiles: Int, failedFiles: Int) -> Unit = { _, _, _ -> }
        ): FileMoveSummary {
            val selected = plan.selectedGroups(includeSinglePage)
            val createdDirs = mutableListOf<String>()
            var movedFiles = 0
            var skippedExisting = 0
            var failedFiles = 0

            for (group in selected) {
                val targetDir = File(parentDir, group.targetSubdirName)
                if (!targetDir.isDirectory && !targetDir.mkdirs()) {
                    Log.e(TAG, "Failed to create split directory: ${targetDir.path}")
                    failedFiles += group.files.size
                    onCollectionProgress(createdDirs.size, movedFiles, failedFiles)
                    continue
                }
                createdDirs += LocalPaths.normalize(targetDir.path)

                for (source in group.files) {
                    if (!source.isFile) continue
                    val destination = File(targetDir, source.name)
                    if (destination.exists()) {
                        skippedExisting++
                        continue
                    }
                    try {
                        Files.move(source.toPath(), destination.toPath())
                        movedFiles++
                    } catch (error: IOException) {
                        failedFiles++
                        Log.e(TAG, "Failed to move ${source.path} -> ${destination.path}", error)
                    }
                }
                onCollectionProgress(createdDirs.size, movedFiles, failedFiles)
            }

            // 原目录拆分后首图可能已移走，删掉旧 .thumb 让后续扫描按需重建
            if (movedFiles > 0) {
                val oldThumb = File(parentDir, ThumbGenerator.THUMB_FILE_NAME)
                try {
                    Files.deleteIfExists(oldThumb.toPath())
                } catch (error: IOException) {
                    Log.w(TAG, "Failed to delete stale thumb ${oldThumb.path}", error)
                }
            }

            return FileMoveSummary(
                createdDirectories = createdDirs,
                movedFiles = movedFiles,
                skippedExisting = skippedExisting,
                failedFiles = failedFiles
            )
        }
    }
}
