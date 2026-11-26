/** 相册标签 DAO：维护 `album_tags` 表的按相册全量替换与查询。 */
package com.giant8east.photomanager.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface AlbumTagDao {
    @Query("SELECT * FROM album_tags WHERE albumId = :albumId ORDER BY namespace ASC, value ASC")
    suspend fun queryTagsByAlbumId(albumId: Long): List<AlbumTagEntity>

    @Query("DELETE FROM album_tags WHERE albumId = :albumId")
    suspend fun deleteTagsByAlbumId(albumId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTags(tags: List<AlbumTagEntity>)

    @Transaction
    suspend fun replaceTagsForAlbum(albumId: Long, tags: List<AlbumTagEntity>) {
        deleteTagsByAlbumId(albumId)
        if (tags.isNotEmpty()) {
            insertTags(tags)
        }
    }
}
