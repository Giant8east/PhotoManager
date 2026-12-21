/** 图片数据库访问对象，提供相册完整图片索引查询和同步写入。 */
package com.giant8east.photomanager.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PhotoDao {
    @Query("SELECT * FROM photos WHERE albumId = :albumId ORDER BY name ASC")
    suspend fun queryPhotosByAlbumId(albumId: Long): List<PhotoEntity>

    /** 共享媒体按 id 取单张图片。 */
    @Query("SELECT * FROM photos WHERE id = :id")
    suspend fun queryPhotoById(id: Long): PhotoEntity?

    @Query("SELECT * FROM photos WHERE albumId = :albumId ORDER BY name ASC")
    fun observePhotosQuery(albumId: Long): Flow<List<PhotoEntity>>

    @Query("DELETE FROM photos WHERE id IN (:ids)")
    suspend fun deletePhotosByIds(ids: List<Long>)

    @Insert
    suspend fun insertPhotos(photos: List<PhotoEntity>)

    @Update
    suspend fun updatePhotos(photos: List<PhotoEntity>)

    /** 批量标记已完成检测且确认是动图的记录。 */
    @Query("UPDATE photos SET isAnimated = 1, animatedChecked = 1 WHERE id IN (:ids)")
    suspend fun updatePhotosAnimatedTrue(ids: List<Long>)

    /** 批量标记已完成检测且确认是静态图的记录。 */
    @Query("UPDATE photos SET animatedChecked = 1 WHERE id IN (:ids)")
    suspend fun updatePhotosAnimatedChecked(ids: List<Long>)
}
