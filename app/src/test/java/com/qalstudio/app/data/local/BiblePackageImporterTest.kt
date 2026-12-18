package com.qalstudio.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BiblePackageImporterTest {
    @Test
    fun importsVerseBridgeEndNumberIntoRoom() {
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
            val stored = kotlinx.coroutines.runBlocking { db.bibleDao().getVersesForTranslation("TEST_NT").single() }
            assertEquals(1, stored.verseNumber)
            assertEquals(3, stored.verseEndNumber)
        } finally {
            db.close()
        }
    }
}
