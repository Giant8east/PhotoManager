package com.giant8east.photomanager.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinyinIndexBuilderTest {

    private val fakeConverter = object : PinyinConverter {
        private val map = mapOf(
            '朋' to "peng",
            '友' to "you",
            '培' to "pei",
            '养' to "yang",
            '作' to "zuo",
            '者' to "zhe"
        )

        override fun toPinyin(ch: Char): String? = map[ch]
    }

    private val builder = PinyinIndexBuilder(fakeConverter)

    @Test
    fun buildsSyllableBoundedFullPinyinAndInitials() {
        val index = builder.build("朋友")
        assertEquals("|peng|you|", index.full)
        assertEquals("py", index.initials)
    }

    @Test
    fun mixesAsciiTokensAndChineseCleanly() {
        val index = builder.build("(C103) [作者] 培养")
        assertEquals("|c103|zuo|zhe|pei|yang|", index.full)
        assertEquals("c103zzpy", index.initials)
    }

    @Test
    fun deduplicatesRepeatedTexts() {
        val index = builder.build("朋友", "朋友")
        assertEquals("|peng|you|", index.full)
        assertEquals("py", index.initials)
    }

    @Test
    fun parsesExactTagFiltersAndFreeText() {
        val parsed = SearchQueryParser.parse("""author:"作者 A" other:"AI Generated" py""")
        assertEquals(
            listOf(
                TagQueryFilter("author", "作者 A"),
                TagQueryFilter("other", "AI Generated")
            ),
            parsed.tagFilters
        )
        assertEquals("py", parsed.freeText)
    }

    @Test
    fun formatsTagTokenWithQuotesOnlyWhenContainingWhitespace() {
        assertEquals("author:作者A", SearchQueryParser.formatTagToken("author", "作者A"))
        assertEquals("""other:"AI Generated"""", SearchQueryParser.formatTagToken("other", "AI Generated"))
        assertTrue(SearchQueryParser.parse("   ").isEmpty)
    }
}
