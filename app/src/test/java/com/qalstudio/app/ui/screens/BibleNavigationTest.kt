package com.qalstudio.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BibleNavigationTest {
    private val chapters = listOf(50, 40, 27)

    @Test fun previousAndNextBookAreDistinctFromChapterNavigation() {
        assertEquals(BibleLocation(0, 1), BibleNavigation.previousBook(chapters, BibleLocation(1, 12)))
        assertEquals(BibleLocation(2, 1), BibleNavigation.nextBook(chapters, BibleLocation(1, 12)))
    }

    @Test fun chapterNavigationCrossesBookBoundaries() {
        assertEquals(BibleLocation(0, 50), BibleNavigation.previousChapter(chapters, BibleLocation(1, 1)))
        assertEquals(BibleLocation(1, 1), BibleNavigation.nextChapter(chapters, BibleLocation(0, 50)))
    }

    @Test fun chapterNavigationMovesWithinBook() {
        assertEquals(BibleLocation(1, 3), BibleNavigation.previousChapter(chapters, BibleLocation(1, 4)))
        assertEquals(BibleLocation(1, 5), BibleNavigation.nextChapter(chapters, BibleLocation(1, 4)))
    }

    @Test fun canonEdgesDisableBackwardAndForwardNavigation() {
        assertNull(BibleNavigation.previousBook(chapters, BibleLocation(0, 1)))
        assertNull(BibleNavigation.previousChapter(chapters, BibleLocation(0, 1)))
        assertNull(BibleNavigation.nextBook(chapters, BibleLocation(2, 27)))
        assertNull(BibleNavigation.nextChapter(chapters, BibleLocation(2, 27)))
    }
}
