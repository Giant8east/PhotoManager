/** 相册多选的批量删除（含删除进度与结果）、移动分组与保存排序弹窗。 */
package com.giant8east.photomanager.pages.album

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.giant8east.photomanager.R
import com.giant8east.photomanager.data.delete.DeleteResult
import com.giant8east.photomanager.data.split.CollectionAggregator
import com.giant8east.photomanager.pages.common.AppDialog
import com.giant8east.photomanager.pages.common.AppLazyColumnScrollbar
import com.giant8east.photomanager.pages.common.LocalDialogStack
import com.giant8east.photomanager.ui.theme.appColors

@Composable
internal fun AlbumDeleteDialog(
    selection: AlbumSelectionState,
    viewModel: AlbumViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val dialogs = LocalDialogStack.current
    val deleteState by viewModel.deleteState.collectAsState()
    var started by remember { mutableStateOf(false) }

    if (!started) {
        AppDialog(
            title = stringResource(R.string.album_delete_title),
            buttons = { close ->
                TextButton(
                    onClick = close,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text(stringResource(R.string.album_cancel))
                }
                TextButton(
                    onClick = {
                        started = true
                        viewModel.delete(selection.selectedIds)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = appColors.actionText
                    )
                ) { Text(stringResource(R.string.album_action_delete)) }
            }
        ) {
            Text(
                stringResource(
                    R.string.album_delete_selected_message,
                    selection.selectedIds.size
                ),
                style = MaterialTheme.typography.bodyLarge.copy(
                    letterSpacing = 0.sp
                )
            )
        }
    } else {
        // 删除进行中与结果都在这里收口：运行中只显示进度，结束后才给重试与关闭按钮
        AppDialog(
            title = stringResource(R.string.album_delete_title),
            // 删除进行中点空白/返回都不能关闭：用户看不到进度也取消不了任务，只能等它跑完
            dismissible = !deleteState.isRunning,
            buttons = if (!deleteState.isRunning && deleteState.result != null) {
                { _ ->
                    TextButton(
                        onClick = {
                            selection.clear()
                            dialogs.pop()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) { Text(stringResource(R.string.album_cancel)) }
                    if (deleteState.result is DeleteResult.Partial ||
                        deleteState.result is DeleteResult.Failure
                    ) {
                        TextButton(
                            onClick = { viewModel.delete(selection.selectedIds) },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = appColors.actionText
                            )
                        ) {
                            Text(stringResource(R.string.page_retry))
                        }
                    }
                }
            } else {
                null
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                deleteState.currentAlbumName?.let { name ->
                    Text(
                        stringResource(R.string.delete_progress_current, name),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (deleteState.isRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    }
                    Text(
                        stringResource(
                            R.string.delete_progress_albums,
                            deleteState.completedAlbums,
                            deleteState.totalAlbums
                        )
                    )
                }
                Text(
                    stringResource(R.string.delete_progress_files, deleteState.deletedFiles),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (deleteState.failedFiles > 0) {
                    Text(
                        stringResource(R.string.delete_progress_failed, deleteState.failedFiles),
                        color = MaterialTheme.colorScheme.error
                    )
                }
                deleteState.failureMessage?.takeIf { it.isNotBlank() }?.let { message ->
                    Text(message, color = MaterialTheme.colorScheme.error)
                }
                if (!deleteState.isRunning && deleteState.result is DeleteResult.Partial) {
                    Text(stringResource(R.string.delete_partial_message))
                }
            }
        }
    }

    LaunchedEffect(started, deleteState.result) {
        if (!started) return@LaunchedEffect
        if (deleteState.result is DeleteResult.Success) {
            selection.clear()
            Toast.makeText(context, R.string.album_delete_success, Toast.LENGTH_SHORT).show()
            dialogs.pop()
        }
    }
}

@Composable
internal fun AlbumMoveDialog(
    selection: AlbumSelectionState,
    viewModel: AlbumViewModel = hiltViewModel()
) {
    AppDialog(
        title = stringResource(R.string.album_action_move),
        contentPadding = PaddingValues(0.dp),
        contentMaxHeight = Dp.Unspecified
    ) { close ->
        val listState = rememberLazyListState()
        Column(Modifier.fillMaxWidth()) {
            if (listState.canScrollBackward) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            AppLazyColumnScrollbar(state = listState) {
                LazyColumn(Modifier.fillMaxWidth(), state = listState) {
                    item {
                        MoveRow(
                            label = stringResource(R.string.album_group_default_short),
                            onClick = {
                                viewModel.move(selection.selectedIds, null)
                                selection.clear()
                                close()
                            }
                        )
                    }
                    items(viewModel.groupsWithCounts, key = { it.group.id }) { groupWithCount ->
                        MoveRow(
                            label = groupWithCount.group.name,
                            onClick = {
                                viewModel.move(selection.selectedIds, groupWithCount.group.id)
                                selection.clear()
                                close()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveRow(
    label: String,
    onClick: () -> Unit
) {
    Text(
        label,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.sp
        )
    )
}

/** 退出多选时确认是否把拖拽结果保存为默认排序。 */
@Composable
internal fun AlbumSaveOrderDialog(
    dragState: AlbumDragState,
    selection: AlbumSelectionState,
    viewModel: AlbumViewModel = hiltViewModel()
) {
    AppDialog(
        title = stringResource(R.string.album_save_order_title),
        buttons = { close ->
            TextButton(
                onClick = {
                    dragState.discard()
                    selection.clear()
                    close()
                },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) { Text(stringResource(R.string.album_save_order_discard)) }
            TextButton(
                onClick = {
                    // 只提交顺序，不在这里丢弃快照：数据库回流且顺序一致后会自动清空。
                    dragState.pendingOrder()?.let(viewModel::reorderAlbums)
                    selection.clear()
                    close()
                },
                colors = ButtonDefaults.textButtonColors(contentColor = appColors.actionText)
            ) { Text(stringResource(R.string.album_save_order_confirm)) }
        }
    ) {
        Text(
            stringResource(R.string.album_save_order_message),
            style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp)
        )
    }
}

/** 多选相册的批量拆分弹窗：只读预览 → 进度执行 → 结果提示。 */
@Composable
internal fun AlbumSplitDialog(
    selection: AlbumSelectionState,
    viewModel: AlbumViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val dialogs = LocalDialogStack.current
    val splitState = viewModel.batchSplitState
    var includeSinglePage by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        viewModel.analyzeBatchSplit(selection.selectedIds)
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.resetBatchSplit() }
    }

    LaunchedEffect(splitState) {
        when (splitState) {
            is BatchSplitState.Empty -> {
                Toast.makeText(context, R.string.album_split_none_detected, Toast.LENGTH_SHORT).show()
                dialogs.pop()
            }
            is BatchSplitState.Done -> {
                if (splitState.failedFiles == 0) {
                    selection.clear()
                    val msg = context.getString(
                        R.string.album_batch_split_success,
                        splitState.splitAlbums,
                        splitState.splitCollections,
                        splitState.movedFiles
                    )
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    dialogs.pop()
                }
            }
            else -> Unit
        }
    }

    when (splitState) {
        is BatchSplitState.Idle,
        is BatchSplitState.Empty -> Unit
        is BatchSplitState.Analyzing -> {
            AppDialog(
                title = stringResource(R.string.album_split_dialog_title),
                dismissible = false
            ) {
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
                            R.string.album_batch_split_analyzing,
                            splitState.analyzedAlbums,
                            splitState.totalSelected
                        ),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
        is BatchSplitState.Preview -> {
            var checkedIds by remember(splitState.items) {
                mutableStateOf(splitState.items.map { it.album.id }.toSet())
            }
            val checkedItems = splitState.items.filter { it.album.id in checkedIds }
            val targetAlbums = checkedItems.count { it.plan.selectedGroups(includeSinglePage).isNotEmpty() }
            val totalCollections = checkedItems.sumOf { it.plan.selectedGroups(includeSinglePage).size }
            val totalFiles = checkedItems.sumOf { item ->
                item.plan.selectedGroups(includeSinglePage).sumOf { it.files.size }
            }
            val unmatchedCount = checkedItems.sumOf { it.plan.unmatchedCount }
            val singlePageCount = checkedItems.sumOf { it.plan.singlePageGroupCount }
            val listState = rememberLazyListState()
            AppDialog(
                title = stringResource(R.string.album_split_dialog_title),
                buttons = { close ->
                    TextButton(
                        onClick = close,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text(stringResource(R.string.album_cancel))
                    }
                    TextButton(
                        onClick = { viewModel.confirmBatchSplit(checkedIds, includeSinglePage) },
                        enabled = totalCollections > 0,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = appColors.actionText
                        )
                    ) {
                        Text(stringResource(R.string.album_split_confirm))
                    }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(
                            R.string.album_batch_split_summary,
                            targetAlbums,
                            totalCollections,
                            totalFiles,
                            unmatchedCount
                        ),
                        style = MaterialTheme.typography.bodyMedium.copy(letterSpacing = 0.sp)
                    )
                    // 列出所有将被拆分的相册，支持一眼识别并取消误选目录（如人工整理目录）
                    AppLazyColumnScrollbar(state = listState) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                        ) {
                            items(splitState.items, key = { it.album.id }) { item ->
                                val isChecked = item.album.id in checkedIds
                                val groups = item.plan.selectedGroups(includeSinglePage)
                                val fileCount = groups.sumOf { it.files.size }
                                val label = item.album.displayTitle.ifBlank { item.album.name }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            checkedIds = if (isChecked) checkedIds - item.album.id else checkedIds + item.album.id
                                        }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            checkedIds = if (checked) checkedIds + item.album.id else checkedIds - item.album.id
                                        }
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.album_batch_split_item_summary,
                                            label,
                                            groups.size,
                                            fileCount
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    if (splitState.skippedAlbums > 0) {
                        Text(
                            stringResource(R.string.album_batch_split_skipped, splitState.skippedAlbums),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (singlePageCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { includeSinglePage = !includeSinglePage },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Checkbox(
                                checked = includeSinglePage,
                                onCheckedChange = { includeSinglePage = it }
                            )
                            Text(
                                stringResource(
                                    R.string.album_split_include_single,
                                    singlePageCount
                                ),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
        is BatchSplitState.Running -> {
            AppDialog(
                title = stringResource(R.string.album_split_dialog_title),
                dismissible = false
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(
                            R.string.album_batch_split_progress_current,
                            splitState.currentAlbumName
                        ),
                        style = MaterialTheme.typography.bodyLarge
                    )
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
                                R.string.album_batch_split_progress_albums,
                                splitState.completedAlbums,
                                splitState.totalAlbums
                            )
                        )
                    }
                    Text(
                        stringResource(
                            R.string.album_split_progress_files,
                            splitState.splitCollections,
                            splitState.movedFiles
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (splitState.failedFiles > 0) {
                        Text(
                            stringResource(R.string.album_split_progress_failed, splitState.failedFiles),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
        is BatchSplitState.Done -> {
            // 仅在有部分文件移动失败时停留弹窗展示汇总；全部成功已在 LaunchedEffect 中自动关闭
            if (splitState.failedFiles > 0) {
                AppDialog(
                    title = stringResource(R.string.album_split_dialog_title),
                    buttons = { _ ->
                        TextButton(
                            onClick = {
                                selection.clear()
                                dialogs.pop()
                            },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = appColors.actionText
                            )
                        ) {
                            Text(stringResource(R.string.album_confirm))
                        }
                    }
                ) {
                    Text(
                        stringResource(
                            R.string.album_batch_split_partial,
                            splitState.splitCollections,
                            splitState.movedFiles,
                            splitState.failedFiles
                        ),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

/** 多选相册的极简聚合弹窗：预填共同父目录 → 原子移动（不覆盖同名）→ 清理空目录并重扫。 */
@Composable
internal fun AlbumAggregateDialog(
    selection: AlbumSelectionState,
    viewModel: AlbumViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val dialogs = LocalDialogStack.current
    val aggregateState = viewModel.batchAggregateState
    val selectedAlbums = remember(selection.selectedIds, viewModel.albums) {
        viewModel.albums.filter { it.id in selection.selectedIds }
    }
    val initialTarget = remember(selectedAlbums) {
        val paths = selectedAlbums.map { it.albumPath }
        CollectionAggregator.resolveCommonParent(paths) ?: paths.firstOrNull().orEmpty()
    }
    var targetPath by remember(initialTarget) { mutableStateOf(initialTarget) }

    DisposableEffect(Unit) {
        onDispose { viewModel.resetBatchAggregate() }
    }

    LaunchedEffect(aggregateState) {
        if (aggregateState is BatchAggregateState.Done &&
            aggregateState.failedFiles == 0 &&
            aggregateState.skippedExisting == 0
        ) {
            selection.clear()
            val msg = context.getString(
                R.string.album_aggregate_success,
                aggregateState.movedFiles,
                aggregateState.removedEmptyDirs
            )
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            dialogs.pop()
        }
    }

    when (aggregateState) {
        is BatchAggregateState.Idle -> {
            val totalPhotos = selectedAlbums.sumOf { it.photoCount }
            AppDialog(
                title = stringResource(R.string.album_aggregate_dialog_title),
                buttons = { close ->
                    TextButton(
                        onClick = close,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text(stringResource(R.string.album_cancel))
                    }
                    TextButton(
                        onClick = { viewModel.confirmBatchAggregate(selection.selectedIds, targetPath) },
                        enabled = targetPath.trim().startsWith("/"),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = appColors.actionText
                        )
                    ) {
                        Text(stringResource(R.string.album_aggregate_confirm))
                    }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(
                            R.string.album_aggregate_summary,
                            selectedAlbums.size,
                            totalPhotos
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = targetPath,
                        onValueChange = { targetPath = it },
                        label = { Text(stringResource(R.string.album_aggregate_target_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        is BatchAggregateState.Running -> {
            AppDialog(
                title = stringResource(R.string.album_aggregate_dialog_title),
                dismissible = false
            ) {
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
                                R.string.album_aggregate_progress_dirs,
                                aggregateState.completedDirs,
                                aggregateState.totalDirs
                            )
                        )
                    }
                    Text(
                        stringResource(
                            R.string.album_aggregate_progress_files,
                            aggregateState.movedFiles,
                            aggregateState.skippedExisting,
                            aggregateState.removedEmptyDirs
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        is BatchAggregateState.Done -> {
            if (aggregateState.failedFiles > 0 || aggregateState.skippedExisting > 0) {
                AppDialog(
                    title = stringResource(R.string.album_aggregate_dialog_title),
                    buttons = { _ ->
                        TextButton(
                            onClick = {
                                selection.clear()
                                dialogs.pop()
                            },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = appColors.actionText
                            )
                        ) {
                            Text(stringResource(R.string.album_confirm))
                        }
                    }
                ) {
                    Text(
                        stringResource(
                            R.string.album_aggregate_partial,
                            aggregateState.movedFiles,
                            aggregateState.skippedExisting,
                            aggregateState.failedFiles,
                            aggregateState.removedEmptyDirs
                        ),
                        color = if (aggregateState.failedFiles > 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}
