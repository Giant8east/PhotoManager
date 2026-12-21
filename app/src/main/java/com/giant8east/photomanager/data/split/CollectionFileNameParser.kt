/** 格式二画师多合集文件名解析器：从右往左正则锚定合集名、合集 ID 与页码，并清洗子目录名。 */
package com.giant8east.photomanager.data.split

import java.io.File

/** 格式二画师目录名解析结果（`数字编号_作者名称`）。 */
data class ParsedArtistDirectory(
    val artistId: String,
    val artistName: String
)

/** 格式二单张图片文件名解析结果（`合集名_合集id_p01.png` 或单图 `合集名_合集id.png`）。 */
data class ParsedCollectionFile(
    val collectionTitle: String,
    val collectionId: String,
    val pageNumber: Int
)

object CollectionFileNameParser {
    private val ARTIST_DIR_REGEX = Regex("""^(\d+)_(.+)$""")
    // 从右往左锚定：合集名内部允许含任意数量 '_'，末尾必须是 _<纯数字id>_p<页码>.<扩展名>
    private val COLLECTION_FILE_WITH_PAGE_REGEX = Regex("""^(.+)_(\d+)_p(\d+)\.[^.]+$""", RegexOption.IGNORE_CASE)
    // 无 _p 页码后缀的单图兜底：要求作品 ID 至少 5 位数字，避免把普通日期/序号文件误判为合集
    private val COLLECTION_FILE_NO_PAGE_REGEX = Regex("""^(.+)_(\d{5,})\.[^.]+$""", RegexOption.IGNORE_CASE)
    // 常见相机/截图/AI 出图前缀，即使末尾带 5 位以上数字也不视为 Pixiv 作品 ID
    private val NON_COLLECTION_PREFIXES = listOf(
        "img_", "screenshot_", "comfyui_", "wx_camera_", "mmexport", "vid_", "pxl_", "dsc_", "dcim_"
    )
    private val ILLEGAL_DIR_CHARS = Regex("""[\\/:*?"<>|\u0000-\u001F]""")
    private val BRACKET_CHARS = Regex("""[\[\]]""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    private const val MAX_TITLE_LENGTH = 80

    fun parseArtistDirectory(dirName: String): ParsedArtistDirectory? {
        val match = ARTIST_DIR_REGEX.matchEntire(dirName.trim()) ?: return null
        val id = match.groupValues[1]
        val name = match.groupValues[2].trim()
        if (name.isEmpty()) return null
        return ParsedArtistDirectory(artistId = id, artistName = name)
    }

    fun parseCollectionFile(fileName: String): ParsedCollectionFile? {
        val trimmed = fileName.trim()
        val withPage = COLLECTION_FILE_WITH_PAGE_REGEX.matchEntire(trimmed)
        if (withPage != null) {
            val title = withPage.groupValues[1].trim()
            val collectionId = withPage.groupValues[2]
            val page = withPage.groupValues[3].toIntOrNull() ?: return null
            if (title.isEmpty()) return null
            return ParsedCollectionFile(
                collectionTitle = title,
                collectionId = collectionId,
                pageNumber = page
            )
        }
        val lowerTrimmed = trimmed.lowercase()
        if (NON_COLLECTION_PREFIXES.any { lowerTrimmed.startsWith(it) }) return null
        val noPage = COLLECTION_FILE_NO_PAGE_REGEX.matchEntire(trimmed) ?: return null
        val title = noPage.groupValues[1].trim()
        val collectionId = noPage.groupValues[2]
        if (title.isEmpty()) return null
        return ParsedCollectionFile(
            collectionTitle = title,
            collectionId = collectionId,
            pageNumber = 0
        )
    }

    /** 检查当前目录或其祖先目录是否带有 AI 目录标记（如 `ShaftImages-AI`、`AI`）。 */
    fun hasAiDirectoryMarker(directory: File): Boolean {
        var current: File? = directory
        while (current != null) {
            val name = current.name
            if (name.equals("AI", ignoreCase = true) ||
                name.endsWith("-AI", ignoreCase = true) ||
                name.endsWith("_AI", ignoreCase = true) ||
                name.endsWith(" AI", ignoreCase = true)
            ) {
                return true
            }
            current = current.parentFile
        }
        return false
    }

    /**
     * 构造与 EhViewer 规范统一的子目录名：
     * - 有作者名时：`{id}-[{author}] {title}`（若处于 AI 目录下则追加 ` [AI Generated]`）
     * - 无作者名时：`{id}_{title}`（若处于 AI 目录下则追加 ` [AI Generated]`）
     */
    fun buildSubdirectoryName(
        collectionId: String,
        rawTitle: String,
        artistName: String? = null,
        isAiGenerated: Boolean = false
    ): String {
        val sanitizedTitle = sanitizeSegment(rawTitle).take(MAX_TITLE_LENGTH).trim()
        val sanitizedArtist = artistName
            ?.let { sanitizeSegment(it).replace(BRACKET_CHARS, "_").trim() }
            ?.ifEmpty { null }
        val base = when {
            sanitizedArtist != null && sanitizedTitle.isNotEmpty() -> "$collectionId-[$sanitizedArtist] $sanitizedTitle"
            sanitizedArtist != null -> "$collectionId-[$sanitizedArtist]"
            sanitizedTitle.isNotEmpty() -> "${collectionId}_$sanitizedTitle"
            else -> collectionId
        }
        return if (isAiGenerated) "$base [AI Generated]" else base
    }

    private fun sanitizeSegment(raw: String): String = raw
        .replace(ILLEGAL_DIR_CHARS, "_")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()
        .trimEnd('.')
}
