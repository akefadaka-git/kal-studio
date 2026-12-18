package com.qalstudio.app.data.local

import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BibleDaoTransactionTest {
    private fun database(): QalDatabase =
        Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            QalDatabase::class.java
        ).allowMainThreadQueries().build()

    private fun translation(id: String) = BibleTranslationEntity(
        id = id,
        displayName = id,
        languageCode = "en",
        publisher = "Test publisher",
        licenseName = "Test license",
        licenseUrl = "https://example.org/license",
        rightsVerified = false,
        importedAt = 1L,
        corpusScope = "New Testament only",
        rightsStatus = "TEST_UNVERIFIED"
    )

    private fun verse(translationId: String, number: Int, text: String = "Verse $number", end: Int = number) =
        BibleVerseEntity(
            translationId = translationId,
            bookCode = "MAT",
            bookName = "Matthew",
            bookOrder = 40,
            chapter = 1,
            verseNumber = number,
            verseEndNumber = end,
            text = text
        )

    @Test
    fun shorterReimportRemovesStaleVerses() = runBlocking {
        val db = database()
        try {
            val dao = db.bibleDao()
            dao.installTranslation(translation("AMH"), listOf(verse("AMH", 1), verse("AMH", 2), verse("AMH", 3)))
            dao.installTranslation(translation("AMH"), listOf(verse("AMH", 1, "Revised verse")))
            val rows = dao.getVersesForTranslation("AMH")
            assertEquals(1, rows.size)
            assertEquals("Revised verse", rows.single().text)
        } finally {
            db.close()
        }
    }

    @Test
    fun duplicateReferencesAreRejectedBeforeExistingRowsAreDeleted() = runBlocking {
        val db = database()
        try {
            val dao = db.bibleDao()
            dao.installTranslation(translation("AMH"), listOf(verse("AMH", 1, "Original")))
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { dao.installTranslation(translation("AMH"), listOf(verse("AMH", 1), verse("AMH", 1))) }
            }
            assertEquals("Original", dao.getVersesForTranslation("AMH").single().text)
        } finally {
            db.close()
        }
    }

    @Test
    fun databaseFailureRollsBackVerseDeletionAndTranslationReplacement() = runBlocking {
        val db = database()
        try {
            val dao = db.bibleDao()
            dao.installTranslation(translation("AMH"), listOf(verse("AMH", 1, "Preserve me")))
            db.openHelper.writableDatabase.execSQL(
                "CREATE TRIGGER force_bible_insert_failure BEFORE INSERT ON bible_verses " +
                    "BEGIN SELECT RAISE(ABORT, 'forced test failure'); END"
            )
            assertThrows(SQLiteException::class.java) {
                runBlocking { dao.installTranslation(translation("AMH"), listOf(verse("AMH", 2, "New"))) }
            }
            assertEquals("Preserve me", dao.getVersesForTranslation("AMH").single().text)
        } finally {
            db.close()
        }
    }

    @Test
    fun replacingOneTranslationPreservesEveryOtherTranslation() = runBlocking {
        val db = database()
        try {
            val dao = db.bibleDao()
            dao.installTranslation(translation("AMH"), listOf(verse("AMH", 1)))
            dao.installTranslation(translation("ENG"), listOf(verse("ENG", 1, "English original")))
            dao.installTranslation(translation("AMH"), listOf(verse("AMH", 2, "Amharic replacement")))
            assertEquals(1, dao.getVersesForTranslation("AMH").size)
            assertEquals("English original", dao.getVersesForTranslation("ENG").single().text)
        } finally {
            db.close()
        }
    }
    @Test
    fun verseBridgeEndNumberSurvivesRoomRoundTrip() = runBlocking {
        val db = database()
        try {
            val dao = db.bibleDao()
            dao.installTranslation(translation("AMH"), listOf(verse("AMH", 1, "Bridge text", end = 3)))
            val stored = dao.getVersesForTranslation("AMH").single()
            assertEquals(1, stored.verseNumber)
            assertEquals(3, stored.verseEndNumber)
        } finally {
            db.close()
        }
    }

    @Test
    fun overlappingVerseRangesAreRejectedWithoutDeletingExistingRows() = runBlocking {
        val db = database()
        try {
            val dao = db.bibleDao()
            dao.installTranslation(translation("AMH"), listOf(verse("AMH", 1, "Original", end = 2)))
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    dao.installTranslation(
                        translation("AMH"),
                        listOf(verse("AMH", 1, "Overlap", end = 3), verse("AMH", 3, "Overlap"))
                    )
                }
            }
            assertEquals("Original", dao.getVersesForTranslation("AMH").single().text)
        } finally {
            db.close()
        }
    }


    @Test
    fun searchResultsRetainVerseBridgeEndpoint() = runBlocking {
        val db = database()
        try {
            val dao = db.bibleDao()
            dao.installTranslation(translation("AMH"), listOf(verse("AMH", 1, "Bridge search term", end = 3)))
            val result = dao.searchVerses("\"Bridge\"", "AMH")
            assertEquals(3, result.single().verseEndNumber)
        } finally {
            db.close()
        }
    }


    @Test
    fun readerQueriesReturnCanonicalBooksChaptersAndOrderedVerses() = runBlocking {
        val db = database()
        try {
            val dao = db.bibleDao()
            dao.installTranslation(
                translation("AMH"),
                listOf(
                    verse("AMH", 2, "Second verse"),
                    verse("AMH", 1, "First verse"),
                    verse("AMH", 1, "Chapter two").copy(chapter = 2),
                    verse("AMH", 1, "Mark one").copy(bookCode = "MRK", bookName = "Mark", bookOrder = 41)
                )
            )

            val books = dao.getBooks("AMH")
            assertEquals(listOf("Matthew", "Mark"), books.map { it.bookName })
            assertEquals(listOf(1, 2), dao.getChapters("AMH", "MAT"))
            assertEquals(listOf(1, 2), dao.getChapter("AMH", "MAT", 1).map { it.verseNumber })
            assertEquals("First verse", dao.getChapter("AMH", "MAT", 1).first().text)
            assertEquals(1, dao.getChapter("AMH", "MAT", 2).size)
        } finally {
            db.close()
        }
    }

}
