/** 动图文件头懒检测与批量持久化：WebP 走 21 字节 RIFF/VP8X 头解析，其余候选格式回退 ImageDecoder。 */
package com.giant8east.photomanager.data.media

import androidx.room.withTransaction
import com.giant8east.photomanager.data.database.PhotoDatabase
import com.giant8east.photomanager.data.database.PhotoEntity
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

@Singleton
class AnimatedHeaderDetector @Inject constructor(
    private val database: PhotoDatabase
) {
    /** 仅未检测过且属于可能含动图的扩展名（WebP/HEIC/HEIF/AVIF）才需要读文件头。 */
    fun needsCheck(photo: PhotoEntity): Boolean =
        !photo.animatedChecked && photo.format in CANDIDATE_FORMATS

    /**
     * 对 [photos] 中尚未检测的候选图读取文件头判定是否为动图，并在单个事务内批量回写 Room；
     * 返回应用了最新 `isAnimated` / `animatedChecked` 标记的列表，供共享接口直接返回最新结果。
     */
    suspend fun detectAndPersist(photos: List<PhotoEntity>): List<PhotoEntity> {
        val pending = photos.filter(::needsCheck)
        if (pending.isEmpty()) return photos

        val animatedIds = ArrayList<Long>()
        val staticIds = ArrayList<Long>()
        val resultById = HashMap<Long, Boolean>(pending.size)

        withContext(Dispatchers.IO) {
            for (photo in pending) {
                ensureActive()
                val isAnim = detectSingle(photo)
                resultById[photo.id] = isAnim
                if (isAnim) animatedIds += photo.id else staticIds += photo.id
            }
        }

        val photoDao = database.photoDao()
        database.withTransaction {
            // 触发：SQLite 单条 IN 语句最多 999 个绑定参数，按 500 分批更新
            for (batch in animatedIds.chunked(SQLITE_IN_BATCH_SIZE)) {
                photoDao.updatePhotosAnimatedTrue(batch)
            }
            for (batch in staticIds.chunked(SQLITE_IN_BATCH_SIZE)) {
                photoDao.updatePhotosAnimatedChecked(batch)
            }
        }

        return photos.map { photo ->
            val isAnim = resultById[photo.id] ?: return@map photo
            photo.copy(isAnimated = isAnim, animatedChecked = true)
        }
    }

    private fun detectSingle(photo: PhotoEntity): Boolean {
        val file = File(photo.contentUri)
        val fast = if (photo.format == PhotoFormat.WEBP) {
            PhotoFormat.isAnimatedWebpHeader(file)
        } else {
            null
        }
        return fast ?: PhotoFormat.isAnimatedImage(file)
    }

    private companion object {
        const val SQLITE_IN_BATCH_SIZE = 500

        val CANDIDATE_FORMATS = setOf(
            PhotoFormat.WEBP,
            PhotoFormat.HEIC,
            PhotoFormat.HEIF,
            PhotoFormat.AVIF
        )
    }
}
