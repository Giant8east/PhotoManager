/** 相册数据库访问对象，提供主页相册查询和自定义排序更新。 */
package com.giant8east.photomanager.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

/** 增量同步用的轻量相册快照，一次批量查询替代逐目录 queryAlbumByPath。 */
data class AlbumSyncSnapshot(
    val albumPath: String,
    val modifiedAt: String?
)

@Dao
interface AlbumDao {
    @Transaction
    @Query("SELECT * FROM albums WHERE id = :albumId")
    fun observeAlbumDetailQuery(albumId: Long): Flow<AlbumDetailRecord?>

    @RawQuery(observedEntities = [AlbumEntity::class])
    fun observeAlbumQuery(query: SupportSQLiteQuery): Flow<List<AlbumEntity>>

    /** 共享视图的一次性查询；SQL */
    @RawQuery
    suspend fun queryAlbums(query: SupportSQLiteQuery): List<AlbumEntity>

    @Query("SELECT COUNT(*) FROM albums")
    fun observeValidAlbumCount(): Flow<Int>

    @Query("SELECT * FROM albums WHERE id = :albumId LIMIT 1")
    suspend fun queryAlbumById(albumId: Long): AlbumEntity?

    @Query("SELECT * FROM albums WHERE albumPath = :path LIMIT 1")
    suspend fun queryAlbumByPath(path: String): AlbumEntity?

    @Query("SELECT * FROM albums")
    suspend fun queryAllAlbums(): List<AlbumEntity>

    @Query("SELECT * FROM albums WHERE searchPinyinFull = '' AND displayTitle = ''")
    suspend fun queryAlbumsNeedingMetadataBackfill(): List<AlbumEntity>

    @Query("SELECT albumPath FROM albums WHERE albumPath = :path OR substr(albumPath, 1, length(:childPrefix)) = :childPrefix")
    suspend fun queryAlbumPathsUnderPath(path: String, childPrefix: String): List<String>

    @Query("SELECT albumPath, modifiedAt FROM albums WHERE albumPath = :path OR substr(albumPath, 1, length(:childPrefix)) = :childPrefix")
    suspend fun queryAlbumSyncSnapshotsUnderPath(path: String, childPrefix: String): List<AlbumSyncSnapshot>

    @Insert
    suspend fun insertAlbum(album: AlbumEntity): Long

    @Query("DELETE FROM albums WHERE albumPath = :path")
    suspend fun deleteAlbumByPath(path: String)

    @Query("DELETE FROM albums WHERE albumPath = :path OR substr(albumPath, 1, length(:childPrefix)) = :childPrefix")
    suspend fun deleteAlbumsUnderPath(path: String, childPrefix: String)

    @Update
    suspend fun updateAlbums(albums: List<AlbumEntity>)

    @Query("UPDATE albums SET lastViewedPhotoIndex = :photoIndex WHERE id = :albumId")
    suspend fun updateAlbumReadingProgress(albumId: Long, photoIndex: Int)

    /** 收藏并把相册追加到收藏视图末尾；[order] 由调用方取当前时间。 */
    @Query("UPDATE albums SET isFavorite = 1, favoriteSortOrder = :order WHERE id = :albumId")
    suspend fun favoriteAlbum(albumId: Long, order: Long)

    @Query("UPDATE albums SET isFavorite = 0 WHERE id = :albumId")
    suspend fun unfavoriteAlbum(albumId: Long)

    @Query("SELECT COUNT(*) FROM albums WHERE isFavorite = 1")
    fun observeFavoriteCountQuery(): Flow<Int>

    @Query("UPDATE albums SET isHidden = :hidden WHERE id IN (:albumIds)")
    suspend fun updateAlbumsHidden(albumIds: List<Long>, hidden: Boolean)

    @Query("SELECT * FROM albums WHERE remoteDeviceId = :deviceId AND remoteAlbumId IS NOT NULL")
    fun observeDownloadedAlbumsByDeviceQuery(deviceId: String): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM albums WHERE remoteDeviceId = :deviceId AND remoteAlbumId = :remoteAlbumId LIMIT 1")
    suspend fun queryAlbumByRemote(deviceId: String, remoteAlbumId: Long): AlbumEntity?

    @Query("UPDATE albums SET sourceName = :sourceName, remoteDeviceId = :remoteDeviceId, remoteAlbumId = :remoteAlbumId WHERE albumPath = :albumPath")
    suspend fun updateAlbumSourceByPath(
        albumPath: String,
        sourceName: String,
        remoteDeviceId: String,
        remoteAlbumId: Long
    )
}
