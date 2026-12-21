/** 远端相册页的 ViewModel：经 LanClient 配对后分页拉取对方相册，只在线浏览、不做下载。 */
package com.giant8east.photomanager.pages.lan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.giant8east.photomanager.data.database.AlbumDao
import com.giant8east.photomanager.data.lan.RemoteAlbumKey
import com.giant8east.photomanager.data.lan.RemoteDownloadManager
import com.giant8east.photomanager.data.lan.RemoteDownloadStatus
import com.giant8east.photomanager.data.lan.RemoteDownloadTask
import com.giant8east.photomanager.lan.LocalAddress
import com.giant8east.photomanager.lan.WifiAddress
import com.giant8east.photomanager.model.AlbumSortField
import com.giant8east.photomanager.lan.client.LanClient
import com.giant8east.photomanager.lan.client.LanEventStream
import com.giant8east.photomanager.lan.client.RemoteAlbumPagingSource
import com.giant8east.photomanager.lan.client.RemoteAlbumQuery
import com.giant8east.photomanager.lan.protocol.LanAlbumDto
import com.giant8east.photomanager.data.search.SearchHistoryData
import com.giant8east.photomanager.data.search.SearchHistoryRules
import com.giant8east.photomanager.data.search.SearchHistoryScope
import com.giant8east.photomanager.data.search.SearchQueryParser
import com.giant8east.photomanager.lan.protocol.LanTagDto
import com.giant8east.photomanager.pages.common.SearchSuggestion
import com.giant8east.photomanager.lan.protocol.LanDevice
import com.giant8east.photomanager.lan.protocol.LanGroupDto
import com.giant8east.photomanager.ui.state.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** 与对端的连接状态。页面只在不是 [CONNECTED] 时显示一行提示，正常浏览时不打扰。 */
enum class RemoteLinkState {
    /** 正在建立推送连接（首次进入页面、或断线后的重连过程中）。 */
    CONNECTING,

    /** 通道活着：刚收到过对端的心跳。 */
    CONNECTED,

    /** 连不上：对端关共享、进程退出、掉线，或本机没有 Wi-Fi。 */
    OFFLINE
}

@HiltViewModel
class RemoteAlbumViewModel @Inject constructor(
    private val lanClient: LanClient,
    private val eventStream: LanEventStream,
    private val localAddress: LocalAddress,
    private val downloadManager: RemoteDownloadManager,
    private val albumDao: AlbumDao,
    private val searchHistoryData: SearchHistoryData
) : ViewModel() {
    /** 直接透传下载管理器的只读状态流，不额外写搬运协程（遵循 AGENTS.md）。 */
    val downloadTasks: StateFlow<Map<RemoteAlbumKey, RemoteDownloadTask>> = downloadManager.tasks

    /** 本机已从当前设备下载过的远端相册 ID 集合，进入页面即可标出"已下载"。 */
    var downloadedAlbumIds by mutableStateOf<Set<Long>>(emptySet())
        private set

    var device by mutableStateOf<LanDevice?>(null)
        private set
    var groups by mutableStateOf<List<LanGroupDto>>(emptyList())
        private set
    var ungroupedCount by mutableIntStateOf(0)
        private set
    /** null 表示未分组视图，与本地相册页的语义一致。 */
    var selectedGroupId by mutableStateOf<Long?>(null)
        private set
    /** 分组加载失败时的一行提示；相册列表自己的失败由 Paging 的 LoadState 表达。 */
    var groupsMessage by mutableStateOf<UiText?>(null)
        private set

    /** 搜索框内容：仅在回车提交、点选历史/Tag 时触发远端查询，输入过程只刷新补全建议。 */
    var searchInput by mutableStateOf("")
        private set
    private var rawSearchHistory by mutableStateOf<List<String>>(emptyList())
    private var tagSuggestions by mutableStateOf<List<LanTagDto>>(emptyList())
    /** 远端搜索下拉候选：本机保存的远端历史在前，宿主返回的 Tag 补全在后。 */
    val searchSuggestions: List<SearchSuggestion>
        get() {
            val historyItems = SearchHistoryRules.filter(rawSearchHistory, searchInput)
                .map(SearchSuggestion::History)
            val tagItems = tagSuggestions.map {
                SearchSuggestion.Tag(it.namespace, it.value, it.albumCount)
            }
            return historyItems + tagItems
        }

    /** 远端默认按"自定义"（对方的手动顺序）排序，与本地相册页的默认一致；换字段时字段与方向一起发。 */
    var sortField by mutableStateOf(AlbumSortField.CUSTOM)
        private set
    var isDescending by mutableStateOf(AlbumSortField.CUSTOM.defaultDescending)
        private set

    private var suggestionJob: Job? = null
    private var groupsJob: Job? = null
    private var downloadedJob: Job? = null

    /** 与对端的连接状态；只在页面可见时维护。 */
    var linkState by mutableStateOf(RemoteLinkState.CONNECTING)
        private set

    private var watchJob: Job? = null

    /** null = 还没选设备，此时不建 Pager，页面自然停在加载态。 */
    private val queries = MutableStateFlow<RemoteAlbumQuery?>(null)

    /**
     * 分页数据源：查询条件一变就换一个 Pager（flatMapLatest 会取消旧页的在途加载）。
     * cachedIn 让配置变化（旋转屏幕）后不重新拉第一页。
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val albums: Flow<PagingData<LanAlbumDto>> = queries
        .filterNotNull()
        .flatMapLatest { query ->
            var isInitialLoad = true
            Pager(
                // initialLoadSize = PAGE_SIZE + prefetchDistance = 1：避免首屏一次拉 3 倍量或刚划就预取下一页
                config = PagingConfig(
                    pageSize = PAGE_SIZE,
                    initialLoadSize = PAGE_SIZE,
                    prefetchDistance = 1,
                    enablePlaceholders = false
                ),
                pagingSourceFactory = {
                    val delayRefresh = !isInitialLoad
                    isInitialLoad = false
                    RemoteAlbumPagingSource(
                        lanClient = lanClient,
                        query = query,
                        refreshDelayMillis = if (delayRefresh) REFRESH_DELAY_MILLIS else 0L,
                        appendDelayMillis = APPEND_DELAY_MILLIS
                    )
                }
            ).flow
        }
        .cachedIn(viewModelScope)

    init {
        viewModelScope.launch {
            searchHistoryData.observeHistory(SearchHistoryScope.REMOTE).collect {
                rawSearchHistory = it
            }
        }
    }

    fun load(target: LanDevice) {
        if (device == target && queries.value != null) return
        device = target
        selectedGroupId = null
        observeDownloadedAlbums(target)
        refreshGroups()
        rebuildQuery()
    }

    private fun observeDownloadedAlbums(target: LanDevice) {
        downloadedJob?.cancel()
        val deviceKey = target.deviceId ?: target.address
        downloadedJob = viewModelScope.launch {
            albumDao.observeDownloadedAlbumsByDeviceQuery(deviceKey).collect { list ->
                downloadedAlbumIds = list.mapNotNull { it.remoteAlbumId }.toSet()
            }
        }
    }

    /** 批量下载选中的远端相册。 */
    fun downloadAlbums(selected: List<LanAlbumDto>) {
        val target = device ?: return
        downloadManager.enqueue(target, selected)
    }

    /** 单项右下角播放/暂停按钮：下载或排队中则取消，否则开始下载（已下载则触发增量对比刷新）。 */
    fun toggleAlbumDownload(album: LanAlbumDto) {
        val target = device ?: return
        val key = RemoteAlbumKey.of(target, album.id)
        val status = downloadManager.tasks.value[key]?.status
        if (status is RemoteDownloadStatus.Queued || status is RemoteDownloadStatus.Downloading) {
            downloadManager.cancelOne(key)
        } else {
            downloadManager.enqueue(target, listOf(album))
        }
    }

    fun onSearchInputChange(value: String) {
        if (searchInput == value) return
        searchInput = value
        refreshTagSuggestions(value)
    }

    fun submitSearch() {
        val trimmed = searchInput.trim()
        if (trimmed.isNotEmpty()) {
            recordSearchQuery(trimmed)
        }
        suggestionJob?.cancel()
        tagSuggestions = emptyList()
        rebuildQuery()
    }

    fun applyTagSearch(namespace: String, value: String) {
        val token = SearchQueryParser.formatTagToken(namespace, value)
        recordSearchQuery(token)
        suggestionJob?.cancel()
        tagSuggestions = emptyList()
        searchInput = token
        rebuildQuery()
    }

    fun selectHistorySuggestion(query: String) {
        recordSearchQuery(query)
        suggestionJob?.cancel()
        tagSuggestions = emptyList()
        searchInput = query
        rebuildQuery()
    }

    fun deleteHistorySuggestion(query: String) {
        viewModelScope.launch {
            searchHistoryData.removeQuery(SearchHistoryScope.REMOTE, query)
        }
    }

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
        rebuildQuery()
    }

    private fun recordSearchQuery(query: String) {
        viewModelScope.launch {
            searchHistoryData.addQuery(SearchHistoryScope.REMOTE, query)
        }
    }

    private fun refreshTagSuggestions(input: String) {
        suggestionJob?.cancel()
        val host = device ?: return
        val target = SearchQueryParser.extractSuggestionTarget(input)
        if (target == null) {
            tagSuggestions = emptyList()
            return
        }
        suggestionJob = viewModelScope.launch {
            delay(TAG_SUGGEST_DEBOUNCE_MILLIS)
            runCatching {
                lanClient.tagSuggestions(
                    device = host,
                    query = target.keyword,
                    namespace = target.namespace
                )
            }.onSuccess {
                tagSuggestions = it
            }.onFailure { error ->
                if (error is CancellationException) throw error
                tagSuggestions = emptyList()
            }
        }
    }

    fun selectSortField(field: AlbumSortField) {
        sortField = field
        isDescending = field.defaultDescending
        rebuildQuery()
    }

    fun setSortDescending(descending: Boolean) {
        isDescending = descending
        rebuildQuery()
    }

    /** 换分组、换排序、换关键词都走这里：查询条件一变就换一个 Pager，旧的那页自动取消。 */
    private fun rebuildQuery() {
        val target = device ?: return
        queries.value = RemoteAlbumQuery(
            device = target,
            groupId = selectedGroupId,
            query = searchInput.trim().takeIf { it.isNotEmpty() },
            sortField = sortField,
            descending = isDescending
        )
    }

    /** 分组（右抽屉）单独加载：它失败不该挡住相册列表本身。 */
    fun refreshGroups() {
        val target = device ?: return
        groupsJob?.cancel()
        groupsMessage = null
        groupsJob = viewModelScope.launch {
            runCatching { lanClient.groups(target) }
                .onSuccess { result ->
                    groups = result.groups
                    ungroupedCount = result.ungroupedCount
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    groupsMessage = error.toLanUiText()
                }
        }
    }

    fun selectGroup(groupId: Long?) {
        if (selectedGroupId == groupId) return
        selectedGroupId = groupId
        // 换分组 = 换查询条件：新 Pager 从 offset 0 开始，不再复用上一组的已加载页
        rebuildQuery()
    }

    /**
     * 开始盯住 [target] 是否还在线：一条 SSE 连接，断了就按退避重连。
     *
     * 幂等：页面反复可见（切后台再回来）不会叠出第二条连接。
     */
    fun startWatching(target: LanDevice) {
        if (watchJob?.isActive == true) return
        watchJob = viewModelScope.launch {
            var failures = 0
            while (isActive) {
                linkState = RemoteLinkState.CONNECTING
                try {
                    watchRound(target)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // 断线原因不影响处理：掉线、读超时、配对失败，接下来都是"重连"
                }
                // 这一轮连上过就从最短间隔重新退避；一直连不上才逐步拉长
                failures = if (linkState == RemoteLinkState.CONNECTED) 0 else failures + 1
                linkState = RemoteLinkState.OFFLINE
                delay(reconnectDelay(failures))
            }
        }
    }

    /** 页面不可见时断开：一条每秒都在收字节的连接没必要在后台耗电。 */
    fun stopWatching() {
        watchJob?.cancel()
        watchJob = null
        // 阻塞在 socket 读上的线程不会自己检查协程状态，必须显式关掉连接
        eventStream.cancel()
    }

    /**
     * 一轮监听，三种结束方式：对端关闭连接、读超时、本机 Wi-Fi 断开。
     *
     * 本机 Wi-Fi 断开要单独盯：那时 socket 是静默的，要等 4 秒读超时才报错，
     * 而系统回调几十毫秒就能告诉我们。
     */
    private suspend fun watchRound(target: LanDevice) = coroutineScope {
        val stream = launch {
            eventStream.watch(target).collect { linkState = RemoteLinkState.CONNECTED }
        }
        val networkGone = launch {
            // 热点主机端没有 Wi-Fi STA（localAddress.ipv4 恒为 Absent），只盯 ipv4 会把热点连接秒杀；
            // 有 Wi-Fi STA 时先借系统回调秒级感知断开，若连热点也没有就立刻掐断，否则回退到 watch() 继续盯热点。
            if (localAddress.ipv4.value is WifiAddress.Present) {
                localAddress.ipv4.first { it !is WifiAddress.Present }
                if (localAddress.currentAddress() == null) {
                    stream.cancel()
                    // 等价于直接结束当前 launch 协程
                    return@launch
                }
            }
            localAddress.watch().first { it == null }
            stream.cancel()
        }
        // 语法糖：join() 只等结束，不取返回值；stream 抛异常时由 coroutineScope 这里重新抛出
        stream.join()
        networkGone.cancel()
    }

    /** 重连退避 1s → 2s → 4s，最多 5s：对端重启一般几秒内就回来。 */
    private fun reconnectDelay(failures: Int): Long =
        (BASE_RECONNECT_DELAY_MILLIS shl failures.coerceAtMost(3)).coerceAtMost(MAX_RECONNECT_DELAY_MILLIS)

    override fun onCleared() {
        stopWatching()
        super.onCleared()
    }

    private companion object {
        /** 与服务端默认页大小无关：Paging 每页 30 条，服务端只是上限 200。 */
        const val PAGE_SIZE = 30

        /** 远端 Tag 自动补全轻防抖，避免每个按键都发一次局域网请求。 */
        const val TAG_SUGGEST_DEBOUNCE_MILLIS = 150L

        /** 第一次重连的间隔，之后每次翻倍。 */
        const val BASE_RECONNECT_DELAY_MILLIS = 1_000L

        /** 重连间隔上限：再长用户就会觉得"卡住了"。 */
        const val MAX_RECONNECT_DELAY_MILLIS = 5_000L

        /** 局域网下拉刷新最短视觉停留时长，避免圆球一闪而逝。 */
        const val REFRESH_DELAY_MILLIS = 1_000L

        /** 局域网触底加载下一页视觉停留时长，让底部动画条清晰可见。 */
        const val APPEND_DELAY_MILLIS = 1_200L
    }
}