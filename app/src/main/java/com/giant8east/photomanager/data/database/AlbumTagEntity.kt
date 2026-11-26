/** 相册标签实体：按 EhViewer 风格保存 `namespace:value` 结构化标签，外键级联随相册删除。 */
package com.giant8east.photomanager.data.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "album_tags",
    primaryKeys = ["albumId", "namespace", "value"],
    foreignKeys = [
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["albumId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["namespace", "value"], name = "index_album_tags_ns_value")
    ]
)
data class AlbumTagEntity(
    val albumId: Long,
    /** 标签分类：如 `author`、`event`、`other`。 */
    val namespace: String,
    /** 标签值：如作者名、`C103`、`AI Generated`。 */
    val value: String
)
