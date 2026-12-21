/** 相册详情整页滚动，画廊使用完整图片索引，缩略图由惰性网格按需加载。 */
package com.giant8east.photomanager.pages.albumdetail

import android.annotation.SuppressLint
import android.content.Context
import android.widget.Toast
import com.giant8east.photomanager.ui.state.PageContent
import android.text.format.Formatter
import com.giant8east.photomanager.R
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.decode.BitmapFactoryDecoder
import coil.imageLoader
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.size.Precision
import com.giant8east.photomanager.data.database.AlbumEntity
import com.giant8east.photomanager.data.database.AlbumTagEntity
import com.giant8east.photomanager.data.database.PhotoEntity
import com.giant8east.photomanager.data.media.PhotoFormat
import com.giant8east.photomanager.data.parse.AlbumNameParser
import com.giant8east.photomanager.navigation.AppNavigator
import com.giant8east.photomanager.navigation.LocalIsNavTransitioning
import com.giant8east.photomanager.pages.common.AppLazyColumnScrollbar
import com.giant8east.photomanager.pages.common.HeroCoverImage
import com.giant8east.photomanager.pages.common.ThumbnailImage
import com.giant8east.photomanager.ui.format.rememberAlbumModifiedTimeText
import com.giant8east.photomanager.ui.theme.appColors
import com.giant8east.photomanager.pages.photoviewer.PhotoViewerPage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.time.Duration.Companion.milliseconds

private const val THUMBNAIL_DECODE_WIDTH_PX = 360
private const val THUMBNAIL_DECODE_HEIGHT_PX = 540
// 详情页分阶段错峰加载：网格在 Hero 显示后再延后 500ms 展示，同时在此窗口预加载首屏及下方若干行
private const val GRID_REVEAL_DELAY_MILLIS = 500L
private const val PRELOAD_INITIAL_ROWS = 4
private const val PRELOAD_LOOKAHEAD_ROWS = 3

private enum class DetailRevealStage {
    LOADING,
    HERO_ONLY,
    GRID_READY
}

private fun photoThumbnailCacheKey(thumbnailUri: String, modifiedAt: String?): String =
    "$thumbnailUri|$modifiedAt|gallery-static"

private fun buildThumbnailPreloadRequest(
    context: Context,
    uri: String,
    memoryCacheKey: String
): ImageRequest = ImageRequest.Builder(context)
    .data(uri)
    .decoderFactory(BitmapFactoryDecoder.Factory())
    .size(THUMBNAIL_DECODE_WIDTH_PX, THUMBNAIL_DECODE_HEIGHT_PX)
    .precision(Precision.INEXACT)
    .memoryCacheKey(memoryCacheKey)
    .build()

@Composable
fun AlbumDetailPage(
    navigator: AppNavigator,
    album: AlbumEntity,
    onTagClick: ((namespace: String, value: String) -> Unit)? = null,
    viewModel: AlbumDetailViewModel = hiltViewModel<AlbumDetailViewModel, AlbumDetailViewModel.Factory>(
        creationCallback = { it.create(album.id, album.albumPath) }
    )
) {
    BackHandler { navigator.pop() }
    PageContent(viewModel.state, onRetry = viewModel::retryLoad) { content ->
        val context = LocalContext.current
        val preloadedThumbIds = remember(content.album.id) { HashSet<Long>() }
        val onPreloadRange: (List<PhotoEntity>) -> Unit = { slice ->
            viewModel.ensureAnimatedDetected(slice)
            val imageLoader = context.imageLoader
            val memoryCache = imageLoader.memoryCache
            for (photo in slice) {
                if (!preloadedThumbIds.add(photo.id)) continue
                val key = photoThumbnailCacheKey(photo.contentUri, photo.modifiedAt)
                if (memoryCache?.get(MemoryCache.Key(key)) != null) continue
                imageLoader.enqueue(buildThumbnailPreloadRequest(context, photo.contentUri, key))
            }
        }
        AlbumDetailContent(
            navigator = navigator,
            content = content,
            // 局域网下载来的相册显示来源设备名，本机相册显示"本地"
            sourceLabel = content.album.sourceName.ifEmpty { stringResource(R.string.album_detail_local) },
            onRefreshDirectory = viewModel::refreshDirectory,
            onToggleFavorite = viewModel::toggleFavorite,
            onToggleHidden = viewModel::toggleHidden,
            onSplitCollections = viewModel::analyzeSplitCollections,
            onTagClick = onTagClick,
            onPreloadRange = onPreloadRange,
            onOpenViewer = { index ->
                navigator.pushTo(useSafeArea = false) {
                    PhotoViewerPage(navigator, content.album.id, index)
                }
            }
        )
    }

    val splitPlan = viewModel.splitPreview
    if (splitPlan != null) {
        val progress = viewModel.splitProgress
        if (progress != null) {
            AlertDialog(
                onDismissRequest = {},
                title = { Text(stringResource(R.string.album_split_dialog_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                stringResource(
                                    R.string.album_split_progress_collections,
                                    progress.completedCollections,
                                    progress.totalCollections
                                )
                            )
                        }
                        Text(
                            stringResource(
                                R.string.album_split_progress_files,
                                progress.completedCollections,
                                progress.movedFiles
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (progress.failedFiles > 0) {
                            Text(
                                stringResource(R.string.album_split_progress_failed, progress.failedFiles),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                confirmButton = {}
            )
        } else {
            var includeSinglePage by remember(splitPlan) { mutableStateOf(true) }
            val selected = splitPlan.selectedGroups(includeSinglePage)
            val totalMoved = selected.sumOf { it.files.size }
            AlertDialog(
                onDismissRequest = viewModel::dismissSplitPreview,
                title = { Text(stringResource(R.string.album_split_dialog_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(
                                R.string.album_split_dialog_summary,
                                selected.size,
                                totalMoved,
                                splitPlan.unmatchedCount
                            )
                        )
                        if (splitPlan.singlePageGroupCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { includeSinglePage = !includeSinglePage }
                            ) {
                                Checkbox(
                                    checked = includeSinglePage,
                                    onCheckedChange = { includeSinglePage = it }
                                )
                                Text(
                                    stringResource(
                                        R.string.album_split_include_single,
                                        splitPlan.singlePageGroupCount
                                    )
                                )
                            }
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = viewModel::dismissSplitPreview,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text(stringResource(R.string.album_detail_cancel))
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.confirmSplitCollections(includeSinglePage) { parentStillHasPhotos ->
                                if (!parentStillHasPhotos) navigator.pop()
                            }
                        },
                        enabled = selected.isNotEmpty(),
                        colors = ButtonDefaults.textButtonColors(contentColor = appColors.actionText)
                    ) {
                        Text(stringResource(R.string.album_split_confirm))
                    }
                }
            )
        }
    }
}

/**
 * 详情页正文，本地与远端共用同一套布局：封面、标题、操作卡、统计、画廊网格。
 * 远端相册只把数据换成在线地址，并通过 [actionsEnabled] 关闭收藏与刷新。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
internal fun AlbumDetailContent(
    navigator: AppNavigator,
    content: AlbumDetailUiState,
    sourceLabel: String,
    onRefreshDirectory: ((Boolean) -> Unit) -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenViewer: (Int) -> Unit,
    actionsEnabled: Boolean = true,
    onToggleHidden: () -> Unit = {},
    onSplitCollections: (() -> Unit)? = null,
    onTagClick: ((namespace: String, value: String) -> Unit)? = null,
    // 远端详情页可将左侧"收藏"按钮替换为"下载 / 已下载"按钮
    primaryActionLabel: String? = null,
    primaryActionEnabled: Boolean = actionsEnabled,
    onPrimaryAction: (() -> Unit)? = null,
    // 未命中缓存时转场结束后展示 Hero 区域的等待时长（本地 0ms，远端 1000ms）
    heroRevealDelayMillis: Long = 0L,
    // 网格预览图地址：默认直接使用原图路径，远端页通过 ?preview=true 请求降采样缩略图
    thumbnailUriFor: (PhotoEntity) -> String = { it.contentUri },
    // 本地详情页可选传入预加载回调（提前预解码缩略图并触发动图头懒检测）；远端页传 null 避免额外网络请求
    onPreloadRange: ((List<PhotoEntity>) -> Unit)? = null
) {
    val currentAlbum = content.album
    val photos = content.photos
    val colors = MaterialTheme.colorScheme

    // 普通正文不继承宿主或按钮的文字颜色；标题栏与操作区域再按背景覆盖。
    CompositionLocalProvider(
        LocalContentColor provides colors.onBackground,
        LocalTextStyle provides TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // 手动计算列数
            val density = LocalDensity.current
            val columns = with(density) {
                galleryColumnCount(
                    maxWidth.roundToPx() - GALLERY_HORIZONTAL_PADDING.roundToPx() * 2,
                    GALLERY_TARGET_COLUMN_WIDTH.roundToPx()
                )
            }

            val context = LocalContext.current
            val isTransitioning = LocalIsNavTransitioning.current
            // 分级检查 Coil 内存缓存：
            // 1. 首张网格缩略图已缓存 -> 直接 GRID_READY（Hero + 网格带图入场）；
            // 2. 网格未缓存但 Hero 封面已缓存（上次只看到 Hero 就退出）-> 直接 HERO_ONLY，不再重新 loading；
            // 3. 均未缓存 -> LOADING，转场结束后按 heroRevealDelayMillis（本地 0ms / 远端 1s）显 Hero，再过 1s 显网格。
            var revealStage by remember {
                val memoryCache = context.imageLoader.memoryCache
                val firstPhoto = photos.firstOrNull()
                val hasGridCache = firstPhoto != null &&
                    memoryCache?.get(
                        MemoryCache.Key(
                            photoThumbnailCacheKey(thumbnailUriFor(firstPhoto), firstPhoto.modifiedAt)
                        )
                    ) != null
                val hasHeroCache = currentAlbum.coverPath.isNotEmpty() &&
                    memoryCache?.get(
                        MemoryCache.Key("${currentAlbum.coverPath}|detail-cover-animated")
                    ) != null
                mutableStateOf(
                    when {
                        hasGridCache -> DetailRevealStage.GRID_READY
                        hasHeroCache -> DetailRevealStage.HERO_ONLY
                        else -> DetailRevealStage.LOADING
                    }
                )
            }
            val currentPhotos by rememberUpdatedState(photos)
            val currentOnPreloadRange by rememberUpdatedState(onPreloadRange)
            LaunchedEffect(isTransitioning) {
                if (isTransitioning) return@LaunchedEffect
                if (revealStage == DetailRevealStage.LOADING) {
                    if (heroRevealDelayMillis > 0L) delay(heroRevealDelayMillis.milliseconds)
                    revealStage = DetailRevealStage.HERO_ONLY
                }
                if (revealStage == DetailRevealStage.HERO_ONLY) {
                    val preload = currentOnPreloadRange
                    if (preload != null && currentPhotos.isNotEmpty()) {
                        val initialCount = minOf(currentPhotos.size, columns * PRELOAD_INITIAL_ROWS)
                        preload(currentPhotos.subList(0, initialCount))
                    }
                    delay(GRID_REVEAL_DELAY_MILLIS.milliseconds)
                    revealStage = DetailRevealStage.GRID_READY
                }
            }

            if (revealStage == DetailRevealStage.LOADING) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                val listState = rememberLazyListState()
                if (onPreloadRange != null && revealStage == DetailRevealStage.GRID_READY) {
                    LaunchedEffect(listState, photos.size, columns) {
                        snapshotFlow {
                            val visible = listState.layoutInfo.visibleItemsInfo
                            val firstRow = visible.firstOrNull { it.index > 0 }?.index ?: 1
                            val lastRow = visible.lastOrNull()?.index ?: 0
                            firstRow to lastRow
                        }.distinctUntilChanged().collect { (firstRow, lastRow) ->
                            val list = currentPhotos
                            if (list.isEmpty()) return@collect
                            val startPhotoIdx = ((firstRow - 1) * columns).coerceIn(0, list.lastIndex)
                            val endPhotoExclusive = (maxOf(0, lastRow) * columns + columns * PRELOAD_LOOKAHEAD_ROWS)
                                .coerceIn(startPhotoIdx, list.size)
                            if (endPhotoExclusive > startPhotoIdx) {
                                currentOnPreloadRange?.invoke(list.subList(startPhotoIdx, endPhotoExclusive))
                            }
                        }
                    }
                }
                AppLazyColumnScrollbar(state = listState) {
                    LazyColumn(Modifier.fillMaxSize(), state = listState) {
                        item(key = "header") {
                            AlbumDetailHeader(
                                album = currentAlbum,
                                tags = content.tags,
                                sourceLabel = sourceLabel,
                                navigator = navigator,
                                onRefreshDirectory = onRefreshDirectory,
                                onToggleFavorite = onToggleFavorite,
                                onToggleHidden = onToggleHidden,
                                onSplitCollections = onSplitCollections,
                                onTagClick = onTagClick,
                                primaryActionLabel = primaryActionLabel,
                                primaryActionEnabled = primaryActionEnabled,
                                onPrimaryAction = onPrimaryAction,
                                onOpenViewer = onOpenViewer,
                                actionsEnabled = actionsEnabled
                            )
                        }

                        if (revealStage == DetailRevealStage.GRID_READY) {
                            photoGridRows(
                                items = photos,
                                columns = columns,
                                itemKey = { it.id }
                            ) { index, photo ->
                                Column(
                                    Modifier.clickable { onOpenViewer(index) },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    PhotoThumbnail(
                                        photo = photo,
                                        thumbnailUri = thumbnailUriFor(photo)
                                    )
                                    Text(
                                        stringResource(R.string.album_detail_photo_index, index + 1),
                                        color = colors.onBackground, fontSize = 14.sp, lineHeight = 20.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailDivider() {
    HorizontalDivider(
        Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
private fun PhotoThumbnail(
    photo: PhotoEntity,
    thumbnailUri: String
) {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(2 / 3f)
    ) {
        ThumbnailImage(
            uri = thumbnailUri,
            decodeWidthPx = THUMBNAIL_DECODE_WIDTH_PX,
            decodeHeightPx = THUMBNAIL_DECODE_HEIGHT_PX,
            cacheVersionKey = photo.modifiedAt,
            memoryCacheKey = photoThumbnailCacheKey(thumbnailUri, photo.modifiedAt),
            // 等价于 { w, h -> galleryThumbnailScale(w, h) }
            contentScaleFor = ::galleryThumbnailScale,
            modifier = Modifier.fillMaxSize()
        )
        PhotoFormatBadge(
            format = photo.format,
            isAnimated = photo.isAnimated || photo.format == PhotoFormat.GIF,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlbumDetailHeader(
    album: AlbumEntity,
    tags: List<AlbumTagEntity>,
    sourceLabel: String,
    navigator: AppNavigator,
    onRefreshDirectory: ((Boolean) -> Unit) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit,
    onSplitCollections: (() -> Unit)?,
    onTagClick: ((namespace: String, value: String) -> Unit)?,
    primaryActionLabel: String?,
    primaryActionEnabled: Boolean,
    onPrimaryAction: (() -> Unit)?,
    onOpenViewer: (Int) -> Unit,
    actionsEnabled: Boolean
) {
    val lastViewedIndex = album.lastViewedPhotoIndex

    Column {
        Box {
            Column(Modifier.matchParentSize()
            ) {
                Spacer(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .shadow(elevation = 4.dp, clip = false)
                        .background(appColors.headerBackground)
                )
                Spacer(Modifier.height(24.dp))
            }
            Column { Row(Modifier.fillMaxWidth().padding(16.dp)
                ) {
                    HeroCoverImage(
                        uri = album.coverPath,
                        localAlbumPath = album.albumPath,
                        coverVersionKey = album.modifiedAt,
                        modifier = Modifier.size(width = 128.dp, height = 192.dp)
                    )
                    Column(Modifier.weight(1f).padding(start = 16.dp)
                    ) {
                        Text(
                            album.name, Modifier.fillMaxWidth().padding(end = 16.dp),
                            color = appColors.headerContent,
                            style = TextStyle(fontSize = 20.sp, lineHeight = 24.sp),
                            maxLines = 5, overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                sourceLabel,
                                color = appColors.headerContent,
                                style = TextStyle(fontSize = 16.sp, lineHeight = 22.sp)
                            )
                            if (album.isHidden) {
                                Icon(
                                    imageVector = Icons.Outlined.VisibilityOff,
                                    contentDescription = stringResource(R.string.album_hidden_badge),
                                    tint = appColors.headerContent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(2.dp),
                    colors = CardDefaults.cardColors(containerColor = appColors.cardBackground),
                    elevation = CardDefaults.cardElevation(2.dp)
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onPrimaryAction ?: onToggleFavorite,
                            enabled = primaryActionEnabled,
                            shape = RoundedCornerShape(0.dp),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        ) {
                            Text(
                                primaryActionLabel ?: stringResource(
                                    if (album.isFavorite) R.string.album_favorite_remove
                                    else R.string.album_favorite_add
                                ),
                                color = appColors.actionText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(Modifier.width(1.dp).height(32.dp).background(MaterialTheme.colorScheme.outlineVariant))
                        TextButton(
                            onClick = { onOpenViewer(lastViewedIndex) },
                            shape = RoundedCornerShape(0.dp),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        ) {
                            Text(stringResource(R.string.album_detail_read),
                                color = appColors.accentActionText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }


            if (actionsEnabled) {
                DropdownMenuButton(
                    modifier = Modifier.align(Alignment.TopEnd), tint = appColors.headerContent
                ) { dismiss ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.album_detail_refresh)) },
                        onClick = { dismiss()
                            onRefreshDirectory { isAlbumAvailable ->
                                if (!isAlbumAvailable) navigator.pop()
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (album.isHidden) R.string.album_action_unhide
                                    else R.string.album_action_hide
                                )
                            )
                        },
                        onClick = {
                            dismiss()
                            onToggleHidden()
                        }
                    )
                    if (onSplitCollections != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.album_detail_split_collections)) },
                            onClick = {
                                dismiss()
                                onSplitCollections()
                            }
                        )
                    }
                }
            }

        }
        DetailDivider()
    }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val pathCopiedText = stringResource(R.string.album_detail_path_copied)
    Column(
        Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stringResource(
                R.string.album_detail_progress,
                lastViewedIndex + 1,
                album.photoCount
                )
            )
            Text(Formatter.formatFileSize(context, album.totalSizeBytes))
        }
        Text(stringResource(
                R.string.album_detail_modified,
                rememberAlbumModifiedTimeText(album.modifiedAt)
            ),
            style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
        )
        if (album.albumPath.isNotEmpty()) {
            Text(
                text = stringResource(R.string.album_detail_path, album.albumPath),
                style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        clipboard.setText(AnnotatedString(album.albumPath))
                        Toast.makeText(context, pathCopiedText, Toast.LENGTH_SHORT).show()
                    }
            )
        }
    }

    Column {
        DetailDivider()
        if (tags.isEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.album_detail_no_tags),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    color = appColors.accentActionText,
                    style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
                )
            }
        } else {
            AlbumDetailTagSection(tags = tags, onTagClick = onTagClick)
        }
        DetailDivider()
    }
    Spacer(Modifier.height(16.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlbumDetailTagSection(
    tags: List<AlbumTagEntity>,
    onTagClick: ((namespace: String, value: String) -> Unit)?
) {
    // 固定命名空间展示顺序（对标 EhViewer：作者 → 活动 → 其他）
    val order = listOf(
        AlbumNameParser.NS_AUTHOR,
        AlbumNameParser.NS_EVENT,
        AlbumNameParser.NS_OTHER
    )
    val grouped = remember(tags) {
        tags.groupBy { it.namespace }
            .entries
            .sortedBy { entry ->
                val idx = order.indexOf(entry.key)
                if (idx >= 0) idx else order.size
            }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        val groupBg = appColors.tagGroupBackground
        val tagBg = appColors.tagBackground
        for ((namespace, items) in grouped) {
            // 严格对齐 EhViewer gallery_tag_group + item_gallery_tag：
            // 左侧半圆胶囊分类底色（浅色紫/暗色灰），右侧流式半圆胶囊标签底色（浅色青/暗色灰），
            // 统一 4dp 外边距、12dp×4dp 内边距、14sp 白色文字。
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                val label = when (namespace) {
                    AlbumNameParser.NS_AUTHOR -> stringResource(R.string.tag_namespace_author)
                    AlbumNameParser.NS_EVENT -> stringResource(R.string.tag_namespace_event)
                    AlbumNameParser.NS_OTHER -> stringResource(R.string.tag_namespace_other)
                    else -> namespace
                }
                EhTagPill(text = label, backgroundColor = groupBg, onClick = null)
                FlowRow(modifier = Modifier.weight(1f)) {
                    for (tag in items) {
                        EhTagPill(
                            text = tag.value,
                            backgroundColor = tagBg,
                            onClick = if (onTagClick != null) {
                                { onTagClick(tag.namespace, tag.value) }
                            } else {
                                null
                            }
                        )
                    }
                }
            }
        }
    }
}

/** 严格复刻 EhViewer RoundSideRectDrawable + item_gallery_tag 的半圆胶囊标签。 */
@Composable
private fun EhTagPill(
    text: String,
    backgroundColor: androidx.compose.ui.graphics.Color,
    onClick: (() -> Unit)?
) {
    Box(
        modifier = Modifier
            .padding(4.dp)
            .clip(RoundedCornerShape(50))
            .background(backgroundColor)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
            color = androidx.compose.ui.graphics.Color.White
        )
    }
}
