/** 搜索关键词解析器：拆分 EhViewer 风格精准 Tag 语法（`namespace:"value"`）与自由检索词。 */
package com.giant8east.photomanager.data.search

/** 一条精准标签查询条件，如 `author:"作者A"` 或 `other:"AI Generated"`。 */
data class TagQueryFilter(
    val namespace: String,
    val value: String
)

/** 搜索框末尾正在输入的补全目标；[namespace] 为 null 表示跨全部分类匹配。 */
data class SuggestionTarget(
    val namespace: String?,
    val keyword: String
)

data class ParsedSearchQuery(
    val tagFilters: List<TagQueryFilter>,
    val freeText: String
) {
    val isEmpty: Boolean get() = tagFilters.isEmpty() && freeText.isEmpty()
}

object SearchQueryParser {
    // 匹配 namespace:"带空格的值" 或 namespace:无空格的值
    private val TAG_TOKEN_REGEX = Regex("""([a-zA-Z]+):(?:"([^"]+)"|(\S+))""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")
    // 末尾处于未闭合的 namespace:"xxx 或 namespace:xxx 状态
    private val TRAILING_OPEN_TAG_REGEX = Regex("""(?:^|\s)([a-zA-Z]+):(?:"([^"]*)|([^\s"]*))$""")

    fun parse(rawInput: String): ParsedSearchQuery {
        if (rawInput.isBlank()) {
            return ParsedSearchQuery(emptyList(), "")
        }

        val filters = mutableListOf<TagQueryFilter>()
        val remaining = TAG_TOKEN_REGEX.replace(rawInput) { match ->
            val namespace = match.groupValues[1].lowercase()
            val quotedValue = match.groupValues[2]
            val plainValue = match.groupValues[3]
            val value = quotedValue.ifEmpty { plainValue }.trim()
            if (value.isNotEmpty()) {
                filters += TagQueryFilter(namespace = namespace, value = value)
                " "
            } else {
                match.value
            }
        }

        val freeText = remaining.replace(MULTI_SPACE_REGEX, " ").trim()
        return ParsedSearchQuery(
            tagFilters = filters.distinct(),
            freeText = freeText
        )
    }

    /** 将标签格式化为标准搜索语法：含空格自动加双引号，不含空格直接 `ns:value`。 */
    fun formatTagToken(namespace: String, value: String): String {
        val trimmed = value.trim()
        return if (trimmed.any { it.isWhitespace() }) {
            "$namespace:\"$trimmed\""
        } else {
            "$namespace:$trimmed"
        }
    }

    /**
     * 提取搜索框末尾正在输入的补全目标（对齐 EhViewer `SearchBar.updateSuggestions`）：
     * - 空串、末尾空格、或已闭合引号的完整标签（如 `author:"Foo Bar"`）返回 null；
     * - 末尾为 `ns:xxx` 或未闭合的 `ns:"xxx` 时，限定对应 `namespace` 并提取冒号后的关键词；
     * - 否则从右往左收集最后一个未带冒号的自由词，`namespace = null` 跨全部分类匹配。
     */
    fun extractSuggestionTarget(rawInput: String): SuggestionTarget? {
        if (rawInput.isBlank() || rawInput.last().isWhitespace()) return null
        val openTag = TRAILING_OPEN_TAG_REGEX.find(rawInput)
        if (openTag != null) {
            val ns = openTag.groupValues[1].lowercase()
            val afterColon = openTag.value.trimStart().substringAfter(':')
            val keyword = afterColon.removePrefix("\"").trim()
            return SuggestionTarget(namespace = ns, keyword = keyword)
        }
        val tokens = rawInput.split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        val last = tokens.last()
        // 已闭合引号的完整标签（如 author:"Foo Bar"）不再触发补全
        if (last.endsWith("\"") && tokens.any { it.contains(":\"") }) return null
        val collected = ArrayDeque<String>()
        for (i in tokens.lastIndex downTo 0) {
            if (tokens[i].contains(':')) break
            collected.addFirst(tokens[i])
        }
        val freeKeyword = collected.joinToString(" ").trim()
        return if (freeKeyword.isEmpty()) null else SuggestionTarget(namespace = null, keyword = freeKeyword)
    }

    /** 将搜索框末尾正在输入的片段替换为标准标签语法，保留前面已选的标签。 */
    fun replaceTrailingWithTag(rawInput: String, namespace: String, value: String): String {
        val tagToken = formatTagToken(namespace, value)
        val trimmed = rawInput.trimEnd()
        if (trimmed.isEmpty()) return tagToken
        val openTag = TRAILING_OPEN_TAG_REGEX.find(trimmed)
        if (openTag != null) {
            val prefix = trimmed.substring(0, openTag.range.first).trimEnd()
            return if (prefix.isEmpty()) tagToken else "$prefix $tagToken"
        }
        val tokens = trimmed.split(' ').filter { it.isNotEmpty() }
        var keepEnd = tokens.size
        while (keepEnd > 0 && !tokens[keepEnd - 1].contains(':')) {
            keepEnd--
        }
        if (keepEnd == 0) return tagToken
        return tokens.subList(0, keepEnd).joinToString(" ") + " " + tagToken
    }
}
