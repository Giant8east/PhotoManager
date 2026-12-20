/** 正式同步与扫描实验共用的目录遍历。完整读取整棵树后才交付路径集合。 */
package com.giant8east.photomanager.data.scan

import com.giant8east.photomanager.util.LocalPaths
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 各阶段累计所有目录的耗时。多路读取互相重叠，累计值可以超过整轮耗时。 */
internal class DirectoryWalk(
    val paths: Set<String>,
    val entryCount: Long,
    val listSumNs: Long,
    val normalizeSumNs: Long,
    val childrenSumNs: Long
)

/**
 * 同一根下所有层级共用一个并发上限。子目录加入当前作用域，任一读取失败会取消整轮。
 * [onDirectory] 和 [onProgress] 可并发执行，调用方负责安全地收集结果。
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun enumerateDirectories(
    rootPath: String,
    parallelism: Int,
    onProgress: (Int) -> Unit = {},
    directoryReadError: (String) -> String = { path -> "无法读取目录 $path" },
    onDirectory: suspend (String) -> Unit = {}
): DirectoryWalk {
    val visited = ConcurrentHashMap.newKeySet<String>()
    val completed = AtomicInteger()
    val entries = AtomicLong()
    val listNs = AtomicLong()
    val normalizeNs = AtomicLong()
    val childrenNs = AtomicLong()

    withContext(Dispatchers.IO.limitedParallelism(parallelism)) {
        fun schedule(directory: File) {
            launch {
                val start = System.nanoTime()
                val path = LocalPaths.normalize(directory.path)
                normalizeNs.addAndGet(System.nanoTime() - start)
                // 规范路径去重也能阻断指向祖先目录的符号链接。
                if (!visited.add(path)) return@launch

                val listStart = System.nanoTime()
                // 触发：目录消失或不可读时 listFiles 返回 null，按空目录处理会误删子树索引。
                val children = directory.listFiles() ?: throw IOException(directoryReadError(path))
                val listEnd = System.nanoTime()
                listNs.addAndGet(listEnd - listStart)
                entries.addAndGet(children.size.toLong())

                for (child in children) {
                    ensureActive()
                    if (child.isDirectory) schedule(child)
                }
                childrenNs.addAndGet(System.nanoTime() - listEnd)
                ensureActive()
                onDirectory(path)
                onProgress(completed.incrementAndGet())
            }
        }
        schedule(File(rootPath))
    }
    return DirectoryWalk(
        visited, entries.get(), listNs.get(), normalizeNs.get(), childrenNs.get()
    )
}
