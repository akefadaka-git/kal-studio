package com.qalstudio.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QalDatabaseMigration23Test {
    @Test
    fun roomOpensAndValidatesFullVersionThreeSchemaAfterVersionTwoMigration() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "qal-room-migration-2-3-validation.db"
        context.deleteDatabase(name)

        val legacy = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        createVersionTwoSchema(db)
                        db.execSQL(
                            "INSERT INTO bible_verses (translationId, bookCode, bookName, bookOrder, chapter, verseNumber, text) " +
                                "VALUES ('AMH_1962_NT', 'MAT', 'Matthew', 40, 1, 1, 'First verse'), " +
                                "('AMH_1962_NT', 'MAT', 'Matthew', 40, 1, 2, 'Second verse')"
                        )
                    }

                    override fun onUpgrade(
                        db: androidx.sqlite.db.SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) = error("Unexpected upgrade while creating version 2")
                })
                .build()
        )
        legacy.writableDatabase
        legacy.close()

        // Opening through Room invokes the production migration and Room's generated
        // TableInfo/Index/Fts validation against the complete version-3 schema.
        val upgraded = Room.databaseBuilder(context, QalDatabase::class.java, name)
            .addMigrations(QalDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val database = upgraded.openHelper.writableDatabase
            assertEquals(3, database.version)
            val verses = runBlocking { upgraded.bibleDao().getVersesForTranslation("AMH_1962_NT") }
            assertEquals(2, verses.size)
            assertEquals(1, verses[0].verseNumber)
            assertEquals(1, verses[0].verseEndNumber)
            assertEquals(2, verses[1].verseNumber)
            assertEquals(2, verses[1].verseEndNumber)
            assertNotNull(upgraded.sermonDao())
            assertNotNull(upgraded.audioRecordingDao())
        } finally {
            upgraded.close()
            context.deleteDatabase(name)
        }
    }

    private fun createVersionTwoSchema(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE sermon_drafts (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, " +
                "passage TEXT NOT NULL, outline TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)"
        )
        db.execSQL("CREATE INDEX index_sermon_drafts_updatedAt ON sermon_drafts(updatedAt)")
        db.execSQL(
            "CREATE TABLE audio_recordings (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, " +
                "filePath TEXT NOT NULL, durationMs INTEGER NOT NULL, createdAt INTEGER NOT NULL, recoveryState TEXT NOT NULL)"
        )
        db.execSQL("CREATE INDEX index_audio_recordings_createdAt ON audio_recordings(createdAt)")
        db.execSQL(
            "CREATE TABLE bible_translations (id TEXT NOT NULL PRIMARY KEY, displayName TEXT NOT NULL, " +
                "languageCode TEXT NOT NULL, publisher TEXT NOT NULL, licenseName TEXT NOT NULL, " +
                "licenseUrl TEXT NOT NULL, rightsVerified INTEGER NOT NULL, importedAt INTEGER NOT NULL, " +
                "sourceUrl TEXT NOT NULL DEFAULT '', sourceArchive TEXT NOT NULL DEFAULT '', " +
                "sourceArchiveSha256 TEXT NOT NULL DEFAULT '', printedEdition TEXT NOT NULL DEFAULT '', " +
                "digitalRevision TEXT NOT NULL DEFAULT '', corpusScope TEXT NOT NULL DEFAULT '', " +
                "copyrightNotice TEXT NOT NULL DEFAULT '', rightsStatus TEXT NOT NULL DEFAULT 'UNVERIFIED')"
        )
        db.execSQL("CREATE INDEX index_bible_translations_languageCode_rightsVerified ON bible_translations(languageCode, rightsVerified)")
        db.execSQL(
            "CREATE TABLE bible_verses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "translationId TEXT NOT NULL, bookCode TEXT NOT NULL, bookName TEXT NOT NULL, " +
                "bookOrder INTEGER NOT NULL, chapter INTEGER NOT NULL, verseNumber INTEGER NOT NULL, text TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE UNIQUE INDEX index_bible_verses_translationId_bookOrder_chapter_verseNumber " +
                "ON bible_verses(translationId, bookOrder, chapter, verseNumber)"
        )
        db.execSQL(
            "CREATE VIRTUAL TABLE bible_verse_search USING FTS4(text, content=`bible_verses`, tokenize=unicode61)"
        )
        db.execSQL(
            "CREATE TRIGGER room_fts_content_sync_bible_verse_search_BEFORE_UPDATE BEFORE UPDATE ON bible_verses BEGIN " +
                "DELETE FROM bible_verse_search WHERE docid=old.id; END"
        )
        db.execSQL(
            "CREATE TRIGGER room_fts_content_sync_bible_verse_search_BEFORE_DELETE BEFORE DELETE ON bible_verses BEGIN " +
                "DELETE FROM bible_verse_search WHERE docid=old.id; END"
        )
        db.execSQL(
            "CREATE TRIGGER room_fts_content_sync_bible_verse_search_AFTER_UPDATE AFTER UPDATE ON bible_verses BEGIN " +
                "INSERT INTO bible_verse_search(docid, text) VALUES (new.id, new.text); END"
        )
        db.execSQL(
            "CREATE TRIGGER room_fts_content_sync_bible_verse_search_AFTER_INSERT AFTER INSERT ON bible_verses BEGIN " +
                "INSERT INTO bible_verse_search(docid, text) VALUES (new.id, new.text); END"
        )
    }
}
