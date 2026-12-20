/** 验证并发遍历与同步入队的交接，避免把中断时的部分路径当作清理依据。 */
package com.giant8east.photomanager.data.scan

import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DirectoryTraversalTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun parallelWalkWaitsForEveryDirectoryToBeEnqueuedExactlyOnce() = runBlocking {
        val root = temporaryFolder.root.canonicalPath
        val expected = mutableSetOf(root)
        val albums = mutableSetOf<String>()
        repeat(16) { index ->
            val artist = "画师$index"
            expected.add(temporaryFolder.newFolder(artist).canonicalPath)
            albums.add(temporaryFolder.newFolder(artist, "合集").canonicalPath)
        }
        expected.addAll(albums)

        val enqueued = ConcurrentLinkedQueue<String>()
        val started = AtomicInteger()
        val siblingsStarted = CompletableDeferred<Unit>()
        val allowEnqueue = CompletableDeferred<Unit>()
        val traversal = async {
            enumerateDirectories(root, 8) { path ->
                // 等两个不同分支同时进入回调，再统一放行，避免依赖线程调度顺序。
                if (path in albums) {
                    if (started.incrementAndGet() == 2) siblingsStarted.complete(Unit)
                    allowEnqueue.await()
                }
                enqueued.add(path)
            }
        }

        siblingsStarted.await()
        assertFalse(traversal.isCompleted)
        allowEnqueue.complete(Unit)
        val walk = traversal.await()
        assertEquals(expected, walk.paths)
        assertEquals(expected.size, enqueued.size)
        assertEquals(expected, enqueued.toSet())
    }

    @Test
    fun failedEnqueueAbortsTheWalkAndCancelsSuspendedSiblings() {
        val waiting = temporaryFolder.newFolder("等待入队").canonicalPath
        val failing = temporaryFolder.newFolder("入队失败").canonicalPath
        val started = CompletableDeferred<Unit>()
        val stopped = CompletableDeferred<Unit>()
        val failure = assertThrows(IOException::class.java) {
            runBlocking {
                enumerateDirectories(temporaryFolder.root.path, 8) { path ->
                    if (path == waiting) {
                        started.complete(Unit)
                        try {
                            awaitCancellation()
                        } finally {
                            stopped.complete(Unit)
                        }
                    }
                    if (path == failing) {
                        started.await()
                        throw IOException("入队失败")
                    }
                }
            }
        }
        assertEquals("入队失败", failure.message)
        assertTrue(stopped.isCompleted)
    }

    @Test
    fun cancellingDuringEnqueueDoesNotReturnAPartialWalk() = runBlocking {
        val album = temporaryFolder.newFolder("相册").canonicalPath
        val started = CompletableDeferred<Unit>()
        val traversal = launch {
            enumerateDirectories(temporaryFolder.root.path, 8) { path ->
                if (path == album) {
                    started.complete(Unit)
                    awaitCancellation()
                }
            }
            error("取消后不应交付目录清单")
        }

        started.await()
        traversal.cancelAndJoin()
        assertTrue(traversal.isCancelled)
    }
}
