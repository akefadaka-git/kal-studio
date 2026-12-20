package com.qalstudio.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SermonStudyAssistantTest {
    private val john = BibleBookSummary("JHN", 43, "John", 21, 879)

    @Test
    fun resolvesBookChapterAndVerseRange() {
        val passage = SermonStudyAssistant.resolveReference("John 3:16-18", listOf(john))
        assertNotNull(passage)
        assertEquals(3, passage!!.chapter)
        assertEquals(16, passage.startVerse)
        assertEquals(18, passage.endVerse)
        assertEquals("John 3:16-18", passage.reference())
    }

    @Test
    fun rejectsUnknownBookAndInvalidChapter() {
        assertNull(SermonStudyAssistant.resolveReference("Unknown 3:16", listOf(john)))
        assertNull(SermonStudyAssistant.resolveReference("John 22:1", listOf(john)))
    }

    @Test
    fun characterSuggestionsIncludeOnlyNamesFoundInPassageText() {
        val verses = listOf(
            BibleVerseEntity(1, "ENG_WEBU_66", "JHN", "John", 43, 1, 1, null, "Jesus called Peter to follow him."),
            BibleVerseEntity(2, "ENG_WEBU_66", "JHN", "John", 43, 1, 2, null, "The crowd listened.")
        )
        val matches = SermonStudyAssistant.characters(verses, true)
        assertTrue(matches.any { it.displayName == "Jesus" && it.references == listOf("John 1:1") })
        assertTrue(matches.any { it.displayName == "Peter" && it.references == listOf("John 1:1") })
        assertTrue(matches.none { it.displayName == "Moses" })
    }

    @Test
    fun themeCuesAreLinkedToVerseReferences() {
        val verses = listOf(
            BibleVerseEntity(1, "ENG_WEBU_66", "JHN", "John", 43, 3, 16, null, "For God so loved the world.")
        )
        val themes = SermonStudyAssistant.themeSuggestions(verses, true)
        assertTrue(themes.any { it.contains("Love") && it.contains("3:16") })
    }

    @Test
    fun bookExpositionUsesWholeBookTextAndPassageContext() {
        val first = BibleVerseEntity(1, "ENG_WEBU_66", "JHN", "John", 43, 1, 1, null, "In the beginning was the Word.")
        val selected = BibleVerseEntity(2, "ENG_WEBU_66", "JHN", "John", 43, 1, 2, null, "The Word was with God and the Word was love.")
        val third = BibleVerseEntity(3, "ENG_WEBU_66", "JHN", "John", 43, 1, 3, null, "All things came through him.")
        val passage = ResolvedSermonPassage(john, 1, 2, 2)
        val overview = SermonStudyAssistant.bookContext(john, passage, true, listOf(first, selected, third), listOf(selected))
        assertTrue(overview.contains("AUTOMATIC BOOK OVERVIEW"))
        assertTrue(overview.contains("Chapter 1"))
        assertTrue(overview.contains("Before: John 1:1"))
        assertTrue(overview.contains("After: John 1:3"))
        assertTrue(overview.contains("REPEATED TERMS IN THIS BOOK"))
    }


    @Test
    fun preservesSingleVerseAndWholeChapterReferenceFormatting() {
        val singleVerse = SermonStudyAssistant.resolveReference("John 3:16", listOf(john))
        assertEquals("John 3:16", singleVerse!!.reference())
        val wholeChapter = SermonStudyAssistant.resolveReference("John 3", listOf(john))
        assertEquals("John 3", wholeChapter!!.reference())
        assertTrue(wholeChapter.wholeChapter)
    }

}
