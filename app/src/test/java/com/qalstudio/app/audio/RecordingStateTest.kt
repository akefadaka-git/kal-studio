package com.qalstudio.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingStateTest {
    @Test
    fun onlyConfirmedRecordingCanBeReportedAsActive() {
        assertFalse(RecordingState.IDLE.canStop())
        assertFalse(RecordingState.STARTING == RecordingState.RECORDING)
        assertTrue(RecordingState.RECORDING.canStop())
        assertFalse(RecordingState.STOPPING.canStop())
    }

    @Test
    fun failedAndCompletedSessionsCanBeRetried() {
        assertTrue(RecordingState.FAILED.canStart())
        assertTrue(RecordingState.STOPPED.canStart())
        assertTrue(RecordingState.RECOVERED.canStart())
        assertFalse(RecordingState.RECORDING.canStart())
        assertFalse(RecordingState.STOPPING.canStart())
    }

    @Test
    fun unknownBroadcastStateFallsBackToIdle() {
        assertEquals(RecordingState.IDLE, RecordingState.fromWire(null))
        assertEquals(RecordingState.IDLE, RecordingState.fromWire("UNKNOWN"))
        assertEquals(RecordingState.RECORDING, RecordingState.fromWire("RECORDING"))
    }
}
