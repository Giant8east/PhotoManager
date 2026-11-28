/** 相册目录名流式解析器：5 步剥离编号、AI 标记、活动括号与作者标签，产出结构化标签与干净标题。 */
package com.giant8east.photomanager.data.parse

import com.giant8east.photomanager.data.split.CollectionFileNameParser

/** 解析产出的单个结构化标签，对应 EhViewer 风格的 `namespace:value`。 */
data class ParsedTag(
    val namespace: String,
    val value: String
)

data class ParsedAlbumName(
    val displayTitle: String,
    val author: String?,
    val isAiGenerated: Boolean,
    val eventTag: String?,
    val externalId: String?,
    val tags: List<ParsedTag>
)

object AlbumNameParser {
    const val NS_AUTHOR = "author"
    const val NS_EVENT = "event"
    const val NS_OTHER = "other"
    const val TAG_AI_GENERATED = "AI Generated"

    private val LEADING_ID_REGEX = Regex("""^(\d+)[-_]+\s*""")
    private val AI_TAG_REGEX = Regex("""[\[\(（【［]\s*AI\s*Generated\s*[\]\)）】］]""", RegexOption.IGNORE_CASE)
    private val LEADING_EVENT_REGEX = Regex("""^[\(（]([^\)）]+)[\)）]\s*""")
    // 兼容半角 [...] 与全角 【...】 / ［...］
    private val LEADING_BRACKET_REGEX = Regex("""^[\[\【［]([^\]\】］]+)[\]\】］]\s*""")
    // 无括号作者兜底：`作者名称 - 实际标题`（要求连接符两侧有空白，避免误拆标题内的连字符）
    private val AUTHOR_DASH_TITLE_REGEX = Regex("""^(.+?)\s+[-－—]\s+(.+)$""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    /** 常见非作者属性标签黑名单（小写比对），避免将语言/版本/去码标记误判为作者。 */
    private val NON_AUTHOR_TAGS = setOf(
        "ai generated",
        "chinese",
        "english",
        "japanese",
        "korean",
        "digital",
        "dl版",
        "dl",
        "decensored",
        "uncensored",
        "ongoing",
        "complete",
        "pixiv",
        "patreon",
        "fanbox"
    )

    /**
     * 解析目录名；可选传入 [parentDirName]（当子目录由画师目录拆分而来时，无显式作者可从父目录继承）。
     */
    fun parse(rawName: String, parentDirName: String? = null): ParsedAlbumName {
        val trimmedRaw = rawName.trim()
        if (trimmedRaw.isEmpty()) {
            return ParsedAlbumName(
                displayTitle = rawName,
                author = null,
                isAiGenerated = false,
                eventTag = null,
                externalId = null,
                tags = emptyList()
            )
        }

        // 先识别「数字编号_名称」格式（不含方括号作者、AI 标记或 `作者 - 标题` 分隔）：
        // 若父目录本身已是「数字编号_作者名」画师目录，则当前子目录是拆出来的「合集id_合集名」，
        // 作者必须继承父目录的作者名，不能把合集名误判为作者。
        val parentArtist = parentDirName?.let(CollectionFileNameParser::parseArtistDirectory)
        val selfNumericDir = CollectionFileNameParser.parseArtistDirectory(trimmedRaw)
        val hasStructuredAuthorHint = trimmedRaw.contains('[') ||
            trimmedRaw.contains('【') ||
            trimmedRaw.contains('［') ||
            AUTHOR_DASH_TITLE_REGEX.containsMatchIn(trimmedRaw)
        if (selfNumericDir != null && !hasStructuredAuthorHint && !AI_TAG_REGEX.containsMatchIn(trimmedRaw)) {
            val resolvedAuthor = parentArtist?.artistName ?: selfNumericDir.artistName
            val tags = listOf(ParsedTag(NS_AUTHOR, resolvedAuthor))
            return ParsedAlbumName(
                displayTitle = selfNumericDir.artistName,
                author = resolvedAuthor,
                isAiGenerated = false,
                eventTag = null,
                externalId = selfNumericDir.artistId,
                tags = tags
            )
        }

        var rest = trimmedRaw
        var externalId: String? = null

        // 第 1 步：剥离开头数字编号（如 123456- 或 123456_）
        val idMatch = LEADING_ID_REGEX.find(rest)
        if (idMatch != null) {
            externalId = idMatch.groupValues[1]
            rest = rest.substring(idMatch.range.last + 1).trimStart()
        }

        // 第 2 步：全局优先识别并剥离 AI Generated（不限位置、不限方/圆括号），杜绝误判为作者
        val isAiGenerated = AI_TAG_REGEX.containsMatchIn(rest)
        if (isAiGenerated) {
            rest = AI_TAG_REGEX.replace(rest, " ").replace(MULTI_SPACE_REGEX, " ").trim()
        }

        // 第 3 步：剥离开头可选的展会/活动圆括号（如 (C103)）
        var eventTag: String? = null
        val eventMatch = LEADING_EVENT_REGEX.find(rest)
        if (eventMatch != null) {
            val candidate = eventMatch.groupValues[1].trim()
            if (candidate.isNotEmpty()) {
                eventTag = candidate
                rest = rest.substring(eventMatch.range.last + 1).trimStart()
            }
        }

        // 第 4 步：提取开头的作者方括号（带非作者黑名单过滤）；无括号时再尝试 `作者 - 标题` 格式
        var author: String? = null
        val authorMatch = LEADING_BRACKET_REGEX.find(rest)
        if (authorMatch != null) {
            val candidate = authorMatch.groupValues[1].trim()
            if (candidate.isNotEmpty() && candidate.lowercase() !in NON_AUTHOR_TAGS) {
                author = candidate
                rest = rest.substring(authorMatch.range.last + 1).trimStart()
            }
        } else {
            val dashMatch = AUTHOR_DASH_TITLE_REGEX.matchEntire(rest)
            if (dashMatch != null) {
                val candidate = dashMatch.groupValues[1].trim()
                val remainingTitle = dashMatch.groupValues[2].trim()
                if (candidate.isNotEmpty() &&
                    remainingTitle.isNotEmpty() &&
                    candidate.lowercase() !in NON_AUTHOR_TAGS
                ) {
                    author = candidate
                    rest = remainingTitle
                }
            }
        }

        // 若目录本身没有作者，但父目录是「数字编号_作者名」格式，则继承父目录作者
        if (author == null && parentDirName != null) {
            author = CollectionFileNameParser.parseArtistDirectory(parentDirName)?.artistName
        }

        // 第 5 步：清理正文首尾连接符与空格；兜底回退原始目录名，绝不产生空标题
        val cleanedTitle = rest.trimStart('-', '_', ' ').trimEnd('-', ' ').replace(MULTI_SPACE_REGEX, " ").trim()
        val displayTitle = cleanedTitle.ifEmpty { trimmedRaw }

        val tags = buildList {
            if (author != null) add(ParsedTag(NS_AUTHOR, author))
            if (eventTag != null) add(ParsedTag(NS_EVENT, eventTag))
            if (isAiGenerated) add(ParsedTag(NS_OTHER, TAG_AI_GENERATED))
        }

        return ParsedAlbumName(
            displayTitle = displayTitle,
            author = author,
            isAiGenerated = isAiGenerated,
            eventTag = eventTag,
            externalId = externalId,
            tags = tags
        )
    }
}
