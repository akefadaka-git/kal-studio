package com.qalstudio.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingRecoveryGateTest {
    @Test
    fun concurrentRecoveryRequestsShareOneScan() {
        val gate = RecordingRecoveryGate()
        val first = gate.beginRecovery()
        assertEquals(0L, first)
        assertNull(gate.beginRecovery())
        assertTrue(gate.finishRecovery(first!!))
        assertEquals(0L, gate.beginRecovery())
    }

    @Test
    fun recoveryCanBeRetriedAfterPreviousScanFinishes() {
        val gate = RecordingRecoveryGate()
        val first = gate.beginRecovery()!!
        assertTrue(gate.finishRecovery(first))
        val second = gate.beginRecovery()
        assertEquals(0L, second)
        assertTrue(gate.finishRecovery(second!!))
    }

    @Test
    fun recordingStartedDuringRecoveryPreventsStaleInactivePublication() {
        val gate = RecordingRecoveryGate()
        val scan = gate.beginRecovery()!!
        gate.recordingStarted("recording-1")
        assertFalse(gate.finishRecovery(scan))
        assertTrue(gate.isRecordingActive())
    }

    @Test
    fun scanCannotClearStateAfterRecordingStoppedAndRestarted() {
        val gate = RecordingRecoveryGate()
        val scan = gate.beginRecovery()!!
        gate.recordingStarted("recording-2")
        gate.recordingStopped()
        gate.recordingStarted("recording-3")
        assertFalse(gate.finishRecovery(scan))
        assertTrue(gate.isRecordingActive())
    }

    @Test
    fun staleScanDoesNotPublishInactiveState() {
        val gate = RecordingRecoveryGate()
        val scan = gate.beginRecovery()!!
        gate.recordingStarted("recording-4")
        var published = false
        assertFalse(gate.finishRecovery(scan) { published = true })
        assertFalse(published)
    }

    @Test
    fun inactivePublicationCompletesBeforeAConcurrentStartCanWin() {
        val gate = RecordingRecoveryGate()
        val scan = gate.beginRecovery()!!
        var published = false
        assertTrue(gate.finishRecovery(scan) { published = true })
        assertTrue(published)
        gate.recordingStarted("recording-5")
        assertTrue(gate.isRecordingActive())
    }

    @Test
    fun recoveryCanIdentifyAndSkipTheLiveRecordingSidecar() {
        val gate = RecordingRecoveryGate()
        gate.recordingStarted("live-id")
        assertTrue(gate.isCurrentRecording("live-id"))
        assertFalse(gate.isCurrentRecording("orphan-id"))
        gate.recordingStopped()
        assertFalse(gate.isCurrentRecording("live-id"))
    }

    @Test
    fun aNewScanCanRunAfterRecordingLifecycleChanges() {
        val gate = RecordingRecoveryGate()
        val stale = gate.beginRecovery()!!
        gate.recordingStarted("recording-6")
        assertFalse(gate.finishRecovery(stale))
        gate.recordingStopped()
        val retry = gate.beginRecovery()
        assertEquals(2L, retry)
        assertTrue(gate.finishRecovery(retry!!))
        assertFalse(gate.isRecordingActive())
    }
}
