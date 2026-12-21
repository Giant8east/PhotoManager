/** 相册标签 DAO：维护 `album_tags` 表的按相册全量替换与查询。 */
package com.giant8east.photomanager.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

/** 搜索栏标签自动补全候选，携带命中的相册数量。 */
data class TagSuggestionItem(
    val namespace: String,
    val value: String,
    val albumCount: Int
)

@Dao
interface AlbumTagDao {
    @Query("SELECT * FROM album_tags WHERE albumId = :albumId ORDER BY namespace ASC, value ASC")
    suspend fun queryTagsByAlbumId(albumId: Long): List<AlbumTagEntity>

    /** 批量查询一批相册的标签，避免局域网分页响应出现 N+1 查询。 */
    @Query("SELECT * FROM album_tags WHERE albumId IN (:albumIds) ORDER BY albumId ASC, namespace ASC, value ASC")
    suspend fun queryTagsByAlbumIds(albumIds: List<Long>): List<AlbumTagEntity>

    /** 按关键词前缀优先、相册数量降序查询指定分类的自动补全候选（不区分大小写）。 */
    @Query(
        """
        SELECT namespace, value, COUNT(DISTINCT albumId) AS albumCount
        FROM album_tags
        WHERE namespace = :namespace
          AND LOWER(value) LIKE '%' || LOWER(:keyword) || '%'
        GROUP BY namespace, value
        ORDER BY
          CASE WHEN LOWER(value) LIKE LOWER(:keyword) || '%' THEN 0 ELSE 1 END,
          albumCount DESC,
          value ASC
        LIMIT :limit
        """
    )
    suspend fun queryTagSuggestions(
        namespace: String,
        keyword: String,
        limit: Int = 40
    ): List<TagSuggestionItem>

    /** 跨全部命名空间（author/event/other）查询自动补全候选（前缀优先、相册数降序）。 */
    @Query(
        """
        SELECT namespace, value, COUNT(DISTINCT albumId) AS albumCount
        FROM album_tags
        WHERE LOWER(value) LIKE '%' || LOWER(:keyword) || '%'
        GROUP BY namespace, value
        ORDER BY
          CASE WHEN LOWER(value) LIKE LOWER(:keyword) || '%' THEN 0 ELSE 1 END,
          albumCount DESC,
          namespace ASC,
          value ASC
        LIMIT :limit
        """
    )
    suspend fun queryAllTagSuggestions(
        keyword: String,
        limit: Int = 40
    ): List<TagSuggestionItem>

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
