package com.giant8east.photomanager.data.split

import com.giant8east.photomanager.data.media.ThumbGenerator
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CollectionAggregatorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun resolveCommonParent_returnsParentWhenAllShareSameParent() {
        val root = tempFolder.newFolder("AI水")
        val a = File(root, "1001_a")
        val b = File(root, "1002_b")
        assertEquals(root.path, CollectionAggregator.resolveCommonParent(listOf(a.path, b.path)))

        val otherRoot = tempFolder.newFolder("Other")
        val c = File(otherRoot, "1003_c")
        assertNull(CollectionAggregator.resolveCommonParent(listOf(a.path, c.path)))
    }

    @Test
    fun moveFilesToTarget_aggregatesImagesSkipsThumbAndDeletesEmptySourceDir() {
        val targetDir = tempFolder.newFolder("AI水")
        val sub1 = File(targetDir, "1001_a").apply { mkdirs() }
        val sub2 = File(targetDir, "1002_b").apply { mkdirs() }
        val sub3 = File(targetDir, "1003_with_note").apply { mkdirs() }

        File(sub1, "img_1001.png").writeText("one")
        File(sub1, ThumbGenerator.THUMB_FILE_NAME).writeText("thumb1")

        File(sub2, "img_1002.png").writeText("two")
        // 目标目录已存在同名文件：不覆盖，源目录保留冲突文件
        File(sub2, "dup.png").writeText("from-sub2")
        File(targetDir, "dup.png").writeText("existing")

        File(sub3, "img_1003.png").writeText("three")
        File(sub3, "note.txt").writeText("keep me")

        val summary = CollectionAggregator.moveFilesToTarget(
            sourceDirs = listOf(sub1, sub2, sub3),
            targetDir = targetDir
        )

        assertEquals(3, summary.movedFiles)
        assertEquals(1, summary.skippedExisting)
        assertEquals(0, summary.failedFiles)
        assertEquals(1, summary.removedEmptyDirs)

        assertTrue(File(targetDir, "img_1001.png").isFile)
        assertTrue(File(targetDir, "img_1002.png").isFile)
        assertTrue(File(targetDir, "img_1003.png").isFile)
        assertEquals("existing", File(targetDir, "dup.png").readText())
        assertFalse(File(targetDir, ThumbGenerator.THUMB_FILE_NAME).exists())

        // sub1 完全为空（仅剩 .thumb）应被删除；sub2 留有冲突图、sub3 留有 note.txt，均应保留
        assertFalse(sub1.exists())
        assertTrue(sub2.exists())
        assertTrue(File(sub2, "dup.png").isFile)
        assertTrue(sub3.exists())
        assertTrue(File(sub3, "note.txt").isFile)
    }
}
