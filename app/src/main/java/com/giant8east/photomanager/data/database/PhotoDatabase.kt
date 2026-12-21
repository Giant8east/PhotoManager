/** Room 数据库定义，集中声明 PhotoManager 的本地实体、版本和迁移。 */
package com.giant8east.photomanager.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 应用业务元数据数据库。具体实体和 DAO 随功能按需增加。
 */
@Database(
    entities = [
        GroupEntity::class,
        AlbumEntity::class,
        PhotoEntity::class,
        AllowedDeviceEntity::class,
        AlbumTagEntity::class
    ],
    version = 15,
    exportSchema = false
)
abstract class PhotoDatabase : RoomDatabase() {
    abstract fun albumDao(): AlbumDao
    abstract fun groupDao(): GroupDao
    abstract fun photoDao(): PhotoDao
    abstract fun allowedDeviceDao(): AllowedDeviceDao
    abstract fun albumTagDao(): AlbumTagDao

    companion object {
        /** v13 → v14：非破坏新增展示标题、拼音搜索索引列以及 `album_tags` 结构化标签表。 */
        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE albums ADD COLUMN displayTitle TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE albums ADD COLUMN searchPinyinFull TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE albums ADD COLUMN searchPinyinInitials TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS album_tags (
                        albumId INTEGER NOT NULL,
                        namespace TEXT NOT NULL,
                        value TEXT NOT NULL,
                        PRIMARY KEY (albumId, namespace, value),
                        FOREIGN KEY (albumId) REFERENCES albums(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_album_tags_ns_value ON album_tags(namespace, value)"
                )
            }
        }

        /** v14 → v15：新增 `animatedChecked` 标记，支持动图头懒检测结果持久化并跳过重复读盘。 */
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE photos ADD COLUMN animatedChecked INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
