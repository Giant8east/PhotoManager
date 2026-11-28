package com.giant8east.photomanager.data.split

import com.giant8east.photomanager.data.media.ThumbGenerator
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CollectionSplitterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun analyzesAndMovesMultiPageCollectionsIdempotentlyWithoutLosingFiles() = runBlocking {
        val aiRoot = tempFolder.newFolder("ShaftImages-AI")
        val artistDir = File(aiRoot, "12345_画师A").apply { mkdirs() }
        // 合集 1（3 张）
        File(artistDir, "Summer_Beach_1001_p00.png").writeText("a0")
        File(artistDir, "Summer_Beach_1001_p01.png").writeText("a1")
        File(artistDir, "Summer_Beach_1001_p02.png").writeText("a2")
        // 合集 2（2 张）
        File(artistDir, "Night_City_1002_p0.jpg").writeText("b0")
        File(artistDir, "Night_City_1002_p1.jpg").writeText("b1")
        // 单图合集（1 张）
        File(artistDir, "Solo_1003_p0.webp").writeText("c0")
        // 未匹配散图（1 张）+ 旧 .thumb
        File(artistDir, "loose_note.png").writeText("loose")
        File(artistDir, ThumbGenerator.THUMB_FILE_NAME).writeText("thumb")

        val analyzer = CollectionSplitAnalyzer()
        val plan = analyzer.analyze(artistDir.path)!!
        assertEquals("画师A", plan.artistName)
        assertTrue(plan.isAiDirectory)
        assertTrue(plan.isSplittable)
        assertEquals(3, plan.groups.size)
        assertEquals(1, plan.singlePageGroupCount)
        assertEquals(1, plan.unmatchedCount)

        // 默认不拆单图合集：拆出 2 个标准格式子目录（带作者与 AI 标记）、移动 5 张图
        val firstRun = CollectionSplitter.moveFiles(artistDir, plan, includeSinglePage = false)
        assertEquals(2, firstRun.createdDirectories.size)
        assertEquals(5, firstRun.movedFiles)
        assertEquals(0, firstRun.failedFiles)
        assertFalse(File(artistDir, ThumbGenerator.THUMB_FILE_NAME).exists())
        assertTrue(File(artistDir, "Solo_1003_p0.webp").isFile)
        assertTrue(File(artistDir, "loose_note.png").isFile)
        assertEquals(3, File(artistDir, "1001-[画师A] Summer_Beach [AI Generated]").listFiles()?.size)
        assertEquals(2, File(artistDir, "1002-[画师A] Night_City [AI Generated]").listFiles()?.size)

        // 幂等重跑：目标目录和文件均已存在，不再移动也不覆盖、不报错
        val secondRun = CollectionSplitter.moveFiles(artistDir, plan, includeSinglePage = false)
        assertEquals(0, secondRun.movedFiles)
        assertEquals(0, secondRun.failedFiles)
    }
}
