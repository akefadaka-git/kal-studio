package com.qalstudio.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BiblePackageImporterTest {
    @Test
    fun importsVerseBridgeEndNumberIntoRoom() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, QalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val json = """
                {
                  "canon": {"id": "PROTESTANT_66", "totalBooks": 66},
                  "translation": {
                    "id": "TEST_NT",
                    "displayName": "Test NT",
                    "languageCode": "en",
                    "publisher": "Test",
                    "licenseName": "Test license",
                    "licenseUrl": "https://example.org/license",
                    "scope": "New Testament only"
                  },
                  "verses": [{
                    "bookCode": "MAT",
                    "bookName": "Matthew",
                    "bookOrder": 40,
                    "chapter": 1,
                    "verseNumber": 1,
                    "verseEndNumber": 3,
                    "testament": "NT",
                    "text": "A bridged verse record"
                  }]
                }
            """.trimIndent()
            val imported = BiblePackageImporter.install(json.byteInputStream(), db.bibleDao())
            assertEquals(1, imported)
            val stored = db.bibleDao().getVersesForTranslation("TEST_NT").single()
            assertEquals(1, stored.verseNumber)
            assertEquals(3, stored.verseEndNumber)
        } finally {
            db.close()
        }
    }

    @Test
    fun bundledAmharicNewTestamentRemainsAvailableAfterDatabaseCloseAndReopen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "bible-restart-verification.db"
        context.deleteDatabase(databaseName)

        try {
            val initialDb = Room.databaseBuilder(context, QalDatabase::class.java, databaseName)
                .allowMainThreadQueries()
                .build()
            try {
                val imported = context.assets.open("bibles/amh_1962_nt.json").use {
                    BiblePackageImporter.install(it, initialDb.bibleDao())
                }
                assertEquals(BiblePackageImporter.EXPECTED_AMH_1962_NT_VERSES, imported)
            } finally {
                initialDb.close()
            }

            val reopenedDb = Room.databaseBuilder(context, QalDatabase::class.java, databaseName)
                .allowMainThreadQueries()
                .build()
            try {
                val availableEditions = reopenedDb.bibleDao().observeAvailableTranslations().first()
                assertEquals(1, availableEditions.size)
                assertEquals(BiblePackageImporter.AMH_1962_NT_ID, availableEditions.single().id)

                val storedVerses = reopenedDb.bibleDao()
                    .getVersesForTranslation(BiblePackageImporter.AMH_1962_NT_ID)
                assertEquals(BiblePackageImporter.EXPECTED_AMH_1962_NT_VERSES, storedVerses.size)
                assertEquals(
                    BiblePackageImporter.EXPECTED_AMH_1962_NT_BOOKS,
                    storedVerses.map { it.bookCode }.toSet().size
                )
            } finally {
                reopenedDb.close()
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun bundledAmharicNewTestamentImportsAllExpectedBooksAndVersesAndCanBeRetried() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, QalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val firstImport = context.assets.open("bibles/amh_1962_nt.json").use {
                BiblePackageImporter.install(it, db.bibleDao())
            }
            assertEquals(BiblePackageImporter.EXPECTED_AMH_1962_NT_VERSES, firstImport)
            val verses = db.bibleDao().getVersesForTranslation(BiblePackageImporter.AMH_1962_NT_ID)
            assertEquals(BiblePackageImporter.EXPECTED_AMH_1962_NT_VERSES, verses.size)
            assertEquals(BiblePackageImporter.EXPECTED_AMH_1962_NT_BOOKS, verses.map { it.bookCode }.toSet().size)
            assertTrue(verses.all { it.text.isNotBlank() })
            val translation = db.bibleDao().getTranslation(BiblePackageImporter.AMH_1962_NT_ID)
            assertEquals(BiblePackageImporter.AMH_1962_NT_DISPLAY_NAME, translation?.displayName)
            assertEquals(BiblePackageImporter.AMH_1962_NT_PRINTED_EDITION, translation?.printedEdition)
            assertEquals(true, translation?.rightsVerified)
            assertEquals("PUBLISHED_NON_COMMERCIAL_PERMISSION", translation?.rightsStatus)

            val secondImport = context.assets.open("bibles/amh_1962_nt.json").use {
                BiblePackageImporter.install(it, db.bibleDao())
            }
            assertEquals(firstImport, secondImport)
            assertEquals(BiblePackageImporter.EXPECTED_AMH_1962_NT_VERSES, db.bibleDao().getVersesForTranslation(BiblePackageImporter.AMH_1962_NT_ID).size)
        } finally {
            db.close()
        }
    }
}
