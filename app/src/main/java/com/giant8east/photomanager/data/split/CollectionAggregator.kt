/** 相册聚合器：把多个选中相册目录内的图片原子移入同一目标目录，跳过 .thumb 与同名文件，移空后清理空目录并重扫入库。 */
package com.giant8east.photomanager.data.split

import android.util.Log
import androidx.room.withTransaction
import com.giant8east.photomanager.data.database.PhotoDatabase
import com.giant8east.photomanager.data.media.PhotoFormat
import com.giant8east.photomanager.data.media.ThumbGenerator
import com.giant8east.photomanager.data.task.FolderTask
import com.giant8east.photomanager.data.task.FolderTaskScheduler
import com.giant8east.photomanager.data.task.TaskKind
import com.giant8east.photomanager.util.LocalPaths
import java.io.File
import java.io.IOException
import java.nio.file.Files
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext

data class AggregateMoveSummary(
    val movedFiles: Int,
    val skippedExisting: Int,
    val failedFiles: Int,
    val removedEmptyDirs: Int
)

@Singleton
class CollectionAggregator @Inject constructor(
    private val database: PhotoDatabase,
    private val scheduler: FolderTaskScheduler
) {
    /**
     * 将 [sourceAlbumPaths] 下的图片聚合到 [targetPath]：
     * 1. 若目标目录尚不在 Room 且所有源相册属于同一分组，记录该分组以在重扫后继承；
     * 2. 原子移动图片，跳过隐藏/缩略图文件与同名冲突，清理彻底为空的源子目录；
     * 3. 经调度器高优重扫目标目录及所有源目录。
     */
    suspend fun aggregate(
        sourceAlbumPaths: List<String>,
        targetPath: String,
        onProgress: (completedDirs: Int, movedFiles: Int, skippedExisting: Int, failedFiles: Int, removedEmptyDirs: Int) -> Unit = { _, _, _, _, _ -> }
    ): AggregateMoveSummary = withContext(Dispatchers.IO) {
        val normalizedTarget = LocalPaths.normalize(targetPath)
        val normalizedSources = sourceAlbumPaths
            .map(LocalPaths::normalize)
            .distinct()
            .filter { it != normalizedTarget }
        if (normalizedSources.isEmpty()) {
            return@withContext AggregateMoveSummary(0, 0, 0, 0)
        }

        val albumDao = database.albumDao()
        val existingTarget = albumDao.queryAlbumByPath(normalizedTarget)
        val inheritedGroupId = if (existingTarget == null) {
            val sourceGroups = normalizedSources.mapNotNull { path -> albumDao.queryAlbumByPath(path) }
                .map { it.groupId }
                .distinct()
            if (sourceGroups.size == 1) sourceGroups.first() else null
        } else {
            null
        }

        val summary = moveFilesToTarget(
            sourceDirs = normalizedSources.map(::File),
            targetDir = File(normalizedTarget),
            onProgress = onProgress
        )

        val scanPaths = (normalizedSources + normalizedTarget).distinct()
        val handles = scanPaths.map { path ->
            scheduler.enqueue(FolderTask(path, TaskKind.SCAN_IMMEDIATE))
        }
        handles.awaitAll()

        if (existingTarget == null && inheritedGroupId != null) {
            database.withTransaction {
                val created = albumDao.queryAlbumByPath(normalizedTarget) ?: return@withTransaction
                albumDao.updateAlbums(listOf(created.copy(groupId = inheritedGroupId)))
            }
        }

        summary
    }

    companion object {
        private const val TAG = "CollectionAggregator"

        /** 若所有选中目录共享同一个直接父目录，则返回该父目录路径；否则返回 null。 */
        fun resolveCommonParent(albumPaths: List<String>): String? {
            if (albumPaths.isEmpty()) return null
            val parents = albumPaths
                .mapNotNull { File(LocalPaths.normalize(it)).parent }
                .distinct()
            return if (parents.size == 1) parents.first() else null
        }

        /**
         * 纯文件系统聚合移动（可独立 JVM 单测）：
         * - 忽略隐藏文件（含 `.thumb` / `.nomedia`）与非图片文件；
         * - 目标已存在同名文件时跳过不覆盖，避免丢图；
         * - 源目录仅剩 `.thumb` 时清理 `.thumb` 并删除空目录；若仍有其他文件则保留源目录。
         */
        internal fun moveFilesToTarget(
            sourceDirs: List<File>,
            targetDir: File,
            onProgress: (completedDirs: Int, movedFiles: Int, skippedExisting: Int, failedFiles: Int, removedEmptyDirs: Int) -> Unit = { _, _, _, _, _ -> }
        ): AggregateMoveSummary {
            if (!targetDir.isDirectory && !targetDir.mkdirs()) {
                Log.e(TAG, "Failed to create target directory: ${targetDir.path}")
                return AggregateMoveSummary(0, 0, sourceDirs.size, 0)
            }
            var completedDirs = 0
            var movedFiles = 0
            var skippedExisting = 0
            var failedFiles = 0
            var removedEmptyDirs = 0

            val targetCanonical = targetDir.canonicalPath
            for (sourceDir in sourceDirs) {
                if (!sourceDir.isDirectory || sourceDir.canonicalPath == targetCanonical) {
                    completedDirs++
                    onProgress(completedDirs, movedFiles, skippedExisting, failedFiles, removedEmptyDirs)
                    continue
                }
                val entries = sourceDir.listFiles()
                if (entries == null) {
                    failedFiles++
                    completedDirs++
                    onProgress(completedDirs, movedFiles, skippedExisting, failedFiles, removedEmptyDirs)
                    continue
                }

                for (entry in entries) {
                    if (!entry.isFile || entry.name.startsWith(".")) continue
                    if (PhotoFormat.fromFileName(entry.name) == PhotoFormat.OTHER) continue
                    val destination = File(targetDir, entry.name)
                    if (destination.exists()) {
                        skippedExisting++
                        continue
                    }
                    try {
                        Files.move(entry.toPath(), destination.toPath())
                        movedFiles++
                    } catch (error: IOException) {
                        failedFiles++
                        Log.e(TAG, "Failed to move ${entry.path} -> ${destination.path}", error)
                    }
                }

                // 仅当目录里已没有任何普通文件（最多只剩 .thumb）时，清理 .thumb 并删除空目录
                val remaining = sourceDir.listFiles().orEmpty()
                val onlyThumbLeft = remaining.all { it.isFile && it.name == ThumbGenerator.THUMB_FILE_NAME }
                if (onlyThumbLeft) {
                    for (thumb in remaining) {
                        try {
                            Files.deleteIfExists(thumb.toPath())
                        } catch (error: IOException) {
                            Log.w(TAG, "Failed to delete stale thumb ${thumb.path}", error)
                        }
                    }
                    if (sourceDir.delete()) {
                        removedEmptyDirs++
                    }
                }

                completedDirs++
                onProgress(completedDirs, movedFiles, skippedExisting, failedFiles, removedEmptyDirs)
            }

            if (movedFiles > 0) {
                val targetThumb = File(targetDir, ThumbGenerator.THUMB_FILE_NAME)
                try {
                    Files.deleteIfExists(targetThumb.toPath())
                } catch (error: IOException) {
                    Log.w(TAG, "Failed to delete stale target thumb ${targetThumb.path}", error)
                }
            }

            return AggregateMoveSummary(
                movedFiles = movedFiles,
                skippedExisting = skippedExisting,
                failedFiles = failedFiles,
                removedEmptyDirs = removedEmptyDirs
            )
        }
    }
}
