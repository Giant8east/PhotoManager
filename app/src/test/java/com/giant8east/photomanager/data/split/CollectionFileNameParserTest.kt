package com.giant8east.photomanager.data.split

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun rejectsNonMatchingFileNames() {
        assertNull(CollectionFileNameParser.parseCollectionFile("00000458.webp"))
        assertNull(CollectionFileNameParser.parseCollectionFile(".thumb"))
        assertNull(CollectionFileNameParser.parseCollectionFile("random_image.png"))
    }

    @Test
    fun parsesArtistDirectoryAndSanitizesSubdirectoryName() {
        val artist = CollectionFileNameParser.parseArtistDirectory("12345678_画师_A")
        assertEquals("12345678", artist?.artistId)
        assertEquals("画师_A", artist?.artistName)

        val sub = CollectionFileNameParser.buildSubdirectoryName("98765", "Title:A/B*C?")
        assertEquals("98765_Title_A_B_C_", sub)
    }
}
