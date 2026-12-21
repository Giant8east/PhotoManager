/** 相册主页状态与动作：查询、筛选、排序、分组管理和单相册操作。 */
package com.giant8east.photomanager.pages.album

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.giant8east.photomanager.R
import com.giant8east.photomanager.data.album.AlbumData
import com.giant8east.photomanager.data.settings.AlbumListSettingsData
import com.giant8east.photomanager.model.AlbumQuery
import com.giant8east.photomanager.model.AlbumSortField
import com.giant8east.photomanager.data.delete.DeleteManager
import com.giant8east.photomanager.data.group.GroupData
import com.giant8east.photomanager.data.database.AlbumEntity
import com.giant8east.photomanager.data.database.GroupWithAlbumCount
import com.giant8east.photomanager.data.database.TagSuggestionItem
import com.giant8east.photomanager.data.delete.DeleteState
import com.giant8east.photomanager.data.search.SearchHistoryData
import com.giant8east.photomanager.data.search.SearchHistoryRules
import com.giant8east.photomanager.data.search.SearchHistoryScope
import com.giant8east.photomanager.data.search.SearchQueryParser
import com.giant8east.photomanager.pages.common.SearchSuggestion
import com.giant8east.photomanager.data.settings.AlbumListSettings
import com.giant8east.photomanager.data.split.CollectionAggregator
import com.giant8east.photomanager.data.split.CollectionSplitAnalyzer
import com.giant8east.photomanager.data.split.CollectionSplitPlan
import com.giant8east.photomanager.data.split.CollectionSplitter
import com.giant8east.photomanager.ui.state.PageState
import com.giant8east.photomanager.ui.state.asPageStates
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

@HiltViewModel
class AlbumViewModel @Inject constructor(
    private val albumData: AlbumData,
    private val groupData: GroupData,
    private val settingsData: AlbumListSettingsData,
    private val deleteManager: DeleteManager,
    private val splitAnalyzer: CollectionSplitAnalyzer,
    private val collectionSplitter: CollectionSplitter,
    private val collectionAggregator: CollectionAggregator,
    private val searchHistoryData: SearchHistoryData,
    @ApplicationContext private val context: Context
) : ViewModel() {
    var state by mutableStateOf<PageState<AlbumContent>>(PageState.Loading)
        private set
    val albums get() = (state as? PageState.Content)?.value?.albums.orEmpty()
    val deleteState: StateFlow<DeleteState> = deleteManager.state
    var batchSplitState by mutableStateOf<BatchSplitState>(BatchSplitState.Idle)
        private set
    var batchAggregateState by mutableStateOf<BatchAggregateState>(BatchAggregateState.Idle)
        private set

    /** 分组及其相册数量，抽屉与移动分组弹窗共用这一份事实来源。 */
    var groupsWithCounts by mutableStateOf<List<GroupWithAlbumCount>>(emptyList())
        private set
    var ungroupedAlbumCount by mutableIntStateOf(0)
        private set
    var favoriteCount by mutableIntStateOf(0)
        private set
    var searchInput by mutableStateOf("")
        private set
    private var rawSearchHistory by mutableStateOf<List<String>>(emptyList())
    private var tagSuggestions by mutableStateOf<List<TagSuggestionItem>>(emptyList())
    /** 搜索下拉候选：历史记录在前，全分类 Tag 补全在后（对齐 EhViewer）。 */
    val searchSuggestions: List<SearchSuggestion>
        get() {
            val historyItems = SearchHistoryRules.filter(rawSearchHistory, searchInput)
                .map(SearchSuggestion::History)
            val tagItems = tagSuggestions.map {
                SearchSuggestion.Tag(it.namespace, it.value, it.albumCount)
            }
            return historyItems + tagItems
        }
    var selectedGroupId by mutableStateOf<Long?>(null)
        private set
    /** 收藏视图与分组视图互斥，选中其一时清空另一个。 */
    var favoritesOnly by mutableStateOf(false)
        private set
    var sortField by mutableStateOf(AlbumSortField.CUSTOM)
        private set
    var isDescending by mutableStateOf(false)
        private set

    private var albumQueryJob: Job? = null
    private var searchJob: Job? = null
    private var suggestionJob: Job? = null
    private var groupJob: Job? = null
    private var ungroupedCountJob: Job? = null
    private var favoriteCountJob: Job? = null

    init {
        viewModelScope.launch {
            val settings = loadSettings()
            sortField = settings.sortField
            isDescending = if (sortField == AlbumSortField.CUSTOM) {
                sortField.defaultDescending
            } else {
                settings.isDescending
            }
            observeGroups()
            observeUngroupedAlbumCount()
            observeFavoriteCount()
            observeSearchHistory()
            observeAlbums()
        }
    }

    private suspend fun loadSettings(): AlbumListSettings = try {
        settingsData.observeSettings().first()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.w(TAG, "Failed to load album list settings, falling back to default", error)
        AlbumListSettings()
    }

    fun retry() {
        searchJob?.cancel()
        observeAlbums()
    }

    /**
     * 关键词变化等同切换筛选：防抖结束后先进入 Loading，让列表整体让位，
     * 新结果到达后再一次性重建，避免剩余项向上补位的动画。
     */
    fun onSearchInputChange(value: String) {
        if (searchInput == value) return
        searchInput = value
        refreshTagSuggestions(value)
        searchJob?.cancel()
        // 停掉在途查询，避免旧关键词的结果在防抖窗口里抢先上屏。
        albumQueryJob?.cancel()
        searchJob = viewModelScope.launch {
            if (value.isNotBlank()) delay(300.milliseconds)
            state = PageState.Loading
            observeAlbums()
        }
    }

    /** 按下键盘搜索键时记录当前关键词到本地搜索历史。 */
    fun submitSearch() {
        val trimmed = searchInput.trim()
        if (trimmed.isEmpty()) return
        recordSearchQuery(trimmed)
    }

    /** 点击详情页 Tag 胶囊跳转搜索时同步记入历史。 */
    fun applyTagSearch(namespace: String, value: String) {
        val token = SearchQueryParser.formatTagToken(namespace, value)
        recordSearchQuery(token)
        suggestionJob?.cancel()
        tagSuggestions = emptyList()
        searchInput = token
        searchJob?.cancel()
        albumQueryJob?.cancel()
        state = PageState.Loading
        observeAlbums()
    }

    /** 选中搜索历史项：置顶时间戳并立即查询。 */
    fun selectHistorySuggestion(query: String) {
        recordSearchQuery(query)
        suggestionJob?.cancel()
        tagSuggestions = emptyList()
        searchInput = query
        searchJob?.cancel()
        albumQueryJob?.cancel()
        state = PageState.Loading
        observeAlbums()
    }

    /** 长按搜索历史项：原地删除该条记录。 */
    fun deleteHistorySuggestion(query: String) {
        viewModelScope.launch {
            searchHistoryData.removeQuery(SearchHistoryScope.LOCAL, query)
        }
    }

    /** 选中 Tag 补全项：替换末尾输入片段、写入历史并立即查询。 */
    fun selectTagSuggestion(suggestion: SearchSuggestion.Tag) {
        val updated = SearchQueryParser.replaceTrailingWithTag(
            rawInput = searchInput,
            namespace = suggestion.namespace,
            value = suggestion.value
        )
        recordSearchQuery(updated)
        suggestionJob?.cancel()
        tagSuggestions = emptyList()
        searchInput = updated
        searchJob?.cancel()
        albumQueryJob?.cancel()
        state = PageState.Loading
        observeAlbums()
    }

    private fun recordSearchQuery(query: String) {
        viewModelScope.launch {
            searchHistoryData.addQuery(SearchHistoryScope.LOCAL, query)
        }
    }

    private fun observeSearchHistory() {
        viewModelScope.launch {
            searchHistoryData.observeHistory(SearchHistoryScope.LOCAL).collect {
                rawSearchHistory = it
            }
        }
    }

    private fun refreshTagSuggestions(input: String) {
        suggestionJob?.cancel()
        val target = SearchQueryParser.extractSuggestionTarget(input)
        if (target == null) {
            tagSuggestions = emptyList()
            return
        }
        suggestionJob = viewModelScope.launch {
            try {
                tagSuggestions = albumData.queryTagSuggestions(target.namespace, target.keyword)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Failed to query tag suggestions for '$target'", error)
                tagSuggestions = emptyList()
            }
        }
    }

    fun selectGroup(groupId: Long?) {
        // 搜索是全局的，切换视图时要先清空关键词，否则点了分组列表看起来没反应。
        val isSameView = selectedGroupId == groupId && !favoritesOnly
        if (isSameView && searchInput.isEmpty()) return
        // 从搜索结果退回分组列表同样是一次筛选切换，走 Loading 而不是逐项补位。
        val leavingSearch = searchInput.isNotEmpty()
        selectedGroupId = groupId
        favoritesOnly = false
        searchInput = ""
        suggestionJob?.cancel()
        tagSuggestions = emptyList()
        searchJob?.cancel()
        albumQueryJob?.cancel()
        if (leavingSearch) state = PageState.Loading
        observeAlbums()
    }

    /** 切换到收藏视图，与分组筛选互斥；同样清空全局搜索关键词。 */
    fun selectFavorites() {
        if (favoritesOnly && searchInput.isEmpty()) return
        val leavingSearch = searchInput.isNotEmpty()
        favoritesOnly = true
        selectedGroupId = null
        searchInput = ""
        suggestionJob?.cancel()
        tagSuggestions = emptyList()
        searchJob?.cancel()
        albumQueryJob?.cancel()
        if (leavingSearch) state = PageState.Loading
        observeAlbums()
    }

    /** 切换收藏状态；收藏视图下取消收藏时该行会随查询结果消失。 */
    fun toggleFavorite(album: AlbumEntity) = perform {
        albumData.setFavorite(album.id, !album.isFavorite)
    }

    /**
     * 保存拖拽后的自定义顺序。首次在其他排序下拖拽时，先把当前顺序物化为 `sortOrder`
     * 再切到自定义排序。
     *
     * 切换排序的关键是"不把中间态交给界面"：先停掉旧排序的观察，写完顺序与设置后
     * 再以自定义排序重新订阅。这样界面全程停留在拖拽结果上，既不会先弹回旧顺序，
     * 也不会出现重建闪烁与随后的位移动画。
     */
    fun reorderAlbums(albums: List<AlbumEntity>) {
        if (albums.isEmpty()) return
        val needsAdopt = sortField != AlbumSortField.CUSTOM
        // 收藏视图和分组视图各自维护一套顺序，写入前固定作用域。
        val favoritesView = favoritesOnly
        viewModelScope.launch {
            try {
                if (needsAdopt) {
                    // 暂停观察：写 sortOrder 会让旧排序的查询回流一次，界面不能看到它。
                    albumQueryJob?.cancel()
                    albumData.reorder(albums, favoritesView)
                    // 先持久化再改内存状态：保存失败时 UI 与查询仍停在原排序，不会半切换。
                    settingsData.save(
                        AlbumListSettings(
                            sortField = AlbumSortField.CUSTOM,
                            isDescending = AlbumSortField.CUSTOM.defaultDescending
                        )
                    )
                    sortField = AlbumSortField.CUSTOM
                    isDescending = AlbumSortField.CUSTOM.defaultDescending
                    // 保存是显式动作，和菜单换排序一致地走 Loading：一次性换成新顺序。
                    state = PageState.Loading
                    observeAlbums()
                    Toast.makeText(
                        context,
                        R.string.album_sort_switched_to_custom,
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    albumData.reorder(albums, favoritesView)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Failed to reorder albums", error)
                // 观察已被取消时也要恢复，否则列表会停在拖拽结果上不再跟随数据库。
                if (needsAdopt) observeAlbums()
                errorMessage(R.string.album_operation_failed)
            }
        }
    }

    /** 搜索结果是子集，重排会打散无关相册的相对顺序，因此拒绝拖拽并提示。 */
    fun notifyReorderBlocked() {
        Toast.makeText(context, R.string.album_reorder_blocked_by_search, Toast.LENGTH_SHORT).show()
    }

    /** 切换排序：先进入 Loading 让列表整体让位，新结果到达后一次性重建（对齐 EhViewer）。 */
    fun selectSortField(field: AlbumSortField) {
        if (sortField == field) return
        searchJob?.cancel()
        sortField = field
        isDescending = field.defaultDescending
        state = PageState.Loading
        persistSettings()
        observeAlbums()
    }

    fun setSortDescending(descending: Boolean) {
        if (sortField == AlbumSortField.CUSTOM || isDescending == descending) return
        // 与 selectSortField 一致：取消未到期的搜索防抖，避免排序后又被旧关键词查询一次。
        searchJob?.cancel()
        isDescending = descending
        state = PageState.Loading
        persistSettings()
        observeAlbums()
    }

    fun move(ids: Set<Long>, groupId: Long?) = perform {
        albumData.move(albums.filter { it.id in ids }, groupId)
    }

    /** 批量隐藏或取消隐藏相册（读写目录内 .nomedia 并更新数据库）。 */
    fun setHidden(ids: Set<Long>, hidden: Boolean) = perform {
        val selected = albums.filter { it.id in ids }
        if (selected.isEmpty()) return@perform
        albumData.setHidden(selected, hidden)
        val toastRes = if (hidden) R.string.album_hidden_done else R.string.album_unhidden_done
        Toast.makeText(context, toastRes, Toast.LENGTH_SHORT).show()
    }

    fun delete(ids: Set<Long>) {
        val selected = albums.filter { it.id in ids }
        if (selected.isEmpty()) return
        deleteManager.prepare(selected)
        viewModelScope.launch {
            deleteManager.delete(selected)
        }
    }

    /** 分析多选相册中可拆分的合集，产出只读预览方案。 */
    fun analyzeBatchSplit(ids: Set<Long>) {
        if (batchSplitState is BatchSplitState.Running) return
        val selected = albums.filter { it.id in ids }
        if (selected.isEmpty()) {
            batchSplitState = BatchSplitState.Empty
            return
        }
        batchSplitState = BatchSplitState.Analyzing(analyzedAlbums = 0, totalSelected = selected.size)
        viewModelScope.launch {
            try {
                val items = mutableListOf<BatchSplitItem>()
                selected.forEachIndexed { index, album ->
                    val plan = splitAnalyzer.analyze(album.albumPath)
                    if (plan != null && plan.isSplittable) {
                        items += BatchSplitItem(album = album, plan = plan)
                    }
                    batchSplitState = BatchSplitState.Analyzing(
                        analyzedAlbums = index + 1,
                        totalSelected = selected.size
                    )
                }
                batchSplitState = if (items.isEmpty()) {
                    BatchSplitState.Empty
                } else {
                    BatchSplitState.Preview(
                        items = items,
                        skippedAlbums = selected.size - items.size
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Failed to analyze batch split", error)
                batchSplitState = BatchSplitState.Idle
                errorMessage(R.string.album_operation_failed)
            }
        }
    }

    /** 按预览方案与用户勾选的相册列表逐个执行多合集目录拆分。 */
    fun confirmBatchSplit(selectedAlbumIds: Set<Long>, includeSinglePage: Boolean) {
        val preview = batchSplitState as? BatchSplitState.Preview ?: return
        val targets = preview.items.filter {
            it.album.id in selectedAlbumIds && it.plan.selectedGroups(includeSinglePage).isNotEmpty()
        }
        if (targets.isEmpty()) {
            batchSplitState = BatchSplitState.Empty
            return
        }
        viewModelScope.launch {
            var splitAlbums = 0
            var splitCollections = 0
            var movedFiles = 0
            var failedFiles = 0
            try {
                targets.forEachIndexed { index, item ->
                    val displayName = item.album.displayTitle.ifBlank { item.album.name }
                    batchSplitState = BatchSplitState.Running(
                        completedAlbums = index,
                        totalAlbums = targets.size,
                        currentAlbumName = displayName,
                        splitCollections = splitCollections,
                        movedFiles = movedFiles,
                        failedFiles = failedFiles
                    )
                    val result = collectionSplitter.splitAlbum(
                        plan = item.plan,
                        includeSinglePage = includeSinglePage,
                        onCollectionProgress = { doneCols, doneFiles, doneFailed ->
                            batchSplitState = BatchSplitState.Running(
                                completedAlbums = index,
                                totalAlbums = targets.size,
                                currentAlbumName = displayName,
                                splitCollections = splitCollections + doneCols,
                                movedFiles = movedFiles + doneFiles,
                                failedFiles = failedFiles + doneFailed
                            )
                        }
                    )
                    if (result.splitCollections > 0) splitAlbums++
                    splitCollections += result.splitCollections
                    movedFiles += result.movedFiles
                    failedFiles += result.failedFiles
                    batchSplitState = BatchSplitState.Running(
                        completedAlbums = index + 1,
                        totalAlbums = targets.size,
                        currentAlbumName = displayName,
                        splitCollections = splitCollections,
                        movedFiles = movedFiles,
                        failedFiles = failedFiles
                    )
                }
                batchSplitState = BatchSplitState.Done(
                    splitAlbums = splitAlbums,
                    splitCollections = splitCollections,
                    movedFiles = movedFiles,
                    failedFiles = failedFiles
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Failed to execute batch split", error)
                batchSplitState = BatchSplitState.Idle
                errorMessage(R.string.album_operation_failed)
            }
        }
    }

    fun resetBatchSplit() {
        if (batchSplitState !is BatchSplitState.Running) {
            batchSplitState = BatchSplitState.Idle
        }
    }

    /** 将多选相册的图片聚合到用户指定的 [targetPath]（默认共同父目录），移空后清理空子目录并重扫。 */
    fun confirmBatchAggregate(ids: Set<Long>, targetPath: String) {
        if (batchAggregateState is BatchAggregateState.Running) return
        val trimmedTarget = targetPath.trim()
        if (trimmedTarget.isEmpty() || !trimmedTarget.startsWith("/")) {
            errorMessage(R.string.album_aggregate_invalid_target)
            return
        }
        val selected = albums.filter { it.id in ids }
        if (selected.isEmpty()) return
        val sourcePaths = selected.map { it.albumPath }
        batchAggregateState = BatchAggregateState.Running(
            completedDirs = 0,
            totalDirs = sourcePaths.size
        )
        viewModelScope.launch {
            try {
                val summary = collectionAggregator.aggregate(
                    sourceAlbumPaths = sourcePaths,
                    targetPath = trimmedTarget,
                    onProgress = { doneDirs, moved, skipped, failed, removed ->
                        batchAggregateState = BatchAggregateState.Running(
                            completedDirs = doneDirs,
                            totalDirs = sourcePaths.size,
                            movedFiles = moved,
                            skippedExisting = skipped,
                            failedFiles = failed,
                            removedEmptyDirs = removed
                        )
                    }
                )
                batchAggregateState = BatchAggregateState.Done(
                    movedFiles = summary.movedFiles,
                    skippedExisting = summary.skippedExisting,
                    failedFiles = summary.failedFiles,
                    removedEmptyDirs = summary.removedEmptyDirs
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Failed to aggregate albums into $trimmedTarget", error)
                batchAggregateState = BatchAggregateState.Idle
                errorMessage(R.string.album_operation_failed)
            }
        }
    }

    fun resetBatchAggregate() {
        if (batchAggregateState !is BatchAggregateState.Running) {
            batchAggregateState = BatchAggregateState.Idle
        }
    }

    private fun observeUngroupedAlbumCount() {
        ungroupedCountJob?.cancel()
        ungroupedCountJob = viewModelScope.launch {
            albumData.observeUngroupedAlbumCount()
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Failed to observe ungrouped album count", error)
                    ungroupedAlbumCount = 0
                }
                .collect { ungroupedAlbumCount = it }
        }
    }

    private fun observeFavoriteCount() {
        favoriteCountJob?.cancel()
        favoriteCountJob = viewModelScope.launch {
            albumData.observeFavoriteCount()
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Failed to observe favorite album count", error)
                    favoriteCount = 0
                }
                .collect { favoriteCount = it }
        }
    }

    private fun observeGroups() {
        groupJob?.cancel()
        groupJob = viewModelScope.launch {
            groupData.groupsWithAlbumCounts
                .catch { error ->
                    if (error is CancellationException) throw error
                    errorMessage(R.string.page_albums_load_failed)
                }
                .collect { updatedGroups ->
                    groupsWithCounts = updatedGroups
                    val currentGroupId = selectedGroupId
                    if (currentGroupId != null &&
                        updatedGroups.none { it.group.id == currentGroupId }
                    ) {
                        selectedGroupId = null
                        observeAlbums()
                    }
                }
        }
    }

    private fun observeAlbums() {
        albumQueryJob?.cancel()
        // 已有内容时保留旧列表，避免分组切换出现整页 Loading 和列表重建。
        if (state !is PageState.Content) {
            state = PageState.Loading
        }
        // 查询参数在启动前确定，旧任务不能读取下一次查询参数。
        val groupId = selectedGroupId
        val keyword = searchInput
        val field = sortField
        val descending = isDescending
        val onlyFavorites = favoritesOnly
        val query = AlbumQuery(groupId, keyword, field, descending, onlyFavorites)
        albumQueryJob = viewModelScope.launch {
            albumData.observeAlbums(query)
                .asPageStates(R.string.page_albums_load_failed) { albums ->
                    PageState.Content(AlbumContent(albums))
                }
                .collect { nextState ->
                    // asPageStates 每次重新订阅都会先发 Loading；已有内容时忽略它。
                    if (nextState is PageState.Loading && state is PageState.Content) {
                        return@collect
                    }
                    state = nextState
                }
        }
    }

    private fun persistSettings() {
        viewModelScope.launch {
            try {
                settingsData.save(
                    AlbumListSettings(
                        sortField = sortField,
                        isDescending = isDescending
                    )
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Failed to persist album list settings", error)
                errorMessage(R.string.album_operation_failed)
            }
        }
    }

    private fun perform(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Album operation failed", error)
                errorMessage(R.string.album_operation_failed)
            }
        }
    }

    private fun errorMessage(@StringRes messageRes: Int) {
        Toast.makeText(context, messageRes, Toast.LENGTH_SHORT).show()
    }

    private companion object {
        const val TAG = "AlbumViewModel"
    }
}

data class AlbumContent(val albums: List<AlbumEntity>)

data class BatchSplitItem(
    val album: AlbumEntity,
    val plan: CollectionSplitPlan
)

/** 批量拆分多选相册的状态机，避免用多个布尔字段拼凑中间态。 */
sealed interface BatchSplitState {
    data object Idle : BatchSplitState
    data class Analyzing(
        val analyzedAlbums: Int,
        val totalSelected: Int
    ) : BatchSplitState
    data object Empty : BatchSplitState
    data class Preview(
        val items: List<BatchSplitItem>,
        val skippedAlbums: Int
    ) : BatchSplitState {
        val singlePageCount: Int
            get() = items.sumOf { it.plan.singlePageGroupCount }
        val unmatchedCount: Int
            get() = items.sumOf { it.plan.unmatchedCount }
        fun splittableAlbumCount(includeSinglePage: Boolean): Int =
            items.count { it.plan.selectedGroups(includeSinglePage).isNotEmpty() }
        fun totalCollections(includeSinglePage: Boolean): Int =
            items.sumOf { it.plan.selectedGroups(includeSinglePage).size }
        fun totalFiles(includeSinglePage: Boolean): Int =
            items.sumOf { item -> item.plan.selectedGroups(includeSinglePage).sumOf { it.files.size } }
    }
    data class Running(
        val completedAlbums: Int,
        val totalAlbums: Int,
        val currentAlbumName: String,
        val splitCollections: Int = 0,
        val movedFiles: Int = 0,
        val failedFiles: Int = 0
    ) : BatchSplitState
    data class Done(
        val splitAlbums: Int,
        val splitCollections: Int,
        val movedFiles: Int,
        val failedFiles: Int
    ) : BatchSplitState
}

/** 批量聚合多个相册目录的状态机。 */
sealed interface BatchAggregateState {
    data object Idle : BatchAggregateState
    data class Running(
        val completedDirs: Int,
        val totalDirs: Int,
        val movedFiles: Int = 0,
        val skippedExisting: Int = 0,
        val failedFiles: Int = 0,
        val removedEmptyDirs: Int = 0
    ) : BatchAggregateState
    data class Done(
        val movedFiles: Int,
        val skippedExisting: Int,
        val failedFiles: Int,
        val removedEmptyDirs: Int
    ) : BatchAggregateState
}
