/** 用真实临时目录校验遍历覆盖范围，用可控的时间读取验证并发和取消。 */
package com.giant8east.photomanager.data.scan

import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DirectoryBenchmarkTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun allWorkerCountsVisitTheSameTreeWithoutChangingFiles() = runBlocking {
        val root = temporaryFolder.newFolder("图库")
        val artist = temporaryFolder.newFolder("图库", "画师")
        val empty = temporaryFolder.newFolder("图库", "画师", "空目录")
        val album = temporaryFolder.newFolder("图库", "画师", "合集")
        val namedLikeImage = temporaryFolder.newFolder("图库", "cover.jpg")
        val expectedPaths = setOf(root, artist, empty, album, namedLikeImage).map { it.canonicalPath }.toSet()
        val files = mapOf(
            "画师/散图.png" to "散图",
            "画师/合集/001.jpg" to "图一",
            "画师/合集/.thumb" to "原封面",
            "cover.jpg/001.jpg" to "图二"
        )
        for ((path, text) in files) File(root, path).writeText(text, Charsets.UTF_8)

        for (parallelism in listOf(1, 2, 4, 8, 16)) {
            val walk = enumerateDirectories(root.path, parallelism)
            assertEquals(expectedPaths, walk.paths)
            // 四个子目录和四个文件，扫描根本身不占条目。
            assertEquals(8L, walk.entryCount)
        }

        val after = root.walkTopDown().filter { it.isFile }.associate { file ->
            file.relativeTo(root).invariantSeparatorsPath to file.readText(Charsets.UTF_8)
        }
        assertEquals(files, after)
    }

    @Test(expected = IOException::class)
    fun missingRootDoesNotCountAsAnEmptyTree() = runBlocking<Unit> {
        enumerateDirectories(File(temporaryFolder.root, "不存在").path, 4)
    }

    @Test
    fun missingTimesOnEitherSideNeverCountAsHits() = runBlocking {
        val snapshot = mapOf("不变" to "1", "变更" to "1", "已删除" to "1", "旧值缺失" to null, "均缺失" to null)
        val current = mapOf("不变" to "1", "变更" to "2", "旧值缺失" to "3")
        val changes = checkDirectoryTimes(snapshot, 4, readModifiedAt = { path -> current[path] })

        assertEquals(1, changes.unchanged)
        assertEquals(1, changes.changed)
        assertEquals(3, changes.unavailable)
    }

    @Test
    fun fullSnapshotChecksEveryKnownDirectoryExactlyOnceAtEachSetting() = runBlocking {
        // 按实测规模覆盖纯容器、空目录和相册，同名子目录由完整路径区分。
        val snapshot = (1..3428).associate { "/根/$it/同名目录" to "初次时间" }
        for (parallelism in listOf(1, 2, 4, 8, 16)) {
            val reads = ConcurrentHashMap.newKeySet<String>()
            val changes = checkDirectoryTimes(snapshot, parallelism, readModifiedAt = { path ->
                assertTrue(reads.add(path))
                when (path) {
                    "/根/2772/同名目录" -> "变更时间"
                    "/根/3428/同名目录" -> null
                    else -> snapshot.getValue(path)
                }
            })
            assertEquals(snapshot.keys, reads)
            assertEquals(3426, changes.unchanged)
            assertEquals(1, changes.changed)
            assertEquals(1, changes.unavailable)
        }
    }

    @Test
    fun suspendedReadsStillOccupyTheirWorkerSlots() = runBlocking {
        val snapshot = (1..100).associate { "/相册/$it" to "1" }
        val active = AtomicInteger()
        val parallelism = 4
        val changes = checkDirectoryTimes(snapshot, parallelism, readModifiedAt = {
            assertTrue(active.incrementAndGet() <= parallelism)
            yield()
            active.decrementAndGet()
            "1"
        })

        assertEquals(0, active.get())
        assertEquals(snapshot.size, changes.unchanged)
    }

    @Test
    fun cancellingTheCheckStopsInFlightReads() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val stopped = CompletableDeferred<Unit>()
        val job = launch {
            checkDirectoryTimes(mapOf("相册" to "1"), 1, readModifiedAt = {
                started.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    stopped.complete(Unit)
                }
            })
            error("取消后不应返回一份完成的结果")
        }

        started.await()
        job.cancelAndJoin()
        assertTrue(stopped.isCompleted)
    }
}
