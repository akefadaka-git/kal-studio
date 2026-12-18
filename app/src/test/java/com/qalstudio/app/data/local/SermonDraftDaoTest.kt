package com.qalstudio.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SermonDraftDaoTest {
    @Test
    fun replayingOlderOutboxDraftCannotOverwriteNewerSavedDraft() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, QalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.sermonDao()
            dao.saveIfNewer(SermonDraftEntity("draft-1", "Newest", "John 3", "New outline", 10L, 30L))
            dao.saveIfNewer(SermonDraftEntity("draft-1", "Stale replay", "John 1", "Old outline", 10L, 20L))
            val actual = dao.observeDrafts().first().single()
            assertEquals("Newest", actual.title)
            assertEquals("New outline", actual.outline)
            assertEquals(30L, actual.updatedAt)
        } finally {
            db.close()
        }
    }

    @Test
    fun equalTimestampOutboxReplayCannotReplaceCurrentDraft() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, QalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.sermonDao()
            dao.saveIfNewer(SermonDraftEntity("draft-2", "Current", "John 3", "Current outline", 10L, 30L))
            dao.saveIfNewer(SermonDraftEntity("draft-2", "Equal-time stale", "John 1", "Stale outline", 10L, 30L))
            val actual = dao.observeDrafts().first().single()
            assertEquals("Current", actual.title)
            assertEquals("Current outline", actual.outline)
        } finally {
            db.close()
        }
    }
}
