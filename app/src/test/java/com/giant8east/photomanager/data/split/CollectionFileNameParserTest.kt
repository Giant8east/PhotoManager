package com.giant8east.photomanager.data.split

import com.giant8east.photomanager.data.parse.AlbumNameParser
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionFileNameParserTest {

    @Test
    fun parsesCollectionFileWithUnderscoresInTitle() {
        val parsed = CollectionFileNameParser.parseCollectionFile("Summer_Beach_2025_98765432_p01.png")
        assertEquals("Summer_Beach_2025", parsed?.collectionTitle)
        assertEquals("98765432", parsed?.collectionId)
        assertEquals(1, parsed?.pageNumber)
    }

    @Test
    fun parsesZeroPaddedAndSingleDigitPages() {
        val p0 = CollectionFileNameParser.parseCollectionFile("合集名称_1234567_p0.jpg")
        val p105 = CollectionFileNameParser.parseCollectionFile("合集名称_1234567_P105.WEBP")
        assertEquals(0, p0?.pageNumber)
        assertEquals(105, p105?.pageNumber)
    }

    @Test
    fun parsesSinglePageFileWithoutPageSuffix() {
        val parsed = CollectionFileNameParser.parseCollectionFile("作品名称_12345678.png")
        assertEquals("作品名称", parsed?.collectionTitle)
        assertEquals("12345678", parsed?.collectionId)
        assertEquals(0, parsed?.pageNumber)
    }

    @Test
    fun rejectsNonMatchingFileNames() {
        assertNull(CollectionFileNameParser.parseCollectionFile("00000458.webp"))
        assertNull(CollectionFileNameParser.parseCollectionFile(".thumb"))
        assertNull(CollectionFileNameParser.parseCollectionFile("random_image.png"))
        assertNull(CollectionFileNameParser.parseCollectionFile("photo_2025.png"))
        assertNull(CollectionFileNameParser.parseCollectionFile("IMG_20261201.jpg"))
        assertNull(CollectionFileNameParser.parseCollectionFile("Screenshot_20261201.png"))
        assertNull(CollectionFileNameParser.parseCollectionFile("ComfyUI_00001.png"))
        assertNull(CollectionFileNameParser.parseCollectionFile("wx_camera_1700000000.jpg"))
    }

    @Test
    fun parsesArtistDirectoryAndBuildsEhViewerStyleSubdirName() {
        val artist = CollectionFileNameParser.parseArtistDirectory("12345678_画师_A")
        assertEquals("12345678", artist?.artistId)
        assertEquals("画师_A", artist?.artistName)

        val plainSub = CollectionFileNameParser.buildSubdirectoryName("98765", "Title:A/B*C?")
        assertEquals("98765_Title_A_B_C_", plainSub)

        val artistSub = CollectionFileNameParser.buildSubdirectoryName(
            collectionId = "98765",
            rawTitle = "Summer Beach",
            artistName = "画师A",
            isAiGenerated = false
        )
        assertEquals("98765-[画师A] Summer Beach", artistSub)

        val aiSub = CollectionFileNameParser.buildSubdirectoryName(
            collectionId = "98765",
            rawTitle = "Summer Beach",
            artistName = "画师A",
            isAiGenerated = true
        )
        assertEquals("98765-[画师A] Summer Beach [AI Generated]", aiSub)

        // 验证拆分生成的目录名能被 AlbumNameParser 无损解析（不依赖父目录）
        val parsed = AlbumNameParser.parse(aiSub)
        assertEquals("98765", parsed.externalId)
        assertEquals("画师A", parsed.author)
        assertEquals("Summer Beach", parsed.displayTitle)
        assertTrue(parsed.isAiGenerated)
    }

    @Test
    fun detectsAiAncestorDirectoryMarker() {
        assertTrue(CollectionFileNameParser.hasAiDirectoryMarker(File("/storage/ShaftImages-AI/12345_画师A")))
        assertTrue(CollectionFileNameParser.hasAiDirectoryMarker(File("/storage/Shaft/AI/12345_画师A")))
        assertFalse(CollectionFileNameParser.hasAiDirectoryMarker(File("/storage/ShaftImages/12345_画师A")))
        assertFalse(CollectionFileNameParser.hasAiDirectoryMarker(File("/storage/DAILY/12345_画师A")))
    }
}
