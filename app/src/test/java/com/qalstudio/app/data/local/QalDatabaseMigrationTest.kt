package com.qalstudio.app.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QalDatabaseMigrationTest {
    @Test
    fun versionThreeToFourRebuildsExistingVerseSearchIndex() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context).name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE bible_verses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, translationId TEXT NOT NULL, bookCode TEXT NOT NULL, bookName TEXT NOT NULL, bookOrder INTEGER NOT NULL, chapter INTEGER NOT NULL, verseNumber INTEGER NOT NULL, verseEndNumber INTEGER, text TEXT NOT NULL)")
                    db.execSQL("CREATE VIRTUAL TABLE bible_verse_search USING fts4(text, content='bible_verses')")
                    db.execSQL("INSERT INTO bible_verses (translationId, bookCode, bookName, bookOrder, chapter, verseNumber, text) VALUES ('ENG_WEBU_66', 'JHN', 'John', 43, 3, 16, 'For God so loved the world')")
                }
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        try {
            val db = helper.writableDatabase
            QalDatabase.MIGRATION_3_4.migrate(db)
            db.query("SELECT v.text FROM bible_verse_search s JOIN bible_verses v ON v.id = s.rowid WHERE bible_verse_search MATCH 'loved'").use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals("For God so loved the world", cursor.getString(0))
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun versionOneMigrationPreservesExistingBibleRowsAndAddsNullableRangeColumn() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context).name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE bible_translations (id TEXT NOT NULL PRIMARY KEY, displayName TEXT NOT NULL, languageCode TEXT NOT NULL, publisher TEXT NOT NULL, licenseName TEXT NOT NULL, licenseUrl TEXT NOT NULL, rightsVerified INTEGER NOT NULL, importedAt INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE bible_verses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, translationId TEXT NOT NULL, bookCode TEXT NOT NULL, bookName TEXT NOT NULL, bookOrder INTEGER NOT NULL, chapter INTEGER NOT NULL, verseNumber INTEGER NOT NULL, text TEXT NOT NULL)")
                    db.execSQL("INSERT INTO bible_translations VALUES ('LEGACY', 'Legacy edition', 'am', 'Old publisher', 'Old license', 'https://old.example/license', 1, 123)")
                    db.execSQL("INSERT INTO bible_verses (translationId, bookCode, bookName, bookOrder, chapter, verseNumber, text) VALUES ('LEGACY', 'MAT', 'Matthew', 40, 1, 1, 'Existing verse')")
                }
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        try {
            val db = helper.writableDatabase
            QalDatabase.MIGRATION_1_2.migrate(db)
            QalDatabase.MIGRATION_2_3.migrate(db)
            db.query("SELECT displayName, rightsVerified, rightsStatus FROM bible_translations WHERE id = 'LEGACY'").use { cursor ->
                assertEquals(1, cursor.count); cursor.moveToFirst()
                assertEquals("Legacy edition", cursor.getString(0))
                assertFalse(cursor.getInt(1) == 1)
                assertEquals("LEGACY_UNVERIFIED", cursor.getString(2))
            }
            db.query("SELECT verseNumber, verseEndNumber, text FROM bible_verses WHERE translationId = 'LEGACY'").use { cursor ->
                assertEquals(1, cursor.count); cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0)); assertNull(if (cursor.isNull(1)) null else cursor.getString(1))
                assertEquals("Existing verse", cursor.getString(2))
            }
        } finally { helper.close() }
    }

    @Test
    fun versionFourToFivePreservesExistingSermonOutlineAsEditableSection() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context).name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE sermon_drafts (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, passage TEXT NOT NULL, outline TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
                    db.execSQL("INSERT INTO sermon_drafts VALUES ('draft-1', 'Grace', 'Ephesians 2:8-10', 'Main idea: Saved by grace', 100, 200)")
                }
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        try {
            val db = helper.writableDatabase
            QalDatabase.MIGRATION_4_5.migrate(db)
            db.query("SELECT draftId, sectionKey, title, content, origin, sortOrder, updatedAt FROM sermon_draft_sections").use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals("draft-1", cursor.getString(0))
                assertEquals("LEGACY_OUTLINE", cursor.getString(1))
                assertEquals("Previous sermon outline", cursor.getString(2))
                assertEquals("Main idea: Saved by grace", cursor.getString(3))
                assertEquals("USER", cursor.getString(4))
                assertEquals(0, cursor.getInt(5))
                assertEquals(200L, cursor.getLong(6))
            }
        } finally {
            helper.close()
        }
    }

}
