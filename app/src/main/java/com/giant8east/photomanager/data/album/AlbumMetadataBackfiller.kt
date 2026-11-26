/** 存量相册元数据与拼音索引一次性回填器：从 v13 升级后在后台补齐标题解析、标签表与拼音列。 */
package com.giant8east.photomanager.data.album

import android.util.Log
import androidx.room.withTransaction
import com.giant8east.photomanager.data.database.AlbumTagEntity
import com.giant8east.photomanager.data.database.PhotoDatabase
import com.giant8east.photomanager.data.parse.AlbumNameParser
import com.giant8east.photomanager.data.search.PinyinIndexBuilder
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class AlbumMetadataBackfiller @Inject constructor(
    private val database: PhotoDatabase,
    private val pinyinIndexBuilder: PinyinIndexBuilder
) {
    /** 仅处理 `searchPinyinFull` 与 `displayTitle` 均为空的存量相册；无待处理记录时立即返回。 */
    suspend fun backfillIfNeeded() = withContext(Dispatchers.IO) {
        val pending = database.albumDao().queryAlbumsNeedingMetadataBackfill()
        if (pending.isEmpty()) return@withContext

        val updatedAlbums = ArrayList<com.giant8east.photomanager.data.database.AlbumEntity>(pending.size)
        val tagEntries = ArrayList<Pair<Long, List<AlbumTagEntity>>>(pending.size)

        for (album in pending) {
            val parentDirName = File(album.albumPath).parentFile?.name
            val parsed = AlbumNameParser.parse(album.name, parentDirName = parentDirName)
            val tagValues = parsed.tags.map { it.value }.toTypedArray()
            val pinyin = pinyinIndexBuilder.build(album.name, parsed.displayTitle, *tagValues)
            updatedAlbums += album.copy(
                displayTitle = parsed.displayTitle,
                searchPinyinFull = pinyin.full,
                searchPinyinInitials = pinyin.initials
            )
            tagEntries += album.id to parsed.tags.map { tag ->
                AlbumTagEntity(albumId = album.id, namespace = tag.namespace, value = tag.value)
            }
        }

        database.withTransaction {
            database.albumDao().updateAlbums(updatedAlbums)
            val tagDao = database.albumTagDao()
            for ((albumId, tags) in tagEntries) {
                tagDao.replaceTagsForAlbum(albumId, tags)
            }
        }
        Log.i(TAG, "Backfilled metadata & pinyin index for ${updatedAlbums.size} albums")
    }

    private companion object {
        const val TAG = "AlbumMetadataBackfiller"
    }
}
