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

    private fun verse(translationId: String, number: Int, text: String = "Verse $number") =
        BibleVerseEntity(
            translationId = translationId,
            bookCode = "MAT",
            bookName = "Matthew",
            bookOrder = 40,
            chapter = 1,
            verseNumber = number,
            text = text
        )

    @Test
    fun verseBridgeRangePersistsAndReadsBackAsOneReference() = runBlocking {
        val db = database()
        try {
            val dao = db.bibleDao()
            dao.installTranslation(translation("AMH"), listOf(verse("AMH", 1).copy(verseEndNumber = 2)))
            val stored = dao.getVersesForTranslation("AMH").single()
            assertEquals(1, stored.verseNumber)
            assertEquals(2, stored.verseEndNumber)
        } finally { db.close() }
    }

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
    fun installedVerseIsImmediatelySearchableThroughFullTextIndex() = runBlocking {
        val db = database()
        try {
            val dao = db.bibleDao()
            dao.installTranslation(translation("ENG"), listOf(verse("ENG", 1, "Jesus loves the world")))
            assertEquals(1, dao.countSearchVerses("Jesus", "ENG"))
            assertEquals("Jesus loves the world", dao.searchVerses("Jesus", "ENG").single().text)
        } finally {
            db.close()
        }
    }

    @Test
    fun explicitIndexBuildIndexesEveryWordForFastSubsequentSearches() = runBlocking {
        val db = database()
        try {
            val dao = db.bibleDao()
            dao.installTranslation(
                translation("ENG"),
                listOf(verse("ENG", 1, "Jesus loves the world with everlasting grace"))
            )
            dao.rebuildSearchIndex(
                androidx.sqlite.db.SimpleSQLiteQuery(
                    "INSERT INTO bible_verse_search(bible_verse_search) VALUES('rebuild')"
                )
            )
            listOf("Jesus", "loves", "world", "everlasting", "grace").forEach { word ->
                assertEquals("Expected the FTS token index to contain $word", 1, dao.countSearchVerses(word, "ENG"))
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun directTextFallbackFindsVerseWhenFtsIndexHasNoEntry() = runBlocking {
        val db = database()
        try {
            val dao = db.bibleDao()
            dao.installTranslation(translation("ENG"), listOf(verse("ENG", 1, "Jesus loves the world")))
            assertEquals(1, dao.countSearchVersesFallback("Jesus", "ENG"))
            assertEquals("Jesus loves the world", dao.searchVersesFallback("Jesus", "ENG").single().text)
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
}
