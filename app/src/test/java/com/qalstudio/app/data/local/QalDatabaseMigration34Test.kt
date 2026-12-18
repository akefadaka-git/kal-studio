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
class QalDatabaseMigration34Test {
    @Test
    fun exportedVersionThreeDatabaseMigratesAndPreservesExistingDataDomains() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context: Context = instrumentation.targetContext
        val databaseName = "qal-room-migration-3-4-exported-schema.db"
        context.deleteDatabase(databaseName)
        val helper = MigrationTestHelper(instrumentation, QalDatabase::class.java)

        val versionThree = helper.createDatabase(databaseName, 3)
        try {
            versionThree.execSQL(
                """INSERT INTO bible_translations (
                    id, displayName, languageCode, publisher, licenseName, licenseUrl,
                    rightsVerified, importedAt, sourceUrl, sourceArchive, sourceArchiveSha256,
                    printedEdition, digitalRevision, corpusScope, copyrightNotice, rightsStatus
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                arrayOf<Any?>(
                    "AMH_1962_NT", "Amharic New Testament", "am", "United Bible Societies",
                    "Non-commercial use", "https://example.test/license", 1, 1700000000L,
                    "https://example.test/source", "amh_usfm.zip", "a".repeat(64),
                    "1962 እ.አ.አ.", "2003", "New Testament only", "Required copyright notice", "VERIFIED"
                )
            )
            versionThree.execSQL(
                """INSERT INTO bible_verses (
                    id, translationId, bookCode, bookName, bookOrder, chapter,
                    verseNumber, verseEndNumber, text
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                arrayOf<Any?>(
                    301L, "AMH_1962_NT", "JHN", "John", 43, 3, 16, 16,
                    "For God so loved the world"
                )
            )
            versionThree.execSQL(
                "INSERT INTO sermon_drafts (id, title, passage, outline, createdAt, updatedAt) VALUES (?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>("draft-v3-1", "God's Love", "John 3:16", "Introduction and three points", 100L, 200L)
            )
            versionThree.execSQL(
                "INSERT INTO audio_recordings (id, title, filePath, durationMs, createdAt, recoveryState) VALUES (?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>("recording-v3-1", "Sunday message", "/recordings/sunday.m4a", 240000L, 300L, "complete")
            )
        } finally {
            versionThree.close()
        }

        val migrated = helper.runMigrationsAndValidate(
            databaseName, 4, true, QalDatabase.MIGRATION_3_4
        )
        try {
            assertEquals(4, migrated.version)
            migrated.query(
                "SELECT displayName, languageCode, publisher, licenseName, licenseUrl, rightsVerified, importedAt, sourceUrl, sourceArchive, sourceArchiveSha256, printedEdition, digitalRevision, corpusScope, copyrightNotice, rightsStatus FROM bible_translations WHERE id = 'AMH_1962_NT'"
            ).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Amharic New Testament", c.getString(0))
                assertEquals("am", c.getString(1))
                assertEquals("United Bible Societies", c.getString(2))
                assertEquals("Non-commercial use", c.getString(3))
                assertEquals("https://example.test/license", c.getString(4))
                assertEquals(1, c.getInt(5))
                assertEquals(1700000000L, c.getLong(6))
                assertEquals("https://example.test/source", c.getString(7))
                assertEquals("amh_usfm.zip", c.getString(8))
                assertEquals("a".repeat(64), c.getString(9))
                assertEquals("1962 እ.አ.አ.", c.getString(10))
                assertEquals("2003", c.getString(11))
                assertEquals("New Testament only", c.getString(12))
                assertEquals("Required copyright notice", c.getString(13))
                assertEquals("VERIFIED", c.getString(14))
                assertFalse(c.moveToNext())
            }
            migrated.query(
                "SELECT translationId, bookCode, bookName, bookOrder, chapter, verseNumber, verseEndNumber, text FROM bible_verses WHERE id = 301"
            ).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("AMH_1962_NT", c.getString(0))
                assertEquals("JHN", c.getString(1))
                assertEquals("John", c.getString(2))
                assertEquals(43, c.getInt(3))
                assertEquals(3, c.getInt(4))
                assertEquals(16, c.getInt(5))
                assertEquals(16, c.getInt(6))
                assertEquals("For God so loved the world", c.getString(7))
                assertFalse(c.moveToNext())
            }
            migrated.query(
                "SELECT title, passage, outline, createdAt, updatedAt FROM sermon_drafts WHERE id = 'draft-v3-1'"
            ).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("God's Love", c.getString(0))
                assertEquals("John 3:16", c.getString(1))
                assertEquals("Introduction and three points", c.getString(2))
                assertEquals(100L, c.getLong(3))
                assertEquals(200L, c.getLong(4))
                assertFalse(c.moveToNext())
            }
            migrated.query(
                "SELECT title, filePath, durationMs, createdAt, recoveryState FROM audio_recordings WHERE id = 'recording-v3-1'"
            ).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Sunday message", c.getString(0))
                assertEquals("/recordings/sunday.m4a", c.getString(1))
                assertEquals(240000L, c.getLong(2))
                assertEquals(300L, c.getLong(3))
                assertEquals("complete", c.getString(4))
                assertFalse(c.moveToNext())
            }
            migrated.query(
                "SELECT COUNT(*) FROM bible_verse_search WHERE bible_verse_search MATCH 'loved'"
            ).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
            }
            listOf("bible_bookmarks", "bible_highlights", "bible_study_notes").forEach { table ->
                migrated.query("SELECT COUNT(*) FROM `$table`").use { c ->
                    assertTrue(c.moveToFirst())
                    assertEquals(0, c.getInt(0))
                }
            }
            listOf(
                "index_bible_bookmarks_translationId_bookOrder_chapter_verseNumber",
                "index_bible_bookmarks_createdAt",
                "index_bible_highlights_translationId_bookOrder_chapter_verseNumber",
                "index_bible_highlights_createdAt",
                "index_bible_study_notes_translationId_bookOrder_chapter_verseNumber",
                "index_bible_study_notes_updatedAt"
            ).forEach { index ->
                migrated.query(
                    "SELECT COUNT(*) FROM sqlite_master WHERE type = 'index' AND name = '$index'"
                ).use { c ->
                    assertTrue(c.moveToFirst())
                    assertEquals(1, c.getInt(0))
                }
            }
        } finally {
            migrated.close()
            context.deleteDatabase(databaseName)
        }
    }
}
