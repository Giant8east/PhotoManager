/** 相册库主页内容：右侧分组抽屉、顶部搜索、相册列表和批量操作 FAB。 */
package com.giant8east.photomanager.pages.album

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement.Absolute.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.giant8east.photomanager.R
import com.giant8east.photomanager.data.database.AlbumEntity
import com.giant8east.photomanager.data.database.TagSuggestionItem
import com.giant8east.photomanager.data.search.SearchQueryParser
import com.giant8east.photomanager.navigation.AppNavigator
import com.giant8east.photomanager.pages.common.AppLazyColumnScrollbar
import com.giant8east.photomanager.pages.common.DrawerHost
import com.giant8east.photomanager.pages.common.SheetHost
import com.giant8east.photomanager.pages.common.TopBarShadow
import com.giant8east.photomanager.pages.common.rememberSheetStack
import com.giant8east.photomanager.pages.common.rememberStableReorderableLazyListState
import com.giant8east.photomanager.pages.groupmanager.GroupManagePage
import com.giant8east.photomanager.pages.setting.SettingPage
import com.giant8east.photomanager.ui.state.PageContent
import com.giant8east.photomanager.ui.state.PageState
import com.giant8east.photomanager.ui.theme.appColors
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
internal fun AlbumPage(
    navigator: AppNavigator,
    viewModel: AlbumViewModel = hiltViewModel()
) {
    val selection = remember { AlbumSelectionState() }
    // 提升到 DrawerHost 外层，确保 LazyListState 处于页面级 SaveableStateProvider 作用域内。
    val albumListState = rememberLazyListState()
    // 拖拽顺序由页面持有：列表、FAB 的保存按钮、退出多选的确认弹窗共用同一份快照。
    val dragState = remember { AlbumDragState() }

    // 排序/分组/收藏/搜索条件变化时丢弃未保存的拖拽快照，并在排序变化时回到顶部。
    // 初始值取当前条件，首次组合与返回页面时不误清快照、不破坏滚动位置恢复。
    val queryKey = listOf(
        viewModel.sortField,
        viewModel.isDescending,
        viewModel.selectedGroupId,
        viewModel.favoritesOnly,
        viewModel.searchInput
    )
    val previousQueryKey = remember { mutableStateOf(queryKey) }
    LaunchedEffect(queryKey) {
        if (previousQueryKey.value != queryKey) {
            val sortChanged = previousQueryKey.value[0] != queryKey[0] ||
                previousQueryKey.value[1] != queryKey[1]
            previousQueryKey.value = queryKey
            dragState.discard()
            if (sortChanged) albumListState.requestScrollToItem(0)
        }
    }

    LaunchedEffect(viewModel.state) {
        when (val state = viewModel.state) {
            is PageState.Content -> selection.retain(
                state.value.albums.map { it.id }.toSet()
            )
            is PageState.Loading -> Unit
            is PageState.Message -> Unit
        }
    }

    val sheets = rememberSheetStack()
    val focusManager = LocalFocusManager.current
    var isSearchFocused by remember { mutableStateOf(false) }

    DrawerHost(
        gesturesEnabled = !selection.isSelectionMode,
        drawerContent = { closeDrawer ->
            AlbumGroupDrawer(
                groupsWithCounts = viewModel.groupsWithCounts,
                ungroupedAlbumCount = viewModel.ungroupedAlbumCount,
                favoriteCount = viewModel.favoriteCount,
                selectedGroupId = viewModel.selectedGroupId,
                favoritesSelected = viewModel.favoritesOnly,
                onGroupSelected = viewModel::selectGroup,
                onFavoritesSelected = viewModel::selectFavorites,
                onCloseDrawer = closeDrawer,
                headerActions = {
                    IconButton(
                        onClick = {
                            navigator.pushTo { GroupManagePage(navigator) }
                            closeDrawer()
                        }
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = stringResource(R.string.album_group_manage),
                            tint = appColors.toolbarContent
                        )
                    }
                }
            )
        }
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                AlbumTopBar(
                    searchInput = viewModel.searchInput,
                    onSearchInputChange = viewModel::onSearchInputChange,
                    actionsEnabled = !selection.isSelectionMode,
                    onSortClick = {
                        sheets.show {
                            AlbumSortSheet(
                                currentField = viewModel.sortField,
                                isDescending = viewModel.isDescending,
                                onFieldSelected = viewModel::selectSortField,
                                onDirectionChanged = viewModel::setSortDescending
                            )
                        }
                    },
                    onOpenSettings = { navigator.pushTo { SettingPage(navigator) } },
                    onFocusChanged = { isSearchFocused = it }
                )
                Box(Modifier.weight(1f)) {
                    PageContent(
                        state = viewModel.state,
                        onRetry = viewModel::retry,
                        modifier = Modifier.fillMaxSize()
                    ) { content ->
                        Box(Modifier.fillMaxSize()) {
                            // 排序条件变化时整棵列表重建，等价于 EhViewer 换适配器：
                            // 一次性换成新顺序，不做逐项差分与逐项位移动画。
                            key(viewModel.sortField, viewModel.isDescending) {
                                AlbumList(
                                    albums = content.albums,
                                    selection = selection,
                                    navigator = navigator,
                                    listState = albumListState,
                                    // 搜索结果是子集，重排会打散无关相册，因此只允许在无关键词时拖拽。
                                    reorderEnabled = viewModel.searchInput.isBlank(),
                                    dragState = dragState,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onReorderBlocked = viewModel::notifyReorderBlocked,
                                    onTagClick = { namespace, value ->
                                        viewModel.onSearchInputChange(
                                            com.giant8east.photomanager.data.search.SearchQueryParser
                                                .formatTagToken(namespace, value)
                                        )
                                        navigator.pop()
                                    }
                                )
                            }
                            if (content.albums.isEmpty()) {
                                Text(
                                    text = stringResource(
                                        when {
                                            viewModel.searchInput.isNotBlank() ->
                                                R.string.page_no_matching_albums
                                            viewModel.favoritesOnly -> R.string.album_favorite_empty
                                            viewModel.selectedGroupId != null ->
                                                R.string.page_no_matching_albums
                                            else -> R.string.page_no_albums
                                        }
                                    ),
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(24.dp),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                    TopBarShadow(Modifier.align(Alignment.TopCenter))
                }
            }

            if (isSearchFocused && !selection.isSelectionMode && viewModel.authorSuggestions.isNotEmpty()) {
                // 点击下拉框外部区域收起键盘与作者建议列表
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(top = 64.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { focusManager.clearFocus() }
                        )
                )
                AuthorSuggestionsDropdown(
                    suggestions = viewModel.authorSuggestions,
                    onSelect = { suggestion ->
                        viewModel.selectAuthorSuggestion(suggestion)
                        focusManager.clearFocus()
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(top = 56.dp, start = 18.dp, end = 18.dp)
                )
            }

            AlbumActionFab(selection = selection, dragState = dragState)
        }

        SheetHost(sheets)
    }
}

/**
 * 复刻 EhViewer `widget_search_bar.xml` + `search_suggestion_item.xml` 的下拉候选列表：
 * 与上方搜索卡片无缝拼接（2dp 圆角、2dp 阴影、1dp 顶部分隔线与项间分隔线），每项两行展示标签语法与作者说明。
 */
@Composable
private fun AuthorSuggestionsDropdown(
    suggestions: List<TagSuggestionItem>,
    onSelect: (TagSuggestionItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val authorLabel = stringResource(R.string.tag_namespace_author)
    val dividerColor = MaterialTheme.colorScheme.outlineVariant
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp),
        color = appColors.cardBackground,
        tonalElevation = 0.dp,
        shadowElevation = 2.dp
    ) {
        Column(Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = dividerColor)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
            ) {
                itemsIndexed(
                    items = suggestions,
                    key = { _, item -> "${item.namespace}:${item.value}" }
                ) { index, item ->
                    if (index > 0) {
                        HorizontalDivider(thickness = 1.dp, color = dividerColor)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(item) }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = SearchQueryParser.formatTagToken(item.namespace, item.value),
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                        Text(
                            text = "$authorLabel: ${item.value} (${item.albumCount})",
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumList(
    albums: List<AlbumEntity>,
    selection: AlbumSelectionState,
    navigator: AppNavigator,
    listState: LazyListState,
    reorderEnabled: Boolean,
    dragState: AlbumDragState,
    onToggleFavorite: (AlbumEntity) -> Unit,
    onReorderBlocked: () -> Unit,
    onTagClick: (namespace: String, value: String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(albums) { dragState.onAlbumsChanged(albums) }
    val displayedAlbums = dragState.displayed(albums)
    val reorderableState = rememberStableReorderableLazyListState(listState) { from, to ->
        // 列表第 0 项是固定 key 的不可拖拽锚点，真实相册下标各减 1
        dragState.move(from - 1, to - 1)
    }
    AppLazyColumnScrollbar(state = listState) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 6.dp),
            verticalArrangement = spacedBy(8.dp),
            state = listState,
            modifier = Modifier.fillMaxSize()
        ) {
            // 固定 key 的锚点：LazyList 按"第一个可见项的 key"保持视口，
            // 有了这一项，交换前两个相册时锚点不会移动，视口就不会整体剧烈抖动。
            item(key = "reorder-anchor") {
                Spacer(Modifier.height(1.dp))
            }
            items(displayedAlbums, key = { it.id }) { album ->
                ReorderableItem(
                    state = reorderableState,
                    key = album.id,
                    // 位移/淡入淡出统一由这里控制，卡片上不再叠加第二层 animateItem。
                    animateItemModifier = Modifier.animateItem()
                ) { _ ->
                    // 非多选态直接传稳定 Modifier，避免普通浏览滚动时每次新建 draggableHandle 破坏跳过重组
                    val dragHandleModifier = if (selection.isSelectionMode && reorderEnabled) {
                        Modifier.draggableHandle(
                            // 从上一次拖拽的结果开始，而不是数据库里可能还没回流的旧顺序。
                            onDragStarted = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                dragState.startDrag()
                            },
                            // 松手只留下待保存快照，写入数据库由 FAB 或退出多选时的弹窗触发。
                            onDragStopped = { dragState.stopDrag() }
                        )
                    } else {
                        Modifier
                    }
                    LocalAlbumCard(
                        album = album,
                        selection = selection,
                        navigator = navigator,
                        onToggleFavorite = onToggleFavorite,
                        dragHandleModifier = dragHandleModifier,
                        reorderEnabled = reorderEnabled,
                        onReorderBlocked = onReorderBlocked,
                        onTagClick = onTagClick
                    )
                }
            }
        }
    }
}
