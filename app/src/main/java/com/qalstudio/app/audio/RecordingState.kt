package com.qalstudio.app.audio

enum class RecordingState {
    IDLE,
    STARTING,
    RECORDING,
    STOPPING,
    STOPPED,
    FAILED,
    RECOVERED;

    fun canStart(): Boolean = this in setOf(IDLE, STOPPED, FAILED, RECOVERED)

    fun canStop(): Boolean = this == STARTING || this == RECORDING

    companion object {
        fun fromWire(value: String?): RecordingState =
            entries.firstOrNull { it.name == value } ?: IDLE
    }
}
