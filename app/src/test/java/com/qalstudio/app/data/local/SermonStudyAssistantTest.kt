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
}
