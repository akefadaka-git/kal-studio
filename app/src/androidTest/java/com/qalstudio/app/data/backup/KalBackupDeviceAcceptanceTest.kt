package com.qalstudio.app.data.backup

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.qalstudio.app.data.local.*
import com.qalstudio.app.ui.screens.LibraryScreen
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(AndroidJUnit4::class)
class KalBackupDeviceAcceptanceTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @get:Rule
    val composeRule = createComposeRule()

    private fun database() = Room.inMemoryDatabaseBuilder(context, QalDatabase::class.java)
        .allowMainThreadQueries().build()

    private fun snapshot(audio: List<AudioRecordingEntity> = emptyList()) = KalBackupSnapshot(
        sermonDrafts = listOf(SermonDraftEntity("device-sermon", "Device recovery", "John 3:16", "Outline", 1L, 2L)),
        audioRecordings = audio,
        translations = listOf(BibleTranslationEntity(
            id = "DEVICE", displayName = "Device Bible", languageCode = "en", publisher = "Publisher",
            licenseName = "Terms", licenseUrl = "https://example.test", rightsVerified = true,
            importedAt = 1L, sourceUrl = "source", sourceArchive = "archive",
            sourceArchiveSha256 = "digest", printedEdition = "1962", digitalRevision = "2003",
            corpusScope = "New Testament only", copyrightNotice = "notice", rightsStatus = "VERIFIED"
        )),
        verses = listOf(BibleVerseEntity(
            id = 99L, translationId = "DEVICE", bookCode = "JHN", bookName = "John",
            bookOrder = 43, chapter = 3, verseNumber = 16, verseEndNumber = 16, text = "For God so loved"
        )),
        bookmarks = listOf(BibleBookmarkEntity(
            "device-bookmark", "DEVICE", "JHN", "John", 43, 3, 16, 16, "Promise", 3L
        )),
        highlights = listOf(BibleHighlightEntity(
            "device-highlight", "DEVICE", "JHN", "John", 43, 3, 16, 16, "yellow", 4L
        )),
        studyNotes = listOf(BibleStudyNoteEntity(
            "device-note", "DEVICE", "JHN", "John", 43, 3, 16, 16, "Grace", "Device note", 5L, 6L
        ))
    )

    @Test
    fun encryptedBackupRestoresAllDataAndPrivateAudioOnAndroidRuntime() = runBlocking {
        val db = database()
        val directory = File(context.filesDir, "recordings").apply { mkdirs() }
        val sourceAudio = File(directory, "device-source.m4a").apply { writeBytes(byteArrayOf(3, 1, 4, 1, 5, 9)) }
        val passphrase = "device-acceptance-passphrase".toCharArray()
        try {
            db.backupDao().replaceAll(snapshot(listOf(
                AudioRecordingEntity("device-audio", "Device audio", sourceAudio.absolutePath, 6000L, 7L)
            )))
            val archive = KalBackupArchive(context, db)
            val encrypted = ByteArrayOutputStream()
            archive.export(encrypted, passphrase)

            val current = snapshot().copy(
                sermonDrafts = listOf(SermonDraftEntity("current", "Current local data", "", "", 8L, 9L))
            )
            db.backupDao().replaceAll(current)
            val restored = archive.restore(ByteArrayInputStream(encrypted.toByteArray()), passphrase)

            assertEquals(7, restored.records)
            assertEquals(1, restored.recordings)
            assertEquals("Device recovery", db.sermonDao().getDraft("device-sermon")?.title)
            assertEquals("Device note", db.bibleStudyDao().getNote("device-note")?.content)
            assertEquals(1, db.bibleStudyDao().observeBookmarks().first().size)
            assertEquals(1, db.bibleStudyDao().observeHighlights().first().size)
            assertEquals(1, db.bibleDao().searchVerses("loved", "DEVICE").size)
            val restoredAudio = db.audioRecordingDao().observeRecordings().first().single()
            assertTrue(File(restoredAudio.filePath).readBytes().contentEquals(byteArrayOf(3, 1, 4, 1, 5, 9)))
            assertTrue(restoredAudio.filePath != sourceAudio.absolutePath)
        } finally {
            passphrase.fill('\\u0000')
            db.close()
            directory.listFiles()?.forEach { it.delete() }
        }
    }

    @Test
    fun libraryRequiresPasswordBeforeStartingExport() {
        composeRule.setContent {
            MaterialTheme { LibraryScreen(english = true) }
        }
        composeRule.onNodeWithText("Back up").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Protect your backup").assertIsDisplayed()
        composeRule.onNodeWithText("Backup password").assertIsDisplayed()
        composeRule.onNodeWithText("Confirm password").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").assertIsDisplayed()
    }
}
