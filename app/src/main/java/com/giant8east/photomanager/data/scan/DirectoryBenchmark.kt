/** 目录扫描实验只读文件系统和相册索引。遍历、建快照、查库和时间比对分别计时。 */
package com.giant8east.photomanager.data.scan

import com.giant8east.photomanager.data.database.AlbumDao
import com.giant8east.photomanager.util.LocalPaths
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BenchmarkMode { WALK, ALBUMS, SNAPSHOT }

internal class DirectoryWalk(val paths: Set<String>, val entryCount: Long, val listSumNs: Long)

class DirectoryChanges(val unchanged: Int, val changed: Int, val unavailable: Int)

class BenchmarkResult(
    val mode: BenchmarkMode,
    val parallelism: Int,
    val directoryCount: Int,
    val elapsedNs: Long,
    val setupNs: Long,
    val entryCount: Long = 0,
    val listSumNs: Long = 0,
    val changes: DirectoryChanges? = null
)

/** 每个实验页单独注入，只保留该根目录最近一次完整遍历的时间快照。 */
class DirectoryBenchmark @Inject constructor(
    private val albumDao: AlbumDao,
    private val scanner: DirectoryScanner
) {
    private var snapshot = emptyMap<String, String?>()
    private val readModifiedAt: suspend (String) -> String? = { path ->
        scanner.readDirectoryModifiedAt(File(path))
    }

    suspend fun measure(
        root: ScanRoot,
        mode: BenchmarkMode,
        parallelism: Int,
        onProgress: (Int) -> Unit,
        onBuildingSnapshot: (Int) -> Unit
    ): BenchmarkResult {
        if (mode == BenchmarkMode.WALK) {
            val (result, times) = withContext(Dispatchers.IO) {
                val start = System.nanoTime()
                val walk = enumerateDirectories(root.path, parallelism, onProgress)
                val walkEnd = System.nanoTime()
                // 所有档位都在 IO 线程计时，遍历结束后再单独测量建立快照的开销。
                onBuildingSnapshot(walk.paths.size)
                val directoryTimes = readTimes(walk.paths, parallelism, readModifiedAt)
                val measurement = BenchmarkResult(
                    mode, parallelism, directoryTimes.size, walkEnd - start, System.nanoTime() - walkEnd,
                    entryCount = walk.entryCount, listSumNs = walk.listSumNs
                )
                measurement to directoryTimes
            }
            // 只有整轮成功并返回页面后才替换基准，取消或失败时保留上次快照。
            snapshot = times
            return result
        }
        return withContext(Dispatchers.IO) {
            val start = System.nanoTime()
            val (baseline, checkStart) = if (mode == BenchmarkMode.ALBUMS) {
                val albums = albumDao.queryAlbumDirectoryTimesUnderPath(root.path, LocalPaths.childPrefix(root.path))
                    .associate { it.albumPath to it.modifiedAt }
                albums to System.nanoTime()
            } else {
                snapshot to start
            }
            val changes = checkDirectoryTimes(baseline, parallelism, readModifiedAt, onProgress)
            BenchmarkResult(
                mode, parallelism, baseline.size, System.nanoTime() - checkStart, checkStart - start,
                changes = changes
            )
        }
    }
}

/** 与当前同步一样按实际类型找子目录。每个目录是一个独立任务，同一时刻最多有指定数量的任务读盘。 */
@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun enumerateDirectories(
    rootPath: String,
    parallelism: Int,
    onProgress: (Int) -> Unit = {}
): DirectoryWalk {
    val visited = ConcurrentHashMap.newKeySet<String>()
    val entries = AtomicLong()
    val listNs = AtomicLong()
    val completed = AtomicInteger()
    withContext(Dispatchers.IO.limitedParallelism(parallelism)) {
        fun schedule(directory: File) {
            launch {
                val path = LocalPaths.normalize(directory.path)
                if (visited.add(path)) {
                    val start = System.nanoTime()
                    // 触发：目录不存在或不可读时 listFiles 返回 null，不能记录成成功的空目录。
                    val children = directory.listFiles() ?: throw IOException("无法读取目录 $path")
                    listNs.addAndGet(System.nanoTime() - start)
                    entries.addAndGet(children.size.toLong())
                    for (child in children) {
                        ensureActive()
                        if (child.isDirectory) schedule(child)
                    }
                    onProgress(completed.incrementAndGet())
                }
            }
        }
        schedule(File(rootPath))
    }
    return DirectoryWalk(visited, entries.get(), listNs.get())
}

/** 固定数量的协程领取路径，即使属性读取切换调度器并挂起，也不会交出并发名额。 */
private suspend fun readTimes(
    paths: Collection<String>,
    parallelism: Int,
    readModifiedAt: suspend (String) -> String?,
    onProgress: (Int) -> Unit = {}
): Map<String, String?> {
    val directories = paths.toList()
    val times = arrayOfNulls<String>(directories.size)
    val next = AtomicInteger()
    val completed = AtomicInteger()
    withContext(Dispatchers.IO) {
        repeat(parallelism) {
            launch {
                var index = next.getAndIncrement()
                while (index < directories.size) {
                    ensureActive()
                    times[index] = readModifiedAt(directories[index])
                    onProgress(completed.incrementAndGet())
                    index = next.getAndIncrement()
                }
            }
        }
    }
    return directories.indices.associate { index -> directories[index] to times[index] }
}

internal suspend fun checkDirectoryTimes(
    snapshot: Map<String, String?>,
    parallelism: Int,
    readModifiedAt: suspend (String) -> String?,
    onProgress: (Int) -> Unit = {}
): DirectoryChanges {
    val current = readTimes(snapshot.keys, parallelism, readModifiedAt, onProgress)
    var unchanged = 0
    var changed = 0
    var unavailable = 0
    for ((path, before) in snapshot) {
        val after = current[path]
        when {
            before == null || after == null -> unavailable++
            before == after -> unchanged++
            else -> changed++
        }
    }
    return DirectoryChanges(unchanged, changed, unavailable)
}
