package com.giant8east.photomanager.data.scan

import com.giant8east.photomanager.data.media.ThumbGenerator
import com.giant8east.photomanager.util.LocalPaths
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DirectoryScannerWalkTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun walksNestedDirectoriesAndReportsHasImageEntriesAccurately() = runBlocking {
        val root = tempFolder.newFolder("GalleryRoot")
        // 纯容器目录（不含图片，含非图片文本和嵌套子目录）
        File(root, "readme.txt").writeText("note")

        // 叶子画廊目录（含图片、.thumb、.nomedia）
        val leafAlbum = File(root, "1001-[画师A] 夏日").apply { mkdirs() }
        File(leafAlbum, "001.webp").writeText("img1")
        File(leafAlbum, "002.JPG").writeText("img2")
        File(leafAlbum, ThumbGenerator.THUMB_FILE_NAME).writeText("thumb")
        File(leafAlbum, ".nomedia").writeText("")

        // 嵌套画师目录：本身无图，下有空子目录与含图合集子目录
        val artistDir = File(root, "12345_画师B").apply { mkdirs() }
        val emptySubdir = File(artistDir, "empty_sub").apply { mkdirs() }
        val nestedAlbum = File(artistDir, "2001-[画师B] 合集").apply { mkdirs() }
        File(nestedAlbum, "p0.png").writeText("img3")

        val results = LinkedHashMap<String, Boolean>()
        DirectoryScanner.walkDirectoryTree(root.path) { walked ->
            results[walked.path] = walked.hasImageEntries
        }

        assertEquals(5, results.size)
        assertFalse(results.getValue(LocalPaths.normalize(root.path)))
        assertTrue(results.getValue(LocalPaths.normalize(leafAlbum.path)))
        assertFalse(results.getValue(LocalPaths.normalize(artistDir.path)))
        assertFalse(results.getValue(LocalPaths.normalize(emptySubdir.path)))
        assertTrue(results.getValue(LocalPaths.normalize(nestedAlbum.path)))
    }

    @Test
    fun missingRootDirectoryEmitsNothing() = runBlocking {
        val missing = File(tempFolder.root, "does_not_exist")
        val visited = mutableListOf<WalkedDirectory>()

        DirectoryScanner.walkDirectoryTree(missing.path) { walked ->
            visited += walked
        }

        assertTrue(visited.isEmpty())
    }
}
