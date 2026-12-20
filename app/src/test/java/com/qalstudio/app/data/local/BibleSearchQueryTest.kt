package com.qalstudio.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BibleSearchQueryTest {
    @Test fun allWordsRequiresEveryTerm() {
        assertEquals("grace AND peace", BibleSearchQuery.toFtsExpression("Grace, peace!", BibleSearchMode.ALL_WORDS))
    }

    @Test fun anyWordMatchesEitherTerm() {
        assertEquals("grace OR peace", BibleSearchQuery.toFtsExpression("grace peace", BibleSearchMode.ANY_WORD))
    }

    @Test fun exactPhrasePreservesWordOrder() {
        assertEquals("\"grace and peace\"", BibleSearchQuery.toFtsExpression("grace and peace", BibleSearchMode.EXACT_PHRASE))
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
}
