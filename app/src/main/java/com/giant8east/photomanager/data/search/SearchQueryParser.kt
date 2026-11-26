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
}
