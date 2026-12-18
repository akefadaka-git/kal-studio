package com.qalstudio.app.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.qalstudio.app.data.local.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class KalBackupArchiveTest {
    private companion object { const val TEST_PASSPHRASE = "kal-studio-test-passphrase" }
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun database() = Room.inMemoryDatabaseBuilder(context, QalDatabase::class.java)
        .allowMainThreadQueries().build()

    private fun snapshot(audio: List<AudioRecordingEntity> = emptyList()) = KalBackupSnapshot(
        sermonDrafts = listOf(SermonDraftEntity("sermon-1", "Grace", "John 3:16", "I. Love", 10L, 20L)),
        audioRecordings = audio,
        translations = listOf(BibleTranslationEntity(
            id = "TEST", displayName = "Test Bible", languageCode = "en", publisher = "Publisher",
            licenseName = "Test terms", licenseUrl = "https://example.test", rightsVerified = true,
            importedAt = 1L, sourceUrl = "source", sourceArchive = "archive",
            sourceArchiveSha256 = "abc", printedEdition = "1", digitalRevision = "2",
            corpusScope = "New Testament only", copyrightNotice = "notice", rightsStatus = "VERIFIED"
        )),
        verses = listOf(BibleVerseEntity(
            id = 1L, translationId = "TEST", bookCode = "JHN", bookName = "John",
            bookOrder = 43, chapter = 3, verseNumber = 16, verseEndNumber = 16, text = "God so loved the world"
        )),
        bookmarks = listOf(BibleBookmarkEntity(
            "bookmark-1", "TEST", "JHN", "John", 43, 3, 16, 16, "Promise", 30L
        )),
        highlights = listOf(BibleHighlightEntity(
            "highlight-1", "TEST", "JHN", "John", 43, 3, 16, 16, "yellow", 31L
        )),
        studyNotes = listOf(BibleStudyNoteEntity(
            "note-1", "TEST", "JHN", "John", 43, 3, 16, 16,
            "Grace", "A study note", 32L, 33L
        ))
    )

    @Test
    fun exportAndRestoreRoundTripAllRowsAndPrivateRecordingBytes() = runBlocking {
        val db = database()
        val recordingDirectory = File(context.filesDir, "recordings").apply { mkdirs() }
        val audio = File(recordingDirectory, "recording-1.m4a").apply { writeBytes(byteArrayOf(1, 2, 3, 4, 5)) }
        try {
            db.backupDao().replaceAll(snapshot(listOf(
                AudioRecordingEntity("recording-1", "Sermon audio", audio.absolutePath, 5000L, 40L)
            )))
            val output = ByteArrayOutputStream()
            val archive = KalBackupArchive(context, db)
            val exported = archive.export(output, TEST_PASSPHRASE.toCharArray())
            assertEquals(7, exported.records)
            assertEquals(1, exported.recordings)

            db.backupDao().replaceAll(KalBackupSnapshot(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()))
            val restored = archive.restore(ByteArrayInputStream(output.toByteArray()), TEST_PASSPHRASE.toCharArray())
            assertEquals(7, restored.records)
            assertEquals(1, restored.recordings)
            assertEquals("Grace", db.sermonDao().getDraft("sermon-1")?.title)
            assertEquals("A study note", db.bibleStudyDao().getNote("note-1")?.content)
            assertEquals(1, db.bibleStudyDao().observeBookmarks().first().size)
            assertEquals(1, db.bibleStudyDao().observeHighlights().first().size)
            assertEquals(1, db.bibleDao().searchVerses("loved", "TEST").size)
            val restoredAudio = db.audioRecordingDao().observeRecordings().first().single()
            assertTrue(File(restoredAudio.filePath).readBytes().contentEquals(byteArrayOf(1, 2, 3, 4, 5)))
            assertFalse(restoredAudio.filePath == audio.absolutePath)
        } finally {
            db.close()
            recordingDirectory.listFiles()?.forEach { it.delete() }
        }
    }


    @Test
    fun wrongPasswordAndModifiedCiphertextNeverReplaceExistingRows() = runBlocking {
        val db = database()
        val recordingDirectory = File(context.filesDir, "recordings").apply { mkdirs() }
        val audio = File(recordingDirectory, "recording-2.m4a").apply { writeBytes(byteArrayOf(9, 8, 7)) }
        try {
            db.backupDao().replaceAll(snapshot(listOf(
                AudioRecordingEntity("recording-2", "Existing audio", audio.absolutePath, 3000L, 50L)
            )))
            val archive = KalBackupArchive(context, db)
            val bytes = ByteArrayOutputStream().also {
                archive.export(it, TEST_PASSPHRASE.toCharArray())
            }.toByteArray()
            assertFalse(bytes.take(4).toByteArray().contentEquals(byteArrayOf(0x50, 0x4b, 0x03, 0x04)))

            val wrongPassword = runCatching {
                archive.restore(ByteArrayInputStream(bytes), "incorrect-password".toCharArray())
            }
            assertTrue(wrongPassword.isFailure)
            assertEquals("Grace", db.sermonDao().getDraft("sermon-1")?.title)
            assertEquals("Existing audio", db.audioRecordingDao().observeRecordings().first().single().title)

            val corrupted = bytes.copyOf().apply { this[this.lastIndex] = (this.last().toInt() xor 0x01).toByte() }
            val tampered = runCatching {
                archive.restore(ByteArrayInputStream(corrupted), TEST_PASSPHRASE.toCharArray())
            }
            assertTrue(tampered.isFailure)
            assertEquals("Grace", db.sermonDao().getDraft("sermon-1")?.title)
            assertEquals("Existing audio", db.audioRecordingDao().observeRecordings().first().single().title)
        } finally {
            db.close()
            recordingDirectory.listFiles()?.forEach { it.delete() }
        }
    }

    @Test
    fun invalidArchiveDoesNotReplaceExistingRows() = runBlocking {
        val db = database()
        try {
            db.backupDao().replaceAll(snapshot())
            val archive = KalBackupArchive(context, db)
            val failure = runCatching { archive.restore(ByteArrayInputStream("not a zip archive".toByteArray()), TEST_PASSPHRASE.toCharArray()) }
            assertTrue(failure.isFailure)
            assertEquals("Grace", db.sermonDao().getDraft("sermon-1")?.title)
            assertEquals(1, db.bibleStudyDao().observeNotes().first().size)
        } finally {
            db.close()
        }
    }
}
