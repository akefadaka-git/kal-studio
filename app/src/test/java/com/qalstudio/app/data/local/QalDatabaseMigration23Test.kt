package com.qalstudio.app.data.local

import android.content.Context
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QalDatabaseMigration23Test {
    @Test
    fun exportedVersionTwoDatabaseMigratesAndPreservesEveryExistingDataDomain() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context: Context = instrumentation.targetContext
        val databaseName = "qal-room-migration-2-3-exported-schema.db"
        context.deleteDatabase(databaseName)

        val helper = MigrationTestHelper(instrumentation, QalDatabase::class.java)
        val versionTwo = helper.createDatabase(databaseName, 2)
        try {
            versionTwo.execSQL(
                """
                INSERT INTO bible_translations (
                    id, displayName, languageCode, publisher, licenseName, licenseUrl,
                    rightsVerified, importedAt, sourceUrl, sourceArchive, sourceArchiveSha256,
                    printedEdition, digitalRevision, corpusScope, copyrightNotice, rightsStatus
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any?>(
                    "AMH_1962_NT", "Amharic New Testament", "am", "United Bible Societies",
                    "Non-commercial use", "https://example.test/license", 1, 1700000000L,
                    "https://example.test/source", "amh_usfm.zip", "a".repeat(64),
                    "1962 እ.አ.አ.", "2003", "New Testament only", "Required copyright notice",
                    "VERIFIED"
                )
            )
            versionTwo.execSQL(
                """
                INSERT INTO bible_verses (
                    id, translationId, bookCode, bookName, bookOrder, chapter, verseNumber, text
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any?>(101L, "AMH_1962_NT", "JHN", "John", 43, 3, 16, "For God so loved the world")
            )
            versionTwo.execSQL(
                """
                INSERT INTO sermon_drafts (id, title, passage, outline, createdAt, updatedAt)
                VALUES (?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any?>("draft-v2-1", "God's Love", "John 3:16", "Introduction and three points", 100L, 200L)
            )
            versionTwo.execSQL(
                """
                INSERT INTO audio_recordings (id, title, filePath, durationMs, createdAt, recoveryState)
                VALUES (?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any?>("recording-v2-1", "Sunday message", "/recordings/sunday.m4a", 240000L, 300L, "complete")
            )
        } finally {
            versionTwo.close()
        }

        // This loads the committed Room-generated v2 JSON, applies the exact
        // production Migration(2, 3), then validates the result against the
        // committed Room-generated v3 JSON.
        val migrated = helper.runMigrationsAndValidate(
            databaseName,
            3,
            true,
            QalDatabase.MIGRATION_2_3
        )
        try {
            assertEquals(3, migrated.version)

            migrated.query(
                "SELECT displayName, languageCode, publisher, licenseName, licenseUrl, rightsVerified, importedAt, sourceUrl, sourceArchive, sourceArchiveSha256, printedEdition, digitalRevision, corpusScope, copyrightNotice, rightsStatus FROM bible_translations WHERE id = 'AMH_1962_NT'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Amharic New Testament", cursor.getString(0))
                assertEquals("am", cursor.getString(1))
                assertEquals("United Bible Societies", cursor.getString(2))
                assertEquals("Non-commercial use", cursor.getString(3))
                assertEquals("https://example.test/license", cursor.getString(4))
                assertEquals(1, cursor.getInt(5))
                assertEquals(1700000000L, cursor.getLong(6))
                assertEquals("https://example.test/source", cursor.getString(7))
                assertEquals("amh_usfm.zip", cursor.getString(8))
                assertEquals("a".repeat(64), cursor.getString(9))
                assertEquals("1962 እ.አ.አ.", cursor.getString(10))
                assertEquals("2003", cursor.getString(11))
                assertEquals("New Testament only", cursor.getString(12))
                assertEquals("Required copyright notice", cursor.getString(13))
                assertEquals("VERIFIED", cursor.getString(14))
                assertFalse(cursor.moveToNext())
            }

            migrated.query(
                "SELECT id, translationId, bookCode, bookName, bookOrder, chapter, verseNumber, verseEndNumber, text FROM bible_verses WHERE id = 101"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("AMH_1962_NT", cursor.getString(1))
                assertEquals("JHN", cursor.getString(2))
                assertEquals("John", cursor.getString(3))
                assertEquals(43, cursor.getInt(4))
                assertEquals(3, cursor.getInt(5))
                assertEquals(16, cursor.getInt(6))
                assertEquals(16, cursor.getInt(7))
                assertEquals("For God so loved the world", cursor.getString(8))
                assertFalse(cursor.moveToNext())
            }

            migrated.query(
                "SELECT id, title, passage, outline, createdAt, updatedAt FROM sermon_drafts WHERE id = 'draft-v2-1'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("God's Love", cursor.getString(1))
                assertEquals("John 3:16", cursor.getString(2))
                assertEquals("Introduction and three points", cursor.getString(3))
                assertEquals(100L, cursor.getLong(4))
                assertEquals(200L, cursor.getLong(5))
                assertFalse(cursor.moveToNext())
            }

            migrated.query(
                "SELECT id, title, filePath, durationMs, createdAt, recoveryState FROM audio_recordings WHERE id = 'recording-v2-1'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Sunday message", cursor.getString(1))
                assertEquals("/recordings/sunday.m4a", cursor.getString(2))
                assertEquals(240000L, cursor.getLong(3))
                assertEquals(300L, cursor.getLong(4))
                assertEquals("complete", cursor.getString(5))
                assertFalse(cursor.moveToNext())
            }

            migrated.query(
                "SELECT COUNT(*) FROM bible_verse_search WHERE bible_verse_search MATCH 'loved'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
        } finally {
            migrated.close()
            context.deleteDatabase(databaseName)
        }
    }
}
