/** 搜索关键词解析器：拆分 EhViewer 风格精准 Tag 语法（`namespace:"value"`）与自由检索词。 */
package com.giant8east.photomanager.data.search

/** 一条精准标签查询条件，如 `author:"作者A"` 或 `other:"AI Generated"`。 */
data class TagQueryFilter(
    val namespace: String,
    val value: String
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
     * 提取搜索框末尾正在输入的关键词，对齐 EhViewer `SearchBar.updateSuggestions`：
     * - 末尾为空格或空串时不提示；
     * - 若末尾正在输入 `author:xxx`（未闭合引号），提取冒号后的前缀继续提示作者；
     * - 否则从右往左收集最后一个未带冒号的自由词。
     */
    fun extractSuggestionKeyword(rawInput: String): String {
        if (rawInput.isBlank() || rawInput.last().isWhitespace()) return ""
        val tokens = rawInput.split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return ""
        val last = tokens.last()
        if (last.startsWith("author:", ignoreCase = true) && !last.endsWith("\"")) {
            return last.substringAfter(':').trimStart('"').trim()
        }
        val collected = ArrayDeque<String>()
        for (i in tokens.lastIndex downTo 0) {
            if (tokens[i].contains(':')) break
            collected.addFirst(tokens[i])
        }
        return collected.joinToString(" ").trim()
    }

    /** 将搜索框末尾正在输入的片段替换为标准标签语法，保留前面已选的标签。 */
    fun replaceTrailingWithTag(rawInput: String, namespace: String, value: String): String {
        val tagToken = formatTagToken(namespace, value)
        val tokens = rawInput.trim().split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return tagToken
        val keepEnd = if (tokens.last().startsWith("author:", ignoreCase = true)) {
            tokens.lastIndex
        } else {
            var idx = tokens.size
            while (idx > 0 && !tokens[idx - 1].contains(':')) {
                idx--
            }
            idx
        }
        if (keepEnd == 0) return tagToken
        return tokens.subList(0, keepEnd).joinToString(" ") + " " + tagToken
    }
}
