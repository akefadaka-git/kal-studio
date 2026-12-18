package com.qalstudio.app.ui.screens

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.qalstudio.app.data.local.SermonDraftEntity
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SermonDraftOutboxTest {
    @Test
    fun editIsDurableAndReadableBeforeDatabaseWorkerRuns() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val draft = SermonDraftEntity(
            id = "draft-crash-window",
            title = "Grace",
            passage = "Ephesians 2:8",
            outline = "Saved on each edit",
            createdAt = 100L,
            updatedAt = 200L
        )

        assertTrue(SermonDraftWriter.persistOutbox(context, draft))

        // No queue worker or Room write is involved in this assertion: the
        // synchronous fsynced file alone is sufficient to recover the latest edit.
        assertEquals(listOf(draft), SermonDraftWriter.pendingOutbox(context))
        assertTrue(File(context.filesDir, "sermon-draft-outbox/draft-crash-window.json").exists())
    }

    @Test
    fun atomicOutboxReplacementReturnsOnlyTheNewestSnapshot() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = SermonDraftEntity("same-draft", "First", "", "old", 1L, 10L)
        val latest = first.copy(title = "Latest", outline = "new text", updatedAt = 11L)

        assertTrue(SermonDraftWriter.persistOutbox(context, first))
        assertTrue(SermonDraftWriter.persistOutbox(context, latest))

        assertEquals(listOf(latest), SermonDraftWriter.pendingOutbox(context))
    }

    @Test
    fun processingOlderRoomWriteCannotDeleteNewerOutboxSnapshot() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val older = SermonDraftEntity(
            id = "same-draft-race",
            title = "Older title",
            passage = "Matthew 1:1",
            outline = "older body",
            createdAt = 1L,
            updatedAt = 10L
        )
        val newer = older.copy(
            title = "Newest title",
            outline = "newest body",
            updatedAt = 11L
        )

        assertTrue(SermonDraftWriter.persistOutbox(context, older))
        assertTrue(SermonDraftWriter.persistOutbox(context, newer))

        // Simulate the Room worker finishing its earlier write after a newer
        // edit has already atomically replaced the outbox file.
        assertFalse(SermonDraftWriter.removeOutboxIfUnchanged(context, older))
        assertEquals(listOf(newer), SermonDraftWriter.pendingOutbox(context))

        // The matching latest Room write may safely clear its own snapshot.
        assertTrue(SermonDraftWriter.removeOutboxIfUnchanged(context, newer))
        assertTrue(SermonDraftWriter.pendingOutbox(context).isEmpty())
    }

    @Test
    fun invalidOutboxFileIsIgnoredWithoutHidingValidDrafts() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val valid = SermonDraftEntity("valid-draft", "Valid", "", "body", 1L, 2L)
        assertTrue(SermonDraftWriter.persistOutbox(context, valid))
        val corrupt = File(context.filesDir, "sermon-draft-outbox/corrupt.json")
        corrupt.parentFile?.mkdirs()
        corrupt.writeText("{not-json")

        assertEquals(listOf(valid), SermonDraftWriter.pendingOutbox(context))
        assertFalse(SermonDraftWriter.pendingOutbox(context).any { it.id == "corrupt" })
    }
}
