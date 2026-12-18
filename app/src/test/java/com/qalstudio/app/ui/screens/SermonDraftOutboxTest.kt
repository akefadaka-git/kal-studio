package com.qalstudio.app.ui.screens

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.qalstudio.app.data.local.SermonDao
import com.qalstudio.app.data.local.SermonDraftEntity
import com.qalstudio.app.data.local.QalDatabase
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SermonDraftOutboxTest {
    private fun context(): Context =
        ApplicationProvider.getApplicationContext<Context>()

    private class MemorySermonDao(
        var stored: SermonDraftEntity? = null,
        private val rejectWrites: Boolean = false
    ) : SermonDao {
        override fun observeDrafts(): Flow<List<SermonDraftEntity>> = emptyFlow()
        override suspend fun getDraft(id: String): SermonDraftEntity? = stored?.takeIf { it.id == id }
        override suspend fun replaceDraft(draft: SermonDraftEntity) {
            if (!rejectWrites) stored = draft
        }
        override suspend fun saveIfNewer(draft: SermonDraftEntity) {
            val existing = getDraft(draft.id)
            if (!rejectWrites && (existing == null || draft.updatedAt > existing.updatedAt)) stored = draft
        }
        override suspend fun delete(id: String) {
            if (stored?.id == id) stored = null
        }
    }

    @Test
    fun enqueueIsNonBlockingAndAcknowledgesOnlyAfterRoomAndOutboxCommit() = runBlocking {
        val context = context()
        val id = "async-ack-${System.nanoTime()}"
        val draft = SermonDraftEntity(id, "Async", "John 1:1", "outline", 1L, 10L)
        var acknowledged: Boolean? = null

        assertTrue(SermonDraftWriter.enqueue(context, draft) { acknowledged = it })
        // The UI-facing call returns before the main-thread acknowledgement.
        assertNull(acknowledged)
        SermonDraftWriter.awaitIdle()
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(true, acknowledged)
        assertEquals(draft, QalDatabase.get(context).sermonDao().getDraft(id))
    }

    @Test
    fun outboxFsyncAndRoomWriteRunOnIoDispatcherAndAcknowledgeOnlyAfterExactPersistence() = runBlocking {
        val context = context()
        val draft = SermonDraftEntity("io-save", "Grace", "Ephesians 2:8", "outline", 1L, 10L)
        val dao = MemorySermonDao()

        val result = withContext(Dispatchers.IO) {
            SermonDraftWriter.processDraft(context, draft, dao)
        }

        assertTrue(result)
        assertEquals(draft, dao.stored)
        assertTrue(SermonDraftWriter.pendingOutbox(context).isEmpty())
    }

    @Test
    fun clockRollbackAndEqualTimestampAreAdvancedPastExistingRoomVersion() = runBlocking {
        val context = context()
        val existing = SermonDraftEntity("clock-rollback", "Old", "", "old", 1L, 5_000L)
        val incoming = existing.copy(title = "Latest edit", outline = "latest", updatedAt = 100L)
        val dao = MemorySermonDao(stored = existing)

        assertTrue(withContext(Dispatchers.IO) {
            SermonDraftWriter.processDraft(context, incoming, dao)
        })

        val saved = dao.stored!!
        assertEquals("Latest edit", saved.title)
        assertEquals(5_001L, saved.updatedAt)
        assertTrue(SermonDraftWriter.pendingOutbox(context).isEmpty())
    }

    @Test
    fun equalTimestampWithDifferentContentDoesNotLoseTheIncomingEdit() = runBlocking {
        val context = context()
        val existing = SermonDraftEntity("same-time", "Room copy", "", "room", 1L, 77L)
        val incoming = existing.copy(title = "User edit", outline = "new", updatedAt = 77L)
        val dao = MemorySermonDao(stored = existing)

        assertTrue(withContext(Dispatchers.IO) {
            SermonDraftWriter.processDraft(context, incoming, dao)
        })

        assertEquals("User edit", dao.stored?.title)
        assertEquals(78L, dao.stored?.updatedAt)
    }

    @Test
    fun failedOrSkippedRoomWriteRetainsTheDurableOutboxCopy() = runBlocking {
        val context = context()
        val existing = SermonDraftEntity("room-conflict", "Existing", "", "old", 1L, 500L)
        val incoming = existing.copy(title = "Pending edit", outline = "must survive", updatedAt = 100L)
        val dao = MemorySermonDao(stored = existing, rejectWrites = true)

        assertFalse(withContext(Dispatchers.IO) {
            SermonDraftWriter.processDraft(context, incoming, dao)
        })

        val pending = SermonDraftWriter.pendingOutbox(context)
        assertEquals(1, pending.size)
        assertEquals("Pending edit", pending.single().title)
        assertEquals(501L, pending.single().updatedAt)
    }

    @Test
    fun outboxRemovalRequiresTheExactSnapshotToRemainCurrent() {
        val context = context()
        val older = SermonDraftEntity("outbox-race", "Older", "", "old", 1L, 10L)
        val latest = older.copy(title = "Latest", outline = "latest", updatedAt = 11L)

        assertTrue(SermonDraftWriter.persistOutbox(context, older))
        assertTrue(SermonDraftWriter.persistOutbox(context, latest))

        assertFalse(SermonDraftWriter.removeOutboxIfUnchanged(context, older))
        assertEquals(listOf(latest), SermonDraftWriter.pendingOutbox(context))
        assertTrue(SermonDraftWriter.removeOutboxIfUnchanged(context, latest))
        assertTrue(SermonDraftWriter.pendingOutbox(context).isEmpty())
    }

    @Test
    fun corruptOutboxFileDoesNotHideValidRecoverySnapshots() {
        val context = context()
        val valid = SermonDraftEntity("valid-draft", "Valid", "", "body", 1L, 2L)
        assertTrue(SermonDraftWriter.persistOutbox(context, valid))
        val corrupt = File(context.filesDir, "sermon-draft-outbox/corrupt.json")
        corrupt.parentFile?.mkdirs()
        corrupt.writeText("{not-json")

        assertEquals(listOf(valid), SermonDraftWriter.pendingOutbox(context))
    }
}
