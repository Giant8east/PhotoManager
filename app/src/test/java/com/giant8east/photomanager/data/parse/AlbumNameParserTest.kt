package com.giant8east.photomanager.data.parse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumNameParserTest {

    @Test
    fun standardAiGeneratedFormatExtractsAuthorTitleAndAiTag() {
        val parsed = AlbumNameParser.parse("123456-[作者A] 画廊标题 [AI Generated]")
        assertEquals("123456", parsed.externalId)
        assertEquals("作者A", parsed.author)
        assertEquals("画廊标题", parsed.displayTitle)
        assertTrue(parsed.isAiGenerated)
        assertNull(parsed.eventTag)
        assertEquals(
            listOf(
                ParsedTag(AlbumNameParser.NS_AUTHOR, "作者A"),
                ParsedTag(AlbumNameParser.NS_OTHER, AlbumNameParser.TAG_AI_GENERATED)
            ),
            parsed.tags
        )
    }

    @Test
    fun formatWithEventPrefixAndParenthesizedAiGenerated() {
        val parsed = AlbumNameParser.parse("987654-(C103) [画师B] 作品名称 (AI Generated)")
        assertEquals("987654", parsed.externalId)
        assertEquals("C103", parsed.eventTag)
        assertEquals("画师B", parsed.author)
        assertEquals("作品名称", parsed.displayTitle)
        assertTrue(parsed.isAiGenerated)
    }

    @Test
    fun aiGeneratedInAuthorSlotIsNotTreatedAsAuthor() {
        val parsed = AlbumNameParser.parse("556677-[AI Generated] 纯标题作品")
        assertEquals("556677", parsed.externalId)
        assertNull(parsed.author)
        assertEquals("纯标题作品", parsed.displayTitle)
        assertTrue(parsed.isAiGenerated)
        assertEquals(
            listOf(ParsedTag(AlbumNameParser.NS_OTHER, AlbumNameParser.TAG_AI_GENERATED)),
            parsed.tags
        )
    }

    @Test
    fun nonAuthorBracketTagIsNotTreatedAsAuthor() {
        val parsed = AlbumNameParser.parse("112233-[Chinese] 汉化合集")
        assertNull(parsed.author)
        assertFalse(parsed.isAiGenerated)
        assertEquals("[Chinese] 汉化合集", parsed.displayTitle)
    }

    @Test
    fun artistDirectoryFormatExtractsArtistName() {
        val parsed = AlbumNameParser.parse("884422_画师小明")
        assertEquals("884422", parsed.externalId)
        assertEquals("画师小明", parsed.author)
        assertEquals("画师小明", parsed.displayTitle)
        assertFalse(parsed.isAiGenerated)
    }

    @Test
    fun splitSubdirectoryInheritsAuthorFromArtistParentDir() {
        val parsed = AlbumNameParser.parse(
            rawName = "998877_夏日海滩",
            parentDirName = "884422_画师小明"
        )
        assertEquals("画师小明", parsed.author)
        assertEquals("夏日海滩", parsed.displayTitle)
    }

    @Test
    fun fullWidthBracketsAndDashSeparatedAuthorAreParsed() {
        val fullWidth = AlbumNameParser.parse("123456- 【作者名称】 实际标题")
        assertEquals("123456", fullWidth.externalId)
        assertEquals("作者名称", fullWidth.author)
        assertEquals("实际标题", fullWidth.displayTitle)

        val dashSeparated = AlbumNameParser.parse("123456-作者名称 - 实际标题")
        assertEquals("123456", dashSeparated.externalId)
        assertEquals("作者名称", dashSeparated.author)
        assertEquals("实际标题", dashSeparated.displayTitle)

        // 已有方括号作者时，标题里的 ` - ` 副标题不应被误拆
        val bracketWithSubtitle = AlbumNameParser.parse("123456-[作者A] 主标题 - 副标题")
        assertEquals("作者A", bracketWithSubtitle.author)
        assertEquals("主标题 - 副标题", bracketWithSubtitle.displayTitle)
    }

    @Test
    fun plainLocalFolderFallsBackCleanly() {
        val parsed = AlbumNameParser.parse("2026日本旅行")
        assertNull(parsed.author)
        assertFalse(parsed.isAiGenerated)
        assertEquals("2026日本旅行", parsed.displayTitle)
        assertTrue(parsed.tags.isEmpty())
    }
}
