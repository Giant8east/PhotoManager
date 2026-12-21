/** 图片文件格式归一化，供数据层和展示层判断缩略图与动图能力。 */
package com.giant8east.photomanager.data.media

import android.graphics.ImageDecoder
import java.io.File
import java.io.FileInputStream
import java.util.Locale

enum class PhotoFormat {
    JPEG,
    PNG,
    GIF,
    WEBP,
    BMP,
    HEIC,
    HEIF,
    AVIF,
    OTHER;

    companion object {
        private object HeaderOnlyAbort : RuntimeException()

        fun fromFileName(name: String): PhotoFormat =
            when (name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
                "jpg", "jpeg" -> JPEG
                "png" -> PNG
                "gif" -> GIF
                "webp" -> WEBP
                "bmp" -> BMP
                "heic" -> HEIC
                "heif" -> HEIF
                "avif" -> AVIF
                else -> OTHER
            }

        /**
         * 使用 Android 原生 ImageDecoder 解析文件头判断是否为动图（与阅读器共用同一底层解析器）。
         * 读到 [ImageDecoder.ImageInfo.isAnimated] 后立即中止，不执行像素解码；
         * 自动覆盖 GIF、Animated WebP、Animated HEIF/AVIF 以及扩展名与内容不符的动图。
         */
        fun isAnimatedImage(file: File): Boolean {
            if (!file.isFile) return false
            var animated = false
            try {
                val source = ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { _, info, _ ->
                    animated = info.isAnimated
                    throw HeaderOnlyAbort
                }
            } catch (_: HeaderOnlyAbort) {
                // 仅读取文件头信息，拿到 isAnimated 后主动中止
            } catch (_: Exception) {
                return false
            }
            return animated
        }

        /**
         * 仅读取 WebP RIFF 容器前 21 字节判定动图标志位（`VP8X` 扩展块的 `ANIM` bit 1），
         * 零原生解码器初始化与异常开销；非 WebP 格式返回 null 由调用方决定是否回退 [isAnimatedImage]。
         */
        fun isAnimatedWebpHeader(file: File): Boolean? {
            val header = ByteArray(WEBP_HEADER_BYTES)
            val read = try {
                FileInputStream(file).use { it.read(header) }
            } catch (_: Exception) {
                return false
            }
            if (read < 12) return null
            // bytes 0..3 == "RIFF", bytes 8..11 == "WEBP"
            val isRiff = header[0] == 'R'.code.toByte() &&
                header[1] == 'I'.code.toByte() &&
                header[2] == 'F'.code.toByte() &&
                header[3] == 'F'.code.toByte()
            val isWebp = header[8] == 'W'.code.toByte() &&
                header[9] == 'E'.code.toByte() &&
                header[10] == 'B'.code.toByte() &&
                header[11] == 'P'.code.toByte()
            if (!isRiff || !isWebp) return null
            if (read < WEBP_HEADER_BYTES) return false
            // 仅 VP8X 扩展格式才可能是动图 WebP；VP8/VP8L 一定是静态图
            val isVp8x = header[12] == 'V'.code.toByte() &&
                header[13] == 'P'.code.toByte() &&
                header[14] == '8'.code.toByte() &&
                header[15] == 'X'.code.toByte()
            if (!isVp8x) return false
            return (header[20].toInt() and WEBP_ANIM_FLAG_BIT) != 0
        }

        private const val WEBP_HEADER_BYTES = 21
        private const val WEBP_ANIM_FLAG_BIT = 0x02
    }
}
