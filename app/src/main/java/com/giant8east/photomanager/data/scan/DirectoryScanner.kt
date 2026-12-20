/** 本地目录扫描器：扫描单层图片或遍历目录树；路径运算与 SAF 解析见 util/LocalPaths 与 SafPathResolver。 */
package com.giant8east.photomanager.data.scan

import android.content.Context
import android.util.Log
import com.giant8east.photomanager.R
import com.giant8east.photomanager.data.database.PhotoEntity
import com.giant8east.photomanager.data.media.PhotoFormat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.attribute.BasicFileAttributes
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** 单次目录扫描的结果；[photos] 是本层图片，[children] 是磁盘上的子目录，[isHidden] 表示本层存在 `.nomedia`。 */
internal data class ScannedAlbum(
    val path: String,
    val name: String,
    val modifiedAt: String?,
    val photos: List<PhotoEntity>,
    val totalSizeBytes: Long,
    val children: List<File>,
    val isHidden: Boolean
)

class DirectoryScanner @Inject constructor(
    @ApplicationContext private val context: Context
) {
    /** 只读取单个目录的最后修改时间（不枚举子文件）；目录不存在返回 null。 */
    internal suspend fun readDirectoryModifiedAt(directory: File): String? {
        val attributes = try {
            withContext(Dispatchers.IO) {
                Files.readAttributes(directory.toPath(), BasicFileAttributes::class.java)
            }
        } catch (_: NoSuchFileException) {
            return null
        }
        check(attributes.isDirectory) { context.getString(R.string.path_not_directory, directory.path) }
        return formatEpochMillis(attributes.lastModifiedTime().toMillis())
    }

    /**
     * 扫描已规范化绝对路径的单个目录，包含隐藏项；明确不存在时返回 null。
     *
     * - [existingPhotos] 非空时（增量同步）：命中同名已存在图片直接复用库内元数据，跳过 `stat` 与动图文件头读取；
     * - 未命中（新图片或手动全量刷新）：用单次 `Files.readAttributes` 一次性读取类型、大小与修改时间，
     *   将 Android 11+ FUSE 上每文件 4 次 `stat` 合并为 1 次。
     */
    internal suspend fun scanAlbum(
        directory: File,
        existingPhotos: Map<String, PhotoEntity> = emptyMap()
    ): ScannedAlbum? {
        val attributes = try {
            withContext(Dispatchers.IO) {
                Files.readAttributes(directory.toPath(), BasicFileAttributes::class.java)
            }
        } catch (_: NoSuchFileException) {
            return null
        }
        check(attributes.isDirectory) { context.getString(R.string.path_not_directory, directory.path) }
        val dirPath = directory.path
        val dirName = directory.name.ifEmpty { dirPath }
        val entries = directory.listFiles() ?: error(context.getString(R.string.directory_read_failed, dirPath))
        val children = mutableListOf<File>()
        val photos = mutableListOf<PhotoEntity>()
        var totalSize = 0L
        var hasNoMedia = false

        for (entry in entries) {
            currentCoroutineContext().ensureActive()
            val entryName = entry.name
            val photoPath = if (dirPath == "/") "/$entryName" else "$dirPath/$entryName"
            val reused = existingPhotos[photoPath]
            if (reused != null) {
                totalSize += reused.sizeBytes ?: 0L
                photos += reused
                continue
            }

            val entryAttrs = try {
                Files.readAttributes(entry.toPath(), BasicFileAttributes::class.java)
            } catch (_: NoSuchFileException) {
                continue
            }
            if (entryAttrs.isDirectory) {
                children += entry
            } else if (entryAttrs.isRegularFile && entryName == NO_MEDIA_FILE_NAME) {
                hasNoMedia = true
            } else if (entryAttrs.isRegularFile && isImageFile(entry)) {
                val size = entryAttrs.size()
                totalSize += size
                val format = PhotoFormat.fromFileName(entryName)
                val isAnimated = format == PhotoFormat.GIF ||
                    (format in ANIMATED_CANDIDATE_FORMATS && PhotoFormat.isAnimatedImage(entry))
                photos += PhotoEntity(
                    albumId = 0,
                    name = entryName,
                    contentUri = photoPath,
                    modifiedAt = formatEpochMillis(entryAttrs.lastModifiedTime().toMillis()),
                    sizeBytes = size,
                    isAnimated = isAnimated
                )
            }
        }
        return ScannedAlbum(
            path = dirPath,
            name = dirName,
            modifiedAt = formatEpochMillis(attributes.lastModifiedTime().toMillis()),
            photos = photos.sortedBy { it.name },
            totalSizeBytes = totalSize,
            children = children.sortedBy { it.name },
            isHidden = hasNoMedia
        )
    }

    /** 多路读取目录，单独一个协程按发现顺序入队，全部入队后才交付路径集合。 */
    suspend fun walkDirectories(
        rootPath: String,
        onDirectory: suspend (String) -> Unit
    ): Set<String> = coroutineScope {
        val startedNs = System.nanoTime()
        // 只排队已有的路径引用。直接在遍历协程内争抢调度器的锁，会让入队等待后续读盘。
        val discovered = Channel<String>(Channel.UNLIMITED)
        val enqueueTime = async {
            var elapsedNs = 0L
            for (path in discovered) {
                ensureActive()
                val start = System.nanoTime()
                onDirectory(path)
                elapsedNs += System.nanoTime() - start
            }
            elapsedNs
        }
        val walk = enumerateDirectories(
            rootPath = rootPath,
            parallelism = WALK_PARALLELISM,
            onProgress = { count ->
                if (count % 500 == 0) {
                    Log.e("SyncManager", "[BENCH] walk=progress workers=$WALK_PARALLELISM dirs=$count" +
                        " elapsedMs=${(System.nanoTime() - startedNs) / 1_000_000}")
                }
            },
            directoryReadError = { path -> context.getString(R.string.directory_read_failed, path) },
            onDirectory = { path -> discovered.send(path) }
        )
        val walkEndNs = System.nanoTime()
        discovered.close()
        val enqueueSumNs = enqueueTime.await()
        Log.e("SyncManager", "[BENCH] walk=done workers=$WALK_PARALLELISM dirs=${walk.paths.size}" +
            " entries=${walk.entryCount} elapsedMs=${(walkEndNs - startedNs) / 1_000_000}" +
            " listSumMs=${walk.listSumNs / 1_000_000} normalizeSumMs=${walk.normalizeSumNs / 1_000_000}" +
            " childrenSumMs=${walk.childrenSumNs / 1_000_000} enqueueSumMs=${enqueueSumNs / 1_000_000}" +
            " enqueueTailMs=${(System.nanoTime() - walkEndNs) / 1_000_000}")
        walk.paths
    }

    // companion object 中的成员由类共享，const val 表示编译期常量。
    private companion object {
        const val WALK_PARALLELISM = 8
        const val NO_MEDIA_FILE_NAME = ".nomedia"

        val ANIMATED_CANDIDATE_FORMATS = setOf(
            PhotoFormat.WEBP,
            PhotoFormat.HEIC,
            PhotoFormat.HEIF,
            PhotoFormat.AVIF
        )

        /** 扫描只按扩展名识别类型，与删除器共用 [PhotoFormat] 作为唯一口径，不预解码或过滤零字节、损坏及透明图片。 */
        fun isImageFile(file: File): Boolean =
            PhotoFormat.fromFileName(file.name) != PhotoFormat.OTHER

        fun formatEpochMillis(millis: Long): String? =
            millis.takeIf { it > 0L }?.let(Instant::ofEpochMilli)?.toString()
    }
}
