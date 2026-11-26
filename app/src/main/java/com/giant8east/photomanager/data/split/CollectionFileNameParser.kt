/** 格式二画师多合集文件名解析器：从右往左正则锚定合集名、合集 ID 与页码，并清洗子目录名。 */
package com.giant8east.photomanager.data.split

/** 格式二画师目录名解析结果（`数字编号_作者名称`）。 */
data class ParsedArtistDirectory(
    val artistId: String,
    val artistName: String
)

/** 格式二单张图片文件名解析结果（`合集名_合集id_p01.png`）。 */
data class ParsedCollectionFile(
    val collectionTitle: String,
    val collectionId: String,
    val pageNumber: Int
)

object CollectionFileNameParser {
    private val ARTIST_DIR_REGEX = Regex("""^(\d+)_(.+)$""")
    // 从右往左锚定：合集名内部允许含任意数量 '_'，末尾必须是 _<纯数字id>_p<页码>.<扩展名>
    private val COLLECTION_FILE_REGEX = Regex("""^(.+)_(\d+)_p(\d+)\.[^.]+$""", RegexOption.IGNORE_CASE)
    private val ILLEGAL_DIR_CHARS = Regex("""[\\/:*?"<>|\u0000-\u001F]""")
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
        val match = COLLECTION_FILE_REGEX.matchEntire(fileName.trim()) ?: return null
        val title = match.groupValues[1].trim()
        val collectionId = match.groupValues[2]
        val page = match.groupValues[3].toIntOrNull() ?: return null
        if (title.isEmpty()) return null
        return ParsedCollectionFile(
            collectionTitle = title,
            collectionId = collectionId,
            pageNumber = page
        )
    }

    /** 构造安全且唯一的子目录名：`<collectionId>_<清洗并截断后的合集名>`，防重名与非法字符。 */
    fun buildSubdirectoryName(collectionId: String, rawTitle: String): String {
        val sanitized = rawTitle
            .replace(ILLEGAL_DIR_CHARS, "_")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
            .trimEnd('.')
            .take(MAX_TITLE_LENGTH)
            .trim()
        return if (sanitized.isEmpty()) collectionId else "${collectionId}_$sanitized"
    }
}
