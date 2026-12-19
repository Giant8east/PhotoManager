/** 增量同步决策器：结合数据库快照、本层是否含图与目录 mtime，在入队前过滤掉未变化与纯容器目录。 */
package com.giant8east.photomanager.data.album

import com.giant8east.photomanager.data.scan.WalkedDirectory

/** 单个目录在增量同步中的处理决策。 */
enum class DirectorySyncAction {
    SKIP,
    ENQUEUE_SCAN
}

object IncrementalSyncPlanner {

    /**
     * 判断遍历到的目录是否需要投递给调度器扫描入库：
     * - 本层无图片文件名：不在库中（纯容器/拆空画师目录）直接跳过；已在库中（图片被删光）必须入队清理；
     * - 本层有图片文件名且不在库中：新相册，直接入队，无需多读一次 mtime；
     * - 本层有图片文件名且已在库中：比对目录 mtime，一致则跳过，变化则入队。
     */
    suspend fun decide(
        walked: WalkedDirectory,
        existingSnapshots: Map<String, String?>,
        readModifiedAt: suspend (String) -> String?
    ): DirectorySyncAction {
        val isKnownAlbum = walked.path in existingSnapshots
        if (!walked.hasImageEntries) {
            return if (isKnownAlbum) DirectorySyncAction.ENQUEUE_SCAN else DirectorySyncAction.SKIP
        }
        if (!isKnownAlbum) {
            return DirectorySyncAction.ENQUEUE_SCAN
        }
        // 等价于 val stored = existingSnapshots[walked.path]; if (stored == null) return ENQUEUE_SCAN
        val storedModifiedAt = existingSnapshots[walked.path] ?: return DirectorySyncAction.ENQUEUE_SCAN
        val currentModifiedAt = readModifiedAt(walked.path)
        return if (currentModifiedAt == storedModifiedAt) {
            DirectorySyncAction.SKIP
        } else {
            DirectorySyncAction.ENQUEUE_SCAN
        }
    }

    /**
     * 计算「数据库里有、但本次磁盘遍历未发现」的陈旧相册路径。
     * 遍历快照为空说明根目录未读到，返回空列表防止误删。
     */
    fun findVanishedPaths(
        existingPaths: Collection<String>,
        visitedPaths: Set<String>
    ): List<String> {
        if (visitedPaths.isEmpty()) return emptyList()
        return existingPaths.filter { it !in visitedPaths }
    }
}
