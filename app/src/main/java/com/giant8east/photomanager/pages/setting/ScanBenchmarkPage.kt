/** 从本地导入的单个根目录进入，集中对比各档并发耗时。 */
package com.giant8east.photomanager.pages.setting

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.giant8east.photomanager.R
import com.giant8east.photomanager.data.scan.BenchmarkMode
import com.giant8east.photomanager.data.scan.BenchmarkResult
import com.giant8east.photomanager.data.scan.ScanRoot
import com.giant8east.photomanager.navigation.AppNavigator
import com.giant8east.photomanager.pages.common.AppPageScaffold
import com.giant8east.photomanager.ui.state.resolve
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanBenchmarkPage(
    navigator: AppNavigator,
    root: ScanRoot,
    viewModel: ScanBenchmarkViewModel = hiltViewModel()
) {
    var mode by remember { mutableStateOf(BenchmarkMode.ALBUMS) }
    var workers by remember { mutableIntStateOf(4) }
    val progress = viewModel.progress
    val isIdle = progress == null
    val counts = viewModel.workerCounts
    val selectedWorkers = if (progress == null) workers else progress.parallelism
    val onBack = {
        viewModel.stop()
        navigator.pop()
    }
    BackHandler(onBack = onBack)
    AppPageScaffold(title = stringResource(R.string.benchmark_title), onBack = onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(root.path, style = MaterialTheme.typography.titleSmall)
                }
                Hint(stringResource(R.string.benchmark_note))
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.benchmark_mode), style = MaterialTheme.typography.titleMedium)
                        Column(Modifier.selectableGroup()) {
                            for (choice in BenchmarkMode.entries) {
                                val enabled = isIdle && (choice != BenchmarkMode.SNAPSHOT || viewModel.snapshotSize > 0)
                                Row(
                                    Modifier.fillMaxWidth().selectable(
                                        selected = mode == choice,
                                        enabled = enabled,
                                        role = Role.RadioButton,
                                        onClick = { mode = choice }
                                    ).padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    RadioButton(selected = mode == choice, onClick = null, enabled = enabled)
                                    Column {
                                        Text(stringResource(modeTitle(choice)))
                                        Hint(modeHint(choice, viewModel.snapshotSize))
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                        Text(
                            stringResource(R.string.benchmark_workers),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            counts.forEachIndexed { index, count ->
                                SegmentedButton(
                                    selected = selectedWorkers == count,
                                    onClick = { workers = count },
                                    enabled = isIdle,
                                    shape = SegmentedButtonDefaults.itemShape(index, counts.size),
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = MaterialTheme.colorScheme.primary,
                                        activeContentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    icon = {}
                                ) { Text(count.toString()) }
                            }
                        }
                    }
                }
            }
            item {
                if (progress == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { viewModel.start(root, mode, listOf(workers)) },
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.benchmark_run)) }
                        OutlinedButton(
                            onClick = { viewModel.start(root, mode, counts) },
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.benchmark_compare)) }
                    }
                } else {
                    RunProgress(progress, onStop = { viewModel.stop() })
                }
                val message = viewModel.message
                if (message != null) Text(message.resolve(), color = MaterialTheme.colorScheme.error)
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.benchmark_results),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        enabled = isIdle && viewModel.results.isNotEmpty(),
                        onClick = { viewModel.clearResults() }
                    ) { Text(stringResource(R.string.benchmark_clear)) }
                }
                if (isIdle && viewModel.results.isEmpty()) Hint(stringResource(R.string.benchmark_empty))
            }
            items(viewModel.results) { result -> ResultRow(result) }
        }
    }
}

@Composable
private fun RunProgress(progress: BenchmarkProgress, onStop: () -> Unit) {
    var seconds by remember(progress.startedMs) {
        mutableLongStateOf((SystemClock.elapsedRealtime() - progress.startedMs) / 1000)
    }
    LaunchedEffect(progress.startedMs) {
        while (true) {
            delay(1000)
            seconds = (SystemClock.elapsedRealtime() - progress.startedMs) / 1000
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.benchmark_round, progress.round, progress.rounds))
            if (progress.isBuildingSnapshot) Hint(stringResource(R.string.benchmark_saving))
            Hint(stringResource(R.string.benchmark_progress, progress.parallelism, progress.completed, seconds))
        }
        TextButton(onClick = onStop) { Text(stringResource(R.string.benchmark_stop)) }
    }
    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
}

@Composable
private fun ResultRow(result: BenchmarkResult) {
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider()
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.benchmark_row, stringResource(modeTitle(result.mode)), result.parallelism),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                stringResource(R.string.benchmark_duration, result.elapsedNs / 1e6),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        val changes = result.changes
        if (changes == null) {
            Hint(stringResource(R.string.benchmark_walk_result, result.directoryCount, result.entryCount))
            Hint(stringResource(R.string.benchmark_snapshot_time, result.setupNs / 1e6))
        } else if (result.directoryCount == 0) {
            Hint(stringResource(R.string.benchmark_no_albums))
        } else {
            Hint(stringResource(R.string.benchmark_time_result, result.directoryCount, changes.unchanged,
                changes.changed, changes.unavailable))
            if (result.mode == BenchmarkMode.ALBUMS) {
                Hint(stringResource(R.string.benchmark_query_time, result.setupNs / 1e6))
            }
        }
        if (result.mode != BenchmarkMode.SNAPSHOT) {
            Hint(stringResource(R.string.benchmark_total, (result.setupNs + result.elapsedNs) / 1e6))
        }
    }
}

private fun modeTitle(mode: BenchmarkMode): Int = when (mode) {
    BenchmarkMode.WALK -> R.string.benchmark_walk
    BenchmarkMode.ALBUMS -> R.string.benchmark_albums
    BenchmarkMode.SNAPSHOT -> R.string.benchmark_snapshot
}

@Composable
private fun modeHint(mode: BenchmarkMode, snapshotSize: Int): String = when (mode) {
    BenchmarkMode.WALK -> stringResource(R.string.benchmark_walk_hint)
    BenchmarkMode.ALBUMS -> stringResource(R.string.benchmark_albums_hint)
    BenchmarkMode.SNAPSHOT -> if (snapshotSize == 0) stringResource(R.string.benchmark_snapshot_required)
        else stringResource(R.string.benchmark_snapshot_hint, snapshotSize)
}

@Composable
private fun Hint(text: String) {
    Text(
        text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp)
    )
}
