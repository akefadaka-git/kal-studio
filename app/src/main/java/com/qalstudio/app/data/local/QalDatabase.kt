package com.qalstudio.app.data.local

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "sermon_drafts", indices = [Index("updatedAt")])
data class SermonDraftEntity(
    @PrimaryKey val id: String,
    val title: String,
    val passage: String,
    val outline: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "audio_recordings", indices = [Index("createdAt")])
data class AudioRecordingEntity(
    @PrimaryKey val id: String,
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val createdAt: Long,
    val recoveryState: String = "complete"
)

@Entity(
    tableName = "bible_translations",
    indices = [Index(value = ["languageCode", "rightsVerified"])]
)
data class BibleTranslationEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val languageCode: String,
    val publisher: String,
    val licenseName: String,
    val licenseUrl: String,
    val rightsVerified: Boolean,
    val importedAt: Long,
    @ColumnInfo(defaultValue = "''") val sourceUrl: String = "",
    @ColumnInfo(defaultValue = "''") val sourceArchive: String = "",
    @ColumnInfo(defaultValue = "''") val sourceArchiveSha256: String = "",
    @ColumnInfo(defaultValue = "''") val printedEdition: String = "",
    @ColumnInfo(defaultValue = "''") val digitalRevision: String = "",
    @ColumnInfo(defaultValue = "''") val corpusScope: String = "",
    @ColumnInfo(defaultValue = "''") val copyrightNotice: String = "",
    @ColumnInfo(defaultValue = "'UNVERIFIED'") val rightsStatus: String = "UNVERIFIED"
)

@Entity(
    tableName = "bible_verses",
    indices = [
        Index(value = ["translationId", "bookOrder", "chapter", "verseNumber"], unique = true)
    ]
)
data class BibleVerseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val translationId: String,
    val bookCode: String,
    val bookName: String,
    val bookOrder: Int,
    val chapter: Int,
    val verseNumber: Int,
    @ColumnInfo(defaultValue = "0") val verseEndNumber: Int = verseNumber,
    @ColumnInfo(name = "text") val text: String
)

@Entity(
    tableName = "bible_bookmarks",
    indices = [Index(value = ["translationId", "bookOrder", "chapter", "verseNumber"]), Index("createdAt")]
)
data class BibleBookmarkEntity(
    @PrimaryKey val id: String,
    val translationId: String,
    val bookCode: String,
    val bookName: String,
    val bookOrder: Int,
    val chapter: Int,
    val verseNumber: Int,
    val verseEndNumber: Int,
    val label: String,
    val createdAt: Long
)

@Entity(
    tableName = "bible_highlights",
    indices = [Index(value = ["translationId", "bookOrder", "chapter", "verseNumber"]), Index("createdAt")]
)
data class BibleHighlightEntity(
    @PrimaryKey val id: String,
    val translationId: String,
    val bookCode: String,
    val bookName: String,
    val bookOrder: Int,
    val chapter: Int,
    val verseNumber: Int,
    val verseEndNumber: Int,
    val colorKey: String,
    val createdAt: Long
)

@Entity(
    tableName = "bible_study_notes",
    indices = [Index(value = ["translationId", "bookOrder", "chapter", "verseNumber"]), Index("updatedAt")]
)
data class BibleStudyNoteEntity(
    @PrimaryKey val id: String,
    val translationId: String,
    val bookCode: String,
    val bookName: String,
    val bookOrder: Int,
    val chapter: Int,
    val verseNumber: Int,
    val verseEndNumber: Int,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class BibleBookOption(
    val bookCode: String,
    val bookName: String,
    val bookOrder: Int
)

@Fts4(contentEntity = BibleVerseEntity::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "bible_verse_search")
data class BibleVerseSearchEntity(
    @ColumnInfo(name = "text") val text: String
)

@Dao
interface SermonDao {
    @Query("SELECT * FROM sermon_drafts ORDER BY updatedAt DESC")
    fun observeDrafts(): Flow<List<SermonDraftEntity>>

    @Query("SELECT * FROM sermon_drafts WHERE id = :id LIMIT 1")
    suspend fun getDraft(id: String): SermonDraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceDraft(draft: SermonDraftEntity)

    @Transaction
    suspend fun saveIfNewer(draft: SermonDraftEntity) {
        val existing = getDraft(draft.id)
        if (existing == null || draft.updatedAt > existing.updatedAt) {
            replaceDraft(draft)
        }
    }

    @Query("DELETE FROM sermon_drafts WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface AudioRecordingDao {
    @Query("SELECT * FROM audio_recordings ORDER BY createdAt DESC")
    fun observeRecordings(): Flow<List<AudioRecordingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(recording: AudioRecordingEntity)

    @Query("DELETE FROM audio_recordings WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface BibleDao {
    @Query("SELECT * FROM bible_translations ORDER BY displayName")
    fun observeAvailableTranslations(): Flow<List<BibleTranslationEntity>>

    @Query("SELECT * FROM bible_translations WHERE rightsVerified = 1 ORDER BY displayName")
    fun observeLicensedTranslations(): Flow<List<BibleTranslationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addTranslation(translation: BibleTranslationEntity)

    @Query("SELECT * FROM bible_translations WHERE id = :translationId LIMIT 1")
    suspend fun getTranslation(translationId: String): BibleTranslationEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVerses(verses: List<BibleVerseEntity>)

    @Query("DELETE FROM bible_verses WHERE translationId = :translationId")
    suspend fun deleteVersesForTranslation(translationId: String)

    @Query("SELECT * FROM bible_verses WHERE translationId = :translationId ORDER BY bookOrder, chapter, verseNumber")
    suspend fun getVersesForTranslation(translationId: String): List<BibleVerseEntity>

    @Query("""
        SELECT DISTINCT bookCode, bookName, bookOrder
        FROM bible_verses
        WHERE translationId = :translationId
        ORDER BY bookOrder
    """)
    suspend fun getBooks(translationId: String): List<BibleBookOption>

    @Query("""
        SELECT DISTINCT chapter
        FROM bible_verses
        WHERE translationId = :translationId AND bookCode = :bookCode
        ORDER BY chapter
    """)
    suspend fun getChapters(translationId: String, bookCode: String): List<Int>

    @Query("""
        SELECT * FROM bible_verses
        WHERE translationId = :translationId AND bookCode = :bookCode AND chapter = :chapter
        ORDER BY verseNumber
    """)
    suspend fun getChapter(translationId: String, bookCode: String, chapter: Int): List<BibleVerseEntity>

    @Query("""
        SELECT * FROM bible_verses
        WHERE translationId = :translationId
          AND LOWER(bookName) = LOWER(:bookName)
          AND chapter = :chapter
          AND verseNumber BETWEEN :startVerse AND :endVerse
        ORDER BY verseNumber
    """)
    suspend fun getVerseRange(
        translationId: String,
        bookName: String,
        chapter: Int,
        startVerse: Int,
        endVerse: Int
    ): List<BibleVerseEntity>

    @Transaction
    suspend fun installTranslation(translation: BibleTranslationEntity, verses: List<BibleVerseEntity>) {
        require(translation.licenseName.isNotBlank() && translation.licenseUrl.isNotBlank()) {
            "License name and license URL are required."
        }
        require(verses.isNotEmpty() && verses.all { it.translationId == translation.id }) {
            "The package must contain verses for the selected translation."
        }
        require(verses.all { it.verseNumber > 0 && it.verseEndNumber >= it.verseNumber }) {
            "Verse ranges must have positive start numbers and end at or after their start."
        }
        verses.groupBy { it.bookCode to it.chapter }.values.forEach { chapterVerses ->
            val ordered = chapterVerses.sortedBy { it.verseNumber }
            require(ordered.zipWithNext().all { (current, next) -> current.verseEndNumber < next.verseNumber }) {
                "The translation package contains duplicate or overlapping verse ranges."
            }
        }
        deleteVersesForTranslation(translation.id)
        addTranslation(translation)
        insertVerses(verses)
    }

    @Query("""
        SELECT v.* FROM bible_verse_search
        JOIN bible_verses AS v ON v.id = bible_verse_search.rowid
        WHERE bible_verse_search MATCH :matchQuery
          AND v.translationId = :translationId
        ORDER BY v.bookOrder, v.chapter, v.verseNumber
        LIMIT :limit
    """)
    suspend fun searchVerses(
        matchQuery: String,
        translationId: String,
        limit: Int = 100
    ): List<BibleVerseEntity>
}

@Dao
interface BibleStudyDao {
    @Query("SELECT * FROM bible_bookmarks ORDER BY createdAt DESC")
    fun observeBookmarks(): Flow<List<BibleBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveBookmark(bookmark: BibleBookmarkEntity)

    @Query("DELETE FROM bible_bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: String)

    @Query("SELECT * FROM bible_highlights ORDER BY createdAt DESC")
    fun observeHighlights(): Flow<List<BibleHighlightEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveHighlight(highlight: BibleHighlightEntity)

    @Query("DELETE FROM bible_highlights WHERE id = :id")
    suspend fun deleteHighlight(id: String)

    @Query("SELECT * FROM bible_study_notes ORDER BY updatedAt DESC")
    fun observeNotes(): Flow<List<BibleStudyNoteEntity>>

    @Query("SELECT * FROM bible_study_notes WHERE id = :id LIMIT 1")
    suspend fun getNote(id: String): BibleStudyNoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveNote(note: BibleStudyNoteEntity)

    @Query("DELETE FROM bible_study_notes WHERE id = :id")
    suspend fun deleteNote(id: String)
}

@Database(
    entities = [
        SermonDraftEntity::class,
        AudioRecordingEntity::class,
        BibleTranslationEntity::class,
        BibleVerseEntity::class,
        BibleVerseSearchEntity::class,
        BibleBookmarkEntity::class,
        BibleHighlightEntity::class,
        BibleStudyNoteEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class QalDatabase : RoomDatabase() {
    abstract fun sermonDao(): SermonDao
    abstract fun audioRecordingDao(): AudioRecordingDao
    abstract fun bibleDao(): BibleDao
    abstract fun bibleStudyDao(): BibleStudyDao
    abstract fun backupDao(): BackupDao

    companion object {
        @Volatile private var instance: QalDatabase? = null

        fun get(context: Context): QalDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                QalDatabase::class.java,
                "qal-studio.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { instance = it }
        }

        /** Closes the cached application database so instrumentation can create a truly fresh file. */
        internal fun resetForTests() {
            synchronized(this) {
                instance?.close()
                instance = null
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bible_translations ADD COLUMN sourceUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bible_translations ADD COLUMN sourceArchive TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bible_translations ADD COLUMN sourceArchiveSha256 TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bible_translations ADD COLUMN printedEdition TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bible_translations ADD COLUMN digitalRevision TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bible_translations ADD COLUMN corpusScope TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bible_translations ADD COLUMN copyrightNotice TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bible_translations ADD COLUMN rightsStatus TEXT NOT NULL DEFAULT 'UNVERIFIED'")
                db.execSQL("UPDATE bible_translations SET rightsVerified = 0, rightsStatus = 'LEGACY_UNVERIFIED'")
                db.execSQL("UPDATE bible_translations SET publisher = 'United Bible Societies', licenseName = 'Non-commercial use with required copyright statement', licenseUrl = 'https://ebible.org/amh/copyright.htm', sourceUrl = 'https://ebible.org/amh/copyright.htm', sourceArchive = 'https://ebible.org/Scriptures/amh_usfm.zip', printedEdition = '1962 እ.አ.አ.', digitalRevision = '2003', corpusScope = 'New Testament only', copyrightNotice = 'The New Testament in the Amharic language of Ethiopia. copyright © 1962, 2003 United Bible Societies. Language: አማርኛ (Amharic). Amharic NT. Revised Amharic Bible in XML (2003). Printed version by United Bible Societies (C)1962. E-Text in transliterated ASCII format by Lapsley/Brooks Foundation 1994. Unicode UTF-8 transformation and XML-tagging by Dirk Röckmann 2003 (www.nt-text.net). With kind permission of the Bible Society of Ethiopia. Every non-commercial work using this data in any form must fully include this copyright statement!' WHERE id = 'AMH_1962_NT'")
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bible_verses ADD COLUMN verseEndNumber INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE bible_verses SET verseEndNumber = verseNumber")
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS bible_bookmarks (
                        id TEXT NOT NULL,
                        translationId TEXT NOT NULL,
                        bookCode TEXT NOT NULL,
                        bookName TEXT NOT NULL,
                        bookOrder INTEGER NOT NULL,
                        chapter INTEGER NOT NULL,
                        verseNumber INTEGER NOT NULL,
                        verseEndNumber INTEGER NOT NULL,
                        label TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        PRIMARY KEY(id)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bible_bookmarks_translationId_bookOrder_chapter_verseNumber ON bible_bookmarks (translationId, bookOrder, chapter, verseNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bible_bookmarks_createdAt ON bible_bookmarks (createdAt)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS bible_highlights (
                        id TEXT NOT NULL,
                        translationId TEXT NOT NULL,
                        bookCode TEXT NOT NULL,
                        bookName TEXT NOT NULL,
                        bookOrder INTEGER NOT NULL,
                        chapter INTEGER NOT NULL,
                        verseNumber INTEGER NOT NULL,
                        verseEndNumber INTEGER NOT NULL,
                        colorKey TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        PRIMARY KEY(id)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bible_highlights_translationId_bookOrder_chapter_verseNumber ON bible_highlights (translationId, bookOrder, chapter, verseNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bible_highlights_createdAt ON bible_highlights (createdAt)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS bible_study_notes (
                        id TEXT NOT NULL,
                        translationId TEXT NOT NULL,
                        bookCode TEXT NOT NULL,
                        bookName TEXT NOT NULL,
                        bookOrder INTEGER NOT NULL,
                        chapter INTEGER NOT NULL,
                        verseNumber INTEGER NOT NULL,
                        verseEndNumber INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        content TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        PRIMARY KEY(id)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bible_study_notes_translationId_bookOrder_chapter_verseNumber ON bible_study_notes (translationId, bookOrder, chapter, verseNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bible_study_notes_updatedAt ON bible_study_notes (updatedAt)")
            }
        }
    }
}