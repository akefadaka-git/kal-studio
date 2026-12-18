package com.qalstudio.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BibleStudyDaoTest {
    private fun database(): QalDatabase =
        Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            QalDatabase::class.java
        ).allowMainThreadQueries().build()

    private fun bookmark(id: String = "bookmark-1") = BibleBookmarkEntity(
        id = id,
        translationId = "AMH_1962_NT",
        bookCode = "JHN",
        bookName = "John",
        bookOrder = 43,
        chapter = 3,
        verseNumber = 16,
        verseEndNumber = 16,
        label = "God's love",
        createdAt = 100L
    )

    @Test
    fun bookmarksHighlightsAndNotesPersistAndCanBeDeleted() = runBlocking {
        val db = database()
        try {
            val dao = db.bibleStudyDao()
            dao.saveBookmark(bookmark())
            dao.saveHighlight(
                BibleHighlightEntity(
                    id = "highlight-1", translationId = "AMH_1962_NT",
                    bookCode = "JHN", bookName = "John", bookOrder = 43,
                    chapter = 3, verseNumber = 16, verseEndNumber = 16,
                    colorKey = "yellow", createdAt = 110L
                )
            )
            val note = BibleStudyNoteEntity(
                id = "note-1", translationId = "AMH_1962_NT",
                bookCode = "JHN", bookName = "John", bookOrder = 43,
                chapter = 3, verseNumber = 16, verseEndNumber = 16,
                title = "Study note", content = "God's love is central.",
                createdAt = 120L, updatedAt = 120L
            )
            dao.saveNote(note)

            assertEquals(listOf("bookmark-1"), dao.observeBookmarks().first().map { it.id })
            assertEquals(listOf("highlight-1"), dao.observeHighlights().first().map { it.id })
            assertEquals(note, dao.getNote("note-1"))
            assertEquals(listOf("note-1"), dao.observeNotes().first().map { it.id })

            dao.deleteBookmark("bookmark-1")
            dao.deleteHighlight("highlight-1")
            dao.deleteNote("note-1")
            assertEquals(emptyList<BibleBookmarkEntity>(), dao.observeBookmarks().first())
            assertEquals(emptyList<BibleHighlightEntity>(), dao.observeHighlights().first())
            assertNull(dao.getNote("note-1"))
        } finally {
            db.close()
        }
    }

    @Test
    fun savingAnExistingNoteReplacesItsContentWithoutChangingIdentity() = runBlocking {
        val db = database()
        try {
            val dao = db.bibleStudyDao()
            val original = BibleStudyNoteEntity(
                id = "note-1", translationId = "AMH_1962_NT",
                bookCode = "JHN", bookName = "John", bookOrder = 43,
                chapter = 3, verseNumber = 16, verseEndNumber = 16,
                title = "Original", content = "First draft",
                createdAt = 100L, updatedAt = 100L
            )
            dao.saveNote(original)
            val revised = original.copy(title = "Revised", content = "Second draft", updatedAt = 200L)
            dao.saveNote(revised)
            assertEquals(revised, dao.getNote("note-1"))
            assertEquals(1, dao.observeNotes().first().size)
        } finally {
            db.close()
        }
    }
}
