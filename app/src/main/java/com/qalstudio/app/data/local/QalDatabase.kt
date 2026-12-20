package com.qalstudio.app.data.local

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.RawQuery
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteQuery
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

@Entity(
    tableName = "sermon_draft_sections",
    primaryKeys = ["draftId", "sectionKey"],
    foreignKeys = [ForeignKey(
        entity = SermonDraftEntity::class,
        parentColumns = ["id"],
        childColumns = ["draftId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("draftId"), Index(value = ["draftId", "sortOrder"])]
)
data class SermonDraftSectionEntity(
    val draftId: String,
    val sectionKey: String,
    val title: String,
    val content: String,
    val origin: String = "USER",
    val sortOrder: Int,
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
    val verseEndNumber: Int? = null,
    @ColumnInfo(name = "text") val text: String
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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(draft: SermonDraftEntity)

    @Query("DELETE FROM sermon_drafts WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM sermon_draft_sections WHERE draftId = :draftId ORDER BY sortOrder")
    fun observeSections(draftId: String): Flow<List<SermonDraftSectionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSections(sections: List<SermonDraftSectionEntity>)

    @Query("DELETE FROM sermon_draft_sections WHERE draftId = :draftId AND sectionKey = :sectionKey")
    suspend fun deleteSection(draftId: String, sectionKey: String)

    @Transaction
    suspend fun saveDraftWithSections(draft: SermonDraftEntity, sections: List<SermonDraftSectionEntity>) {
        save(draft)
        saveSections(sections)
    }
}

@Dao
interface AudioRecordingDao {
    @Query("SELECT * FROM audio_recordings ORDER BY createdAt DESC")
    fun observeRecordings(): Flow<List<AudioRecordingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(recording: AudioRecordingEntity)
}

data class BibleBookSummary(
    val bookCode: String,
    val bookOrder: Int,
    val bookName: String,
    val chapterCount: Int,
    val verseCount: Int
)

@Dao
interface BibleDao {
    @Query("SELECT * FROM bible_translations ORDER BY displayName")
    fun observeAvailableTranslations(): Flow<List<BibleTranslationEntity>>

    @Query("SELECT * FROM bible_translations WHERE id = :translationId LIMIT 1")
    suspend fun getTranslation(translationId: String): BibleTranslationEntity?

    @Query("SELECT * FROM bible_translations WHERE rightsVerified = 1 ORDER BY displayName")
    fun observeLicensedTranslations(): Flow<List<BibleTranslationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addTranslation(translation: BibleTranslationEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVerses(verses: List<BibleVerseEntity>)

    @Query("DELETE FROM bible_verses WHERE translationId = :translationId")
    suspend fun deleteVersesForTranslation(translationId: String)

    @Query("SELECT * FROM bible_verses WHERE translationId = :translationId ORDER BY bookOrder, chapter, verseNumber")
    suspend fun getVersesForTranslation(translationId: String): List<BibleVerseEntity>

    @Query("SELECT * FROM bible_verses WHERE translationId = :translationId AND bookCode = :bookCode ORDER BY chapter, verseNumber")
    suspend fun getVersesForBook(translationId: String, bookCode: String): List<BibleVerseEntity>

    @Query("SELECT * FROM bible_verses WHERE translationId = :translationId GROUP BY bookCode ORDER BY bookOrder")
    suspend fun getBooksForTranslation(translationId: String): List<BibleVerseEntity>

    @Query("""
        SELECT bookCode, bookOrder, bookName, COUNT(DISTINCT chapter) AS chapterCount, SUM(COALESCE(verseEndNumber, verseNumber) - verseNumber + 1) AS verseCount
        FROM bible_verses WHERE translationId = :translationId
        GROUP BY bookCode, bookOrder, bookName ORDER BY bookOrder
    """)
    suspend fun getBookSummaries(translationId: String): List<BibleBookSummary>

    @Query("SELECT * FROM bible_verses WHERE translationId = :translationId AND bookCode = :bookCode GROUP BY chapter ORDER BY chapter")
    suspend fun getChaptersForBook(translationId: String, bookCode: String): List<BibleVerseEntity>

    @Query("SELECT * FROM bible_verses WHERE translationId = :translationId AND bookCode = :bookCode AND chapter = :chapter ORDER BY verseNumber")
    suspend fun getChapterVerses(translationId: String, bookCode: String, chapter: Int): List<BibleVerseEntity>

    @Transaction
    suspend fun installTranslation(translation: BibleTranslationEntity, verses: List<BibleVerseEntity>) {
        require(translation.licenseName.isNotBlank() && translation.licenseUrl.isNotBlank()) {
            "License name and license URL are required."
        }
        require(verses.isNotEmpty() && verses.all { it.translationId == translation.id }) {
            "The package must contain verses for the selected translation."
        }
        require(verses.all { it.verseEndNumber == null || it.verseEndNumber > it.verseNumber }) { "Invalid verse range end." }
        verses.groupBy { Triple(it.translationId, it.bookCode, it.chapter) }.values.forEach { chapterVerses ->
            var previousEnd = 0
            chapterVerses.sortedBy { it.verseNumber }.forEach { verse ->
                require(verse.verseNumber > previousEnd) { "Bible package contains overlapping verse ranges." }
                previousEnd = verse.verseEndNumber ?: verse.verseNumber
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
          AND (:bookCode IS NULL OR v.bookCode = :bookCode)
        ORDER BY v.bookOrder, v.chapter, v.verseNumber
        LIMIT :limit
    """)
    suspend fun searchVerses(
        matchQuery: String,
        translationId: String,
        limit: Int = 100,
        bookCode: String? = null
    ): List<BibleVerseEntity>

    @Query("""
        SELECT v.* FROM bible_verses AS v
        WHERE v.translationId = :translationId
          AND (:bookCode IS NULL OR v.bookCode = :bookCode)
          AND LOWER(v.text) LIKE '%' || LOWER(:searchText) || '%'
        ORDER BY v.bookOrder, v.chapter, v.verseNumber
        LIMIT :limit
    """)
    suspend fun searchVersesFallback(searchText: String, translationId: String, limit: Int = 100, bookCode: String? = null): List<BibleVerseEntity>

    @Query("""
        SELECT COUNT(*) FROM bible_verses AS v
        WHERE v.translationId = :translationId
          AND (:bookCode IS NULL OR v.bookCode = :bookCode)
          AND LOWER(v.text) LIKE '%' || LOWER(:searchText) || '%'
    """)
    suspend fun countSearchVersesFallback(searchText: String, translationId: String, bookCode: String? = null): Int

    @Query("SELECT COUNT(*) FROM bible_verses WHERE translationId = :translationId")
    suspend fun countVerses(translationId: String): Int

    @Query("SELECT * FROM bible_verses WHERE translationId = :translationId ORDER BY bookOrder, chapter, verseNumber LIMIT 1 OFFSET :offset")
    suspend fun getVerseAtOffset(translationId: String, offset: Int): BibleVerseEntity?

    /** Build/rebuild the FTS4 token index for every word in the installed Bible corpus. */
    @RawQuery
    suspend fun rebuildSearchIndex(query: SupportSQLiteQuery): Int

    @Query("""
        SELECT COUNT(*) FROM bible_verse_search
        JOIN bible_verses AS v ON v.id = bible_verse_search.rowid
        WHERE bible_verse_search MATCH :matchQuery
          AND v.translationId = :translationId
          AND (:bookCode IS NULL OR v.bookCode = :bookCode)
    """)
    suspend fun countSearchVerses(
        matchQuery: String,
        translationId: String,
        bookCode: String? = null
    ): Int
}

@Database(
    entities = [
        SermonDraftEntity::class,
        SermonDraftSectionEntity::class,
        AudioRecordingEntity::class,
        BibleTranslationEntity::class,
        BibleVerseEntity::class,
        BibleVerseSearchEntity::class
    ],
    version = 5,
    exportSchema = true
)
abstract class QalDatabase : RoomDatabase() {
    abstract fun sermonDao(): SermonDao
    abstract fun audioRecordingDao(): AudioRecordingDao
    abstract fun bibleDao(): BibleDao

    companion object {
        @Volatile private var instance: QalDatabase? = null

        fun get(context: Context): QalDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                QalDatabase::class.java,
                "qal-studio.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build().also { instance = it }
        }

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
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
                db.execSQL("UPDATE bible_translations SET publisher = 'United Bible Societies', licenseName = 'Non-commercial use with required copyright statement', licenseUrl = 'https://ebible.org/amh/copyright.htm', sourceUrl = 'https://ebible.org/amh/copyright.htm', sourceArchive = 'https://ebible.org/Scriptures/amh_usfm.zip', printedEdition = '1962 G.C.', digitalRevision = '2003', corpusScope = 'New Testament only', copyrightNotice = 'The New Testament in the Amharic language of Ethiopia. copyright © 1962, 2003 United Bible Societies. Language: አማርኛ (Amharic). Amharic NT. Revised Amharic Bible in XML (2003). Printed version by United Bible Societies (C)1962. E-Text in transliterated ASCII format by Lapsley/Brooks Foundation 1994. Unicode UTF-8 transformation and XML-tagging by Dirk Röckmann 2003 (www.nt-text.net). With kind permission of the Bible Society of Ethiopia. Every non-commercial work using this data in any form must fully include this copyright statement!' WHERE id = 'AMH_1962_NT'")
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bible_verses ADD COLUMN verseEndNumber INTEGER")
            }
        }

        /** Rebuild the external-content FTS index for existing Bible records. */
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("INSERT INTO bible_verse_search(bible_verse_search) VALUES('rebuild')")
            }
        }

        /** Move existing free-form sermon outlines into a preserved, editable legacy section. */
        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS sermon_draft_sections (
                        draftId TEXT NOT NULL,
                        sectionKey TEXT NOT NULL,
                        title TEXT NOT NULL,
                        content TEXT NOT NULL,
                        origin TEXT NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        PRIMARY KEY(draftId, sectionKey),
                        FOREIGN KEY(draftId) REFERENCES sermon_drafts(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sermon_draft_sections_draftId ON sermon_draft_sections(draftId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sermon_draft_sections_draftId_sortOrder ON sermon_draft_sections(draftId, sortOrder)")
                db.execSQL("""
                    INSERT INTO sermon_draft_sections (draftId, sectionKey, title, content, origin, sortOrder, updatedAt)
                    SELECT id, 'LEGACY_OUTLINE', 'Previous sermon outline', outline, 'USER', 0, updatedAt
                    FROM sermon_drafts
                    WHERE TRIM(outline) != ''
                """.trimIndent())
            }
        }
    }
}