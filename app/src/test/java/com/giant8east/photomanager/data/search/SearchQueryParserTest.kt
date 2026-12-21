package com.giant8east.photomanager.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchQueryParserTest {

    @Test
    fun extractSuggestionTarget_returnsNullForBlankOrTrailingSpace() {
        assertNull(SearchQueryParser.extractSuggestionTarget(""))
        assertNull(SearchQueryParser.extractSuggestionTarget("   "))
        assertNull(SearchQueryParser.extractSuggestionTarget("author "))
        assertNull(SearchQueryParser.extractSuggestionTarget("event:C103 "))
    }

    @Test
    fun extractSuggestionTarget_returnsNullForClosedQuotedTag() {
        assertNull(SearchQueryParser.extractSuggestionTarget("""author:"Foo Bar""""))
        assertNull(SearchQueryParser.extractSuggestionTarget("""other:"AI Generated""""))
    }

    @Test
    fun extractSuggestionTarget_matchesFreeTextAcrossAllNamespaces() {
        assertEquals(
            SuggestionTarget(namespace = null, keyword = "tif"),
            SearchQueryParser.extractSuggestionTarget("tif")
        )
        assertEquals(
            SuggestionTarget(namespace = null, keyword = "foo bar"),
            SearchQueryParser.extractSuggestionTarget("event:C103 foo bar")
        )
    }

    @Test
    fun extractSuggestionTarget_matchesExplicitNamespacePrefixes() {
        assertEquals(
            SuggestionTarget(namespace = "author", keyword = "tif"),
            SearchQueryParser.extractSuggestionTarget("author:tif")
        )
        assertEquals(
            SuggestionTarget(namespace = "event", keyword = "c1"),
            SearchQueryParser.extractSuggestionTarget("EVENT:c1")
        )
        assertEquals(
            SuggestionTarget(namespace = "other", keyword = "ai gen"),
            SearchQueryParser.extractSuggestionTarget("""event:C103 other:"ai gen""")
        )
    }

    @Test
    fun extractSuggestionTarget_returnsEmptyKeywordForBareNamespaceColon() {
        assertEquals(
            SuggestionTarget(namespace = "author", keyword = ""),
            SearchQueryParser.extractSuggestionTarget("author:")
        )
        assertEquals(
            SuggestionTarget(namespace = "event", keyword = ""),
            SearchQueryParser.extractSuggestionTarget("event:")
        )
    }

    @Test
    fun replaceTrailingWithTag_replacesFreeTextOrOpenNamespaceToken() {
        assertEquals(
            """author:"Tifa Art"""",
            SearchQueryParser.replaceTrailingWithTag("tif", "author", "Tifa Art")
        )
        assertEquals(
            "event:C103",
            SearchQueryParser.replaceTrailingWithTag("event:c1", "event", "C103")
        )
        assertEquals(
            """event:C103 author:"Tifa Art"""",
            SearchQueryParser.replaceTrailingWithTag("event:C103 author:tif", "author", "Tifa Art")
        )
        assertEquals(
            """event:C103 other:"AI Generated"""",
            SearchQueryParser.replaceTrailingWithTag("""event:C103 other:"ai gen""", "other", "AI Generated")
        )
    }
}
