/** 相册与分组元数据备份：将分组、收藏、自定义排序与阅读进度导出为 JSON 或从 JSON 恢复。 */
package com.giant8east.photomanager.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.giant8east.photomanager.data.database.AlbumEntity
import com.giant8east.photomanager.data.database.GroupEntity
import com.giant8east.photomanager.data.database.PhotoDatabase
import com.giant8east.photomanager.util.LocalPaths
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class MetadataBackupPayload(
    val version: Int = CURRENT_VERSION,
    val exportedAt: String,
    val groups: List<GroupBackupItem>,
    val albums: List<AlbumBackupItem>
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

@Serializable
data class GroupBackupItem(
    val name: String,
    val sortOrder: Long
)

@Serializable
data class AlbumBackupItem(
    val albumPath: String,
    val groupName: String? = null,
    val isFavorite: Boolean = false,
    val sortOrder: Long = 0L,
    val favoriteSortOrder: Long = 0L,
    val lastViewedPhotoIndex: Int = 0
)

data class BackupExportResult(
    val groupCount: Int,
    val albumCount: Int
)

data class BackupImportResult(
    val createdGroups: Int,
    val restoredAlbums: Int,
    val skippedAlbums: Int
)

@Singleton
class MetadataBackupData @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: PhotoDatabase
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** 将当前全部分组与相册元数据序列化为 JSON 写入用户选定的文档 Uri。 */
    suspend fun exportToUri(uri: Uri): BackupExportResult = withContext(Dispatchers.IO) {
        val groups = database.groupDao().queryGroups()
        val albums = database.albumDao().queryAllAlbums()
        val groupNameById = groups.associate { it.id to it.name }

        val payload = MetadataBackupPayload(
            exportedAt = Instant.now().toString(),
            groups = groups.map { GroupBackupItem(name = it.name, sortOrder = it.sortOrder) },
            albums = albums.map { album ->
                AlbumBackupItem(
                    albumPath = LocalPaths.normalize(album.albumPath),
                    // 等价于 if (album.groupId != null) groupNameById[album.groupId] else null
                    groupName = album.groupId?.let { groupNameById[it] },
                    isFavorite = album.isFavorite,
                    sortOrder = album.sortOrder,
                    favoriteSortOrder = album.favoriteSortOrder,
                    lastViewedPhotoIndex = album.lastViewedPhotoIndex
                )
            }
        )

        val encoded = json.encodeToString(payload)
        val output = requireNotNull(context.contentResolver.openOutputStream(uri)) {
            "无法打开备份写入流：$uri"
        }
        output.use { stream ->
            stream.write(encoded.toByteArray(Charsets.UTF_8))
            stream.flush()
        }
        BackupExportResult(groupCount = groups.size, albumCount = albums.size)
    }

    /**
     * 从 JSON 备份恢复分组与相册元数据。
     *
     * 按分组名匹配/补建分组，再按规范化相册路径匹配当前库内相册，仅恢复已导入相册的分组、
     * 收藏、排序与阅读进度，不伪造磁盘上不存在的相册。
     */
    suspend fun importFromUri(uri: Uri): BackupImportResult = withContext(Dispatchers.IO) {
        val input = requireNotNull(context.contentResolver.openInputStream(uri)) {
            "无法打开备份读取流：$uri"
        }
        val raw = input.use { it.readBytes().toString(Charsets.UTF_8) }
        val payload = json.decodeFromString<MetadataBackupPayload>(raw)

        database.withTransaction {
            val groupDao = database.groupDao()
            val albumDao = database.albumDao()

            val existingGroups = groupDao.queryGroups()
            val groupIdByName = existingGroups.associate { it.name to it.id }.toMutableMap()
            var createdGroups = 0

            for (groupItem in payload.groups) {
                val trimmed = groupItem.name.trim()
                if (trimmed.isEmpty() || trimmed in groupIdByName) continue
                val newId = groupDao.insertGroup(
                    GroupEntity(
                        name = trimmed,
                        sortOrder = groupItem.sortOrder
                    )
                )
                groupIdByName[trimmed] = newId
                createdGroups++
            }

            val currentAlbumsByPath = albumDao.queryAllAlbums()
                .associateBy { LocalPaths.normalize(it.albumPath) }
            val toUpdate = mutableListOf<AlbumEntity>()
            var skippedAlbums = 0

            for (item in payload.albums) {
                val normalizedPath = LocalPaths.normalize(item.albumPath)
                val current = currentAlbumsByPath[normalizedPath]
                if (current == null) {
                    skippedAlbums++
                    continue
                }
                val targetGroupId = item.groupName?.trim()?.let { groupIdByName[it] }
                val updated = current.copy(
                    groupId = targetGroupId,
                    isFavorite = item.isFavorite,
                    sortOrder = item.sortOrder,
                    favoriteSortOrder = item.favoriteSortOrder,
                    lastViewedPhotoIndex = item.lastViewedPhotoIndex.coerceAtLeast(0)
                )
                if (updated != current) {
                    toUpdate += updated
                }
            }

            if (toUpdate.isNotEmpty()) {
                albumDao.updateAlbums(toUpdate)
            }

            BackupImportResult(
                createdGroups = createdGroups,
                restoredAlbums = payload.albums.size - skippedAlbums,
                skippedAlbums = skippedAlbums
            )
        }
    }
}
