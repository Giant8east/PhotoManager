/** 相册详情观察完整图片索引和目录摘要，负责收藏切换；删除由相册库统一管理。 */
package com.giant8east.photomanager.pages.albumdetail

import android.content.Context
import android.util.Log
import android.widget.Toast
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.compose.runtime.*
import com.giant8east.photomanager.R
import com.giant8east.photomanager.ui.state.*
import com.giant8east.photomanager.data.database.PhotoEntity
import kotlinx.coroutines.Job
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.giant8east.photomanager.data.album.AlbumData
import com.giant8east.photomanager.data.album.AlbumSyncData
import com.giant8east.photomanager.data.album.RefreshAlbumResult
import com.giant8east.photomanager.data.database.AlbumEntity
import com.giant8east.photomanager.data.database.AlbumTagEntity
import com.giant8east.photomanager.data.media.AnimatedHeaderDetector
import com.giant8east.photomanager.data.split.CollectionSplitAnalyzer
import com.giant8east.photomanager.data.split.CollectionSplitPlan
import com.giant8east.photomanager.data.split.CollectionSplitter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject

@HiltViewModel(assistedFactory = AlbumDetailViewModel.Factory::class)
class AlbumDetailViewModel @AssistedInject constructor(
    private val albumData: AlbumData,
    private val albumSyncData: AlbumSyncData,
    private val splitAnalyzer: CollectionSplitAnalyzer,
    private val collectionSplitter: CollectionSplitter,
    private val animatedHeaderDetector: AnimatedHeaderDetector,
    @ApplicationContext private val context: Context,
    @Assisted private val albumId: Long,
    @Assisted private val albumPath: String
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(albumId: Long, albumPath: String): AlbumDetailViewModel
    }

    var state by mutableStateOf<PageState<AlbumDetailUiState>>(PageState.Loading)
        private set
    var splitPreview by mutableStateOf<CollectionSplitPlan?>(null)
        private set
    var splitProgress by mutableStateOf<SingleSplitProgress?>(null)
        private set
    val isSplitting: Boolean get() = splitProgress != null
    private var loadJob: Job? = null
    private var refreshJob: Job? = null
    private val requestedAnimatedIds = HashSet<Long>()

    init {
        observeAlbum()
    }

    private fun observeAlbum() {
        loadJob?.cancel()
        state = PageState.Loading
        loadJob = viewModelScope.launch {
            albumData.observeAlbumDetail(albumId)
                .asPageStates(R.string.page_detail_load_failed) { detail ->
                    when {
                        detail == null -> PageState.Message(
                            UiText.Resource(R.string.page_album_missing),
                            canRetry = true
                        )
                        else -> PageState.Content(
                            AlbumDetailUiState(detail.album, detail.photos, detail.tags)
                        )
                    }
                }.collect { state = it }
        }
    }

    /** 读取失败后重新订阅 Room；不触发目录扫描。 */
    fun retryLoad() = observeAlbum()

    /** 对即将展示或预加载的图片批量检测动图文件头并回写 Room，已检测或已提交的自动跳过。 */
    fun ensureAnimatedDetected(photos: List<PhotoEntity>) {
        val pending = photos.filter { animatedHeaderDetector.needsCheck(it) && requestedAnimatedIds.add(it.id) }
        if (pending.isEmpty()) return
        viewModelScope.launch {
            try {
                animatedHeaderDetector.detectAndPersist(pending)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Failed to detect animated headers for album $albumId", error)
            }
        }
    }

    fun refreshDirectory(onFinished: (Boolean) -> Unit) {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            try {
                when (val result = albumSyncData.refreshAlbum(albumPath)) {
                    RefreshAlbumResult.Updated -> {
                        Toast.makeText(context, R.string.album_refresh_success, Toast.LENGTH_SHORT).show()
                        onFinished(true)
                    }
                    RefreshAlbumResult.Removed -> {
                        Toast.makeText(context, R.string.album_record_removed, Toast.LENGTH_SHORT).show()
                        onFinished(false)
                    }
                    RefreshAlbumResult.Cancelled -> {
                        Toast.makeText(context, R.string.album_refresh_busy, Toast.LENGTH_SHORT).show()
                        onFinished(true)
                    }
                    is RefreshAlbumResult.Failed -> {
                        val message = result.message ?: context.getString(R.string.album_detail_refresh_failed)
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        onFinished(true)
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Failed to refresh album directory: $albumPath", error)
                Toast.makeText(
                    context,
                    error.toUiText(R.string.album_detail_refresh_failed).resolve(context),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    /** 切换收藏状态，收藏与分组互不影响。 */
    fun toggleFavorite() {
        val album = (state as? PageState.Content)?.value?.album ?: return
        viewModelScope.launch {
            try {
                albumData.setFavorite(album.id, !album.isFavorite)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Failed to toggle favorite for album ${album.id}", error)
                Toast.makeText(context, R.string.album_operation_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** 切换当前相册的 `.nomedia` 隐藏状态。 */
    fun toggleHidden() {
        val album = (state as? PageState.Content)?.value?.album ?: return
        val targetHidden = !album.isHidden
        viewModelScope.launch {
            try {
                albumData.setHidden(listOf(album), targetHidden)
                val toastRes = if (targetHidden) R.string.album_hidden_done else R.string.album_unhidden_done
                Toast.makeText(context, toastRes, Toast.LENGTH_SHORT).show()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Failed to toggle hidden for album ${album.id}", error)
                Toast.makeText(context, R.string.album_operation_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** 扫描当前目录，检测是否包含可拆分的多合集图片；满足条件则弹出预览确认。 */
    fun analyzeSplitCollections() {
        if (isSplitting) return
        viewModelScope.launch {
            try {
                val plan = splitAnalyzer.analyze(albumPath)
                if (plan == null || !plan.isSplittable) {
                    Toast.makeText(context, R.string.album_split_none_detected, Toast.LENGTH_SHORT).show()
                } else {
                    splitPreview = plan
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Failed to analyze split collections for $albumPath", error)
                Toast.makeText(context, R.string.album_operation_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun dismissSplitPreview() {
        if (!isSplitting) splitPreview = null
    }

    /** 确认执行多合集目录拆分；若拆分后原目录已无图片则通过回调退出详情页。 */
    fun confirmSplitCollections(includeSinglePage: Boolean, onCompleted: (Boolean) -> Unit) {
        val plan = splitPreview ?: return
        if (isSplitting) return
        val totalCollections = plan.selectedGroups(includeSinglePage).size
        splitProgress = SingleSplitProgress(
            completedCollections = 0,
            totalCollections = totalCollections,
            movedFiles = 0,
            failedFiles = 0
        )
        viewModelScope.launch {
            try {
                val result = collectionSplitter.splitAlbum(
                    plan = plan,
                    includeSinglePage = includeSinglePage,
                    onCollectionProgress = { doneCols, doneFiles, doneFailed ->
                        splitProgress = SingleSplitProgress(
                            completedCollections = doneCols,
                            totalCollections = totalCollections,
                            movedFiles = doneFiles,
                            failedFiles = doneFailed
                        )
                    }
                )
                splitPreview = null
                val message = context.getString(
                    R.string.album_split_success,
                    result.splitCollections,
                    result.movedFiles
                )
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                onCompleted(result.parentStillHasPhotos)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Failed to split collections for $albumPath", error)
                Toast.makeText(context, R.string.album_operation_failed, Toast.LENGTH_SHORT).show()
            } finally {
                splitProgress = null
            }
        }
    }

    private companion object {
        const val TAG = "AlbumDetailViewModel"
    }
}

data class SingleSplitProgress(
    val completedCollections: Int,
    val totalCollections: Int,
    val movedFiles: Int,
    val failedFiles: Int
)

data class AlbumDetailUiState(
    val album: AlbumEntity,
    val photos: List<PhotoEntity>,
    val tags: List<AlbumTagEntity> = emptyList()
)
