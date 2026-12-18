package com.qalstudio.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

/**
 * A consistent, transaction-scoped logical snapshot of every user-owned Room table.
 * The FTS index is intentionally excluded: Room's content-sync triggers rebuild it
 * as verses are restored.
 */
data class KalBackupSnapshot(
    val sermonDrafts: List<SermonDraftEntity>,
    val audioRecordings: List<AudioRecordingEntity>,
    val translations: List<BibleTranslationEntity>,
    val verses: List<BibleVerseEntity>,
    val bookmarks: List<BibleBookmarkEntity>,
    val highlights: List<BibleHighlightEntity>,
    val studyNotes: List<BibleStudyNoteEntity>
)

@Dao
abstract class BackupDao {
    @Query("SELECT * FROM sermon_drafts ORDER BY id")
    protected abstract suspend fun readSermonDrafts(): List<SermonDraftEntity>

    @Query("SELECT * FROM audio_recordings ORDER BY id")
    protected abstract suspend fun readAudioRecordings(): List<AudioRecordingEntity>

    @Query("SELECT * FROM bible_translations ORDER BY id")
    protected abstract suspend fun readTranslations(): List<BibleTranslationEntity>

    @Query("SELECT * FROM bible_verses ORDER BY id")
    protected abstract suspend fun readVerses(): List<BibleVerseEntity>

    @Query("SELECT * FROM bible_bookmarks ORDER BY id")
    protected abstract suspend fun readBookmarks(): List<BibleBookmarkEntity>

    @Query("SELECT * FROM bible_highlights ORDER BY id")
    protected abstract suspend fun readHighlights(): List<BibleHighlightEntity>

    @Query("SELECT * FROM bible_study_notes ORDER BY id")
    protected abstract suspend fun readStudyNotes(): List<BibleStudyNoteEntity>

    @Query("DELETE FROM sermon_drafts")
    protected abstract suspend fun clearSermonDrafts()

    @Query("DELETE FROM audio_recordings")
    protected abstract suspend fun clearAudioRecordings()

    @Query("DELETE FROM bible_study_notes")
    protected abstract suspend fun clearStudyNotes()

    @Query("DELETE FROM bible_highlights")
    protected abstract suspend fun clearHighlights()

    @Query("DELETE FROM bible_bookmarks")
    protected abstract suspend fun clearBookmarks()

    @Query("DELETE FROM bible_verses")
    protected abstract suspend fun clearVerses()

    @Query("DELETE FROM bible_translations")
    protected abstract suspend fun clearTranslations()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertSermonDrafts(items: List<SermonDraftEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertAudioRecordings(items: List<AudioRecordingEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertTranslations(items: List<BibleTranslationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertVerses(items: List<BibleVerseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertBookmarks(items: List<BibleBookmarkEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertHighlights(items: List<BibleHighlightEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertStudyNotes(items: List<BibleStudyNoteEntity>)

    @Transaction
    open suspend fun createSnapshot(): KalBackupSnapshot = KalBackupSnapshot(
        sermonDrafts = readSermonDrafts(),
        audioRecordings = readAudioRecordings(),
        translations = readTranslations(),
        verses = readVerses(),
        bookmarks = readBookmarks(),
        highlights = readHighlights(),
        studyNotes = readStudyNotes()
    )

    /** Replaces all user and Bible rows atomically; FTS is repopulated by Room triggers. */
    @Transaction
    open suspend fun replaceAll(snapshot: KalBackupSnapshot) {
        clearStudyNotes()
        clearHighlights()
        clearBookmarks()
        clearAudioRecordings()
        clearSermonDrafts()
        clearVerses()
        clearTranslations()
        insertTranslations(snapshot.translations)
        insertVerses(snapshot.verses)
        insertSermonDrafts(snapshot.sermonDrafts)
        insertAudioRecordings(snapshot.audioRecordings)
        insertBookmarks(snapshot.bookmarks)
        insertHighlights(snapshot.highlights)
        insertStudyNotes(snapshot.studyNotes)
    }
}
