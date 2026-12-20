/** 实验跟随页面的 ViewModel 生命周期，按顺序运行各档并发测试，保留已经完成的结果。 */
package com.giant8east.photomanager.pages.setting

import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.giant8east.photomanager.R
import com.giant8east.photomanager.data.scan.BenchmarkMode
import com.giant8east.photomanager.data.scan.BenchmarkResult
import com.giant8east.photomanager.data.scan.DirectoryBenchmark
import com.giant8east.photomanager.data.scan.ScanRoot
import com.giant8east.photomanager.ui.state.UiText
import com.giant8east.photomanager.ui.state.toUiText
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// data class 自动生成 copy，更新进度时只需传入变化的字段。
data class BenchmarkProgress(
    val parallelism: Int,
    val round: Int,
    val rounds: Int,
    val startedMs: Long = SystemClock.elapsedRealtime(),
    val completed: Int = 0,
    val isBuildingSnapshot: Boolean = false
)

@HiltViewModel
class ScanBenchmarkViewModel @Inject constructor(
    private val benchmark: DirectoryBenchmark
) : ViewModel() {
    val workerCounts = listOf(1, 2, 4, 8, 16)

    // private set 相当于只有本类能调用各属性的 setter，页面只能读取。
    var results by mutableStateOf<List<BenchmarkResult>>(emptyList())
        private set
    var snapshotSize by mutableIntStateOf(0)
        private set
    var progress by mutableStateOf<BenchmarkProgress?>(null)
        private set
    var message by mutableStateOf<UiText?>(null)
        private set

    private var testJob: Job? = null

    fun start(root: ScanRoot, mode: BenchmarkMode, counts: List<Int>) {
        message = null
        testJob = viewModelScope.launch {
            try {
                for ((index, workers) in counts.withIndex()) {
                    val round = BenchmarkProgress(workers, index + 1, counts.size)
                    progress = round
                    val label = "[BENCH] mode=$mode workers=$workers round=${round.round}/${round.rounds}"
                    Log.e("ScanBenchmark", "$label start")
                    val result = benchmark.measure(
                        root, mode, workers,
                        onProgress = { count ->
                            if (count % 100 == 0) progress = round.copy(completed = count)
                            if (count % 500 == 0) Log.e("ScanBenchmark", "$label dirs=$count")
                        },
                        onBuildingSnapshot = { count ->
                            progress = round.copy(completed = count, isBuildingSnapshot = true)
                        }
                    )
                    if (mode == BenchmarkMode.WALK) snapshotSize = result.directoryCount
                    results = listOf(result) + results
                    logResult(label, result)
                }
            } catch (cancelled: CancellationException) {
                Log.e("ScanBenchmark", "[BENCH] mode=$mode cancelled")
                message = UiText.Resource(R.string.benchmark_stopped)
                throw cancelled
            } catch (error: Exception) {
                Log.e("ScanBenchmark", "[BENCH] mode=$mode failed", error)
                message = error.toUiText(R.string.benchmark_error)
            } finally {
                progress = null
            }
        }
    }

    fun stop() {
        // 等价于 if (testJob != null) testJob.cancel()
        testJob?.cancel()
    }

    fun clearResults() {
        results = emptyList()
        message = null
    }

    private fun logResult(label: String, result: BenchmarkResult) {
        val changes = result.changes
        val details = if (changes == null) {
            // 多路 listFiles 会同时运行，累计调用时间可能大于本轮实际耗时。
            "entries=${result.entryCount} listSumMs=${result.listSumNs / 1e6} buildMs=${result.setupNs / 1e6}"
        } else {
            "unchanged=${changes.unchanged} changed=${changes.changed} unavailable=${changes.unavailable}" +
                " prepareMs=${result.setupNs / 1e6}"
        }
        Log.e("ScanBenchmark", "$label finished dirs=${result.directoryCount} " +
            "elapsedMs=${result.elapsedNs / 1e6} totalMs=${(result.elapsedNs + result.setupNs) / 1e6} $details")
    }
}
