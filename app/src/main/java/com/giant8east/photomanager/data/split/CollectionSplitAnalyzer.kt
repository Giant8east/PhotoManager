/** 多合集目录只读预览分析器：按合集 ID 统计待拆分方案，不触碰任何文件。 */
package com.giant8east.photomanager.data.split

import com.giant8east.photomanager.data.media.PhotoFormat
import com.giant8east.photomanager.util.LocalPaths
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CollectionGroupPlan(
    val collectionId: String,
    val title: String,
    val targetSubdirName: String,
    val files: List<File>
)

data class CollectionSplitPlan(
    val albumPath: String,
    val artistName: String?,
    val groups: List<CollectionGroupPlan>,
    val unmatchedCount: Int
) {
    /** 根据是否拆分单图合集筛选待执行的合集列表。 */
    fun selectedGroups(includeSinglePage: Boolean): List<CollectionGroupPlan> =
        if (includeSinglePage) groups else groups.filter { it.files.size >= 2 }

    val singlePageGroupCount: Int get() = groups.count { it.files.size == 1 }
}

@Singleton
class CollectionSplitAnalyzer @Inject constructor() {

    /** 分析单个相册目录本层图片，产出只读拆分预览方案；无法读取目录时返回 null。 */
    suspend fun analyze(albumPath: String): CollectionSplitPlan? = withContext(Dispatchers.IO) {
        val normalized = LocalPaths.normalize(albumPath)
        val dir = File(normalized)
        val entries = dir.listFiles() ?: return@withContext null

        val artistName = CollectionFileNameParser.parseArtistDirectory(dir.name)?.artistName
        val grouped = LinkedHashMap<String, MutableList<Pair<ParsedCollectionFile, File>>>()
        var unmatchedCount = 0

        for (entry in entries) {
            if (!entry.isFile || entry.name.startsWith(".")) continue
            if (PhotoFormat.fromFileName(entry.name) == PhotoFormat.OTHER) continue

            val parsed = CollectionFileNameParser.parseCollectionFile(entry.name)
            if (parsed == null) {
                unmatchedCount++
            } else {
                grouped.getOrPut(parsed.collectionId) { mutableListOf() }.add(parsed to entry)
            }
        }

        val groups = grouped.map { (collectionId, items) ->
            val sorted = items.sortedBy { it.first.pageNumber }
            val title = sorted.first().first.collectionTitle
            CollectionGroupPlan(
                collectionId = collectionId,
                title = title,
                targetSubdirName = CollectionFileNameParser.buildSubdirectoryName(collectionId, title),
                files = sorted.map { it.second }
            )
        }

        CollectionSplitPlan(
            albumPath = normalized,
            artistName = artistName,
            groups = groups,
            unmatchedCount = unmatchedCount
        )
    }
}
