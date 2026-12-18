package com.qalstudio.app.audio

/**
 * Serializes recovery scans and prevents a stale scan from overwriting a newer
 * recording session's active state.
 */
internal class RecordingRecoveryGate {
    private var scanInFlight = false
    private var recordingActive = false
    private var generation = 0L

    @Synchronized
    fun beginRecovery(): Long? {
        if (scanInFlight) return null
        scanInFlight = true
        return generation
    }

    @Synchronized
    fun recordingStarted() {
        generation += 1
        recordingActive = true
    }

    @Synchronized
    fun recordingStopped() {
        generation += 1
        recordingActive = false
    }

    /** Returns true only when this scan may safely publish an inactive state. */
    @Synchronized
    fun finishRecovery(token: Long): Boolean = finishRecovery(token) {}

    /**
     * Publishes inactive state while holding the same monitor used by
     * recordingStarted(), so a new recording cannot be overwritten afterward.
     */
    @Synchronized
    fun finishRecovery(token: Long, publishInactive: () -> Unit): Boolean {
        scanInFlight = false
        if (token != generation || recordingActive) return false
        publishInactive()
        return true
    }

    @Synchronized
    fun isRecordingActive(): Boolean = recordingActive
}
