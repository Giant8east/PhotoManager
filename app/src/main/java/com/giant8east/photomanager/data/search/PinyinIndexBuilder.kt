/** 离线中文拼音与首字母索引构建器：基于 Android 11+ ICU Transliterator，零第三方依赖。 */
package com.giant8east.photomanager.data.search

import android.icu.text.Transliterator
import javax.inject.Inject
import javax.inject.Singleton

/** 单字转拼音抽象：隔离 Android ICU 实现，便于纯 JVM 单元测试。 */
interface PinyinConverter {
    /** 将单个中文汉字转为小写无声调拼音（如 '朋' -> "peng"）；非汉字或无法转换返回 null。 */
    fun toPinyin(ch: Char): String?
}

/** 基于 Android 11+ 系统内置 ICU Transliterator 的离线拼音转换器（零额外包体积与网络依赖）。 */
@Singleton
class IcuPinyinConverter @Inject constructor() : PinyinConverter {
    // ThreadLocal 保证多 worker 并发扫描时无锁且线程安全
    private val transliterator = ThreadLocal.withInitial {
        Transliterator.getInstance("Han-Latin; NFD; [:Nonspacing Mark:] Remove; NFC")
    }

    override fun toPinyin(ch: Char): String? {
        if (!isCjkIdeograph(ch)) return null
        val raw = transliterator.get()?.transliterate(ch.toString()) ?: return null
        val cleaned = buildString(raw.length) {
            for (c in raw) {
                if (c in 'a'..'z' || c in 'A'..'Z') append(c.lowercaseChar())
            }
        }
        return cleaned.ifEmpty { null }
    }

    private fun isCjkIdeograph(ch: Char): Boolean {
        val code = ch.code
        return code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF
    }
}

data class PinyinIndex(
    /** 带音节边界符的全拼索引（如 `|peng|you|`），用于音节起点锚定匹配。 */
    val full: String,
    /** 首字母与连续字母数字串（如 `py`、`c103py`），用于缩写匹配。 */
    val initials: String
)

/**
 * 将相册原始名、清理标题与标签值合并转换为离线拼音索引。
 *
 * 规则：
 * - 中文汉字：全拼写入 `|syllable`，首字母写入首字符；
 * - 连续 ASCII 字母/数字：作为完整词元写入 `|token` 与 `initials`；
 * - 标点、括号、空白：作为词元边界，不打断首字母连续性。
 */
@Singleton
class PinyinIndexBuilder @Inject constructor(
    private val converter: PinyinConverter
) {
    fun build(vararg texts: String?): PinyinIndex {
        val fullBuilder = StringBuilder()
        val initialsBuilder = StringBuilder()
        val asciiToken = StringBuilder()

        fun flushAscii() {
            if (asciiToken.isEmpty()) return
            val token = asciiToken.toString()
            fullBuilder.append('|').append(token)
            initialsBuilder.append(token)
            asciiToken.setLength(0)
        }

        // 去重后拼接，避免 rawName 与 displayTitle 重复写入同一份拼音
        val uniqueTexts = texts.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }.distinct()
        for (text in uniqueTexts) {
            for (ch in text) {
                when {
                    ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' -> {
                        asciiToken.append(ch.lowercaseChar())
                    }
                    else -> {
                        flushAscii()
                        val syllable = converter.toPinyin(ch)
                        if (syllable != null) {
                            fullBuilder.append('|').append(syllable)
                            initialsBuilder.append(syllable[0])
                        }
                    }
                }
            }
            flushAscii()
        }

        if (fullBuilder.isNotEmpty()) {
            fullBuilder.append('|')
        }
        return PinyinIndex(
            full = fullBuilder.toString(),
            initials = initialsBuilder.toString()
        )
    }
}
