package com.qalstudio.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BibleSearchQueryTest {
    @Test fun allWordsRequiresEveryTerm() {
        assertEquals("grace AND peace", BibleSearchQuery.toFtsExpression("Grace, peace!", BibleSearchMode.ALL_WORDS))
    }

    @Test fun anyWordMatchesEitherTerm() {
        assertEquals("grace OR peace", BibleSearchQuery.toFtsExpression("grace peace", BibleSearchMode.ANY_WORD))
    }

    @Test fun exactPhrasePreservesWordOrder() {
        assertEquals("\\"grace and peace\\"", BibleSearchQuery.toFtsExpression("grace and peace", BibleSearchMode.EXACT_PHRASE))
    }

    @Test fun prefixExpandsOnlyTheFinalTerm() {
        assertEquals("kingdom AND hea*", BibleSearchQuery.toFtsExpression("kingdom hea", BibleSearchMode.PREFIX))
    }

    @Test fun emptyOrPunctuationOnlyQueryIsRejected() {
        assertNull(BibleSearchQuery.toFtsExpression("  -- !! ", BibleSearchMode.ALL_WORDS))
    }

    @Test fun amharicTermsAreRetained() {
        assertEquals("እግዚአብሔር AND ፍቅር", BibleSearchQuery.toFtsExpression("እግዚአብሔር ፍቅር", BibleSearchMode.ALL_WORDS))
    }

    @Test fun fallbackAllWordsRequiresEveryWord() {
        assertTrue(BibleSearchQuery.fallbackMatches("Jesus brings grace and peace", "grace peace", BibleSearchMode.ALL_WORDS))
        assertFalse(BibleSearchQuery.fallbackMatches("Jesus brings grace", "grace peace", BibleSearchMode.ALL_WORDS))
    }

    @Test fun fallbackAnyWordAcceptsEitherWord() {
        assertTrue(BibleSearchQuery.fallbackMatches("Jesus brings grace", "grace peace", BibleSearchMode.ANY_WORD))
        assertFalse(BibleSearchQuery.fallbackMatches("Jesus brings hope", "grace peace", BibleSearchMode.ANY_WORD))
    }

    @Test fun fallbackExactPhraseRequiresContiguousOrderedWords() {
        assertTrue(BibleSearchQuery.fallbackMatches("Jesus brings grace and peace", "grace and peace", BibleSearchMode.EXACT_PHRASE))
        assertFalse(BibleSearchQuery.fallbackMatches("peace and grace", "grace and peace", BibleSearchMode.EXACT_PHRASE))
    }

    @Test fun fallbackPrefixExpandsOnlyTheFinalQueryTerm() {
        assertTrue(BibleSearchQuery.fallbackMatches("The kingdom of heaven is near", "kingdom hea", BibleSearchMode.PREFIX))
        assertTrue(BibleSearchQuery.fallbackMatches("The heavenly kingdom is near", "kingdom hea", BibleSearchMode.PREFIX))
        assertFalse(BibleSearchQuery.fallbackMatches("The kingdomx of heaven is near", "kingdom hea", BibleSearchMode.PREFIX))
    }

    @Test fun fallbackSupportsAmharicWords() {
        assertTrue(BibleSearchQuery.fallbackMatches("እግዚአብሔር ፍቅር ነው", "እግዚአብሔር ፍቅር", BibleSearchMode.ALL_WORDS))
    }
}
