package com.qalstudio.app.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QalDatabaseMigration23Test {
    @Test
    fun migrationBackfillsVerseEndNumberFromExistingVerseNumber() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "qal-migration-2-3-test.db"
        context.deleteDatabase(name)

        val versionTwo = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE bible_verses (" +
                                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                                "translationId TEXT NOT NULL, bookCode TEXT NOT NULL, " +
                                "bookName TEXT NOT NULL, bookOrder INTEGER NOT NULL, " +
                                "chapter INTEGER NOT NULL, verseNumber INTEGER NOT NULL, " +
                                "text TEXT NOT NULL)"
                        )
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
        versionTwo.writableDatabase
        versionTwo.close()

        val versionThree = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        error("Version 2 database should be upgraded, not created")
                    }

                    override fun onUpgrade(
                        db: androidx.sqlite.db.SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) {
                        assertEquals(2, oldVersion)
                        assertEquals(3, newVersion)
                        QalDatabase.MIGRATION_2_3.migrate(db)
                    }
                })
                .build()
        )

        try {
            val db = versionThree.writableDatabase
            db.query("SELECT verseNumber, verseEndNumber FROM bible_verses ORDER BY verseNumber").use { cursor ->
                assertEquals(2, cursor.count)
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
                assertEquals(1, cursor.getInt(1))
                cursor.moveToNext()
                assertEquals(2, cursor.getInt(0))
                assertEquals(2, cursor.getInt(1))
            }
        } finally {
            versionThree.close()
            context.deleteDatabase(name)
        }
    }
}
