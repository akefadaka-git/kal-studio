package com.qalstudio.app.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.qalstudio.app.data.local.AudioRecordingEntity
import com.qalstudio.app.data.local.QalDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class RecordingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recorder: MediaRecorder? = null
    private var output: File? = null
    private var startedAt = 0L
    private var id: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> begin()
            ACTION_STOP -> finishRecording()
        }
        return START_NOT_STICKY
    }

    private fun begin() {
        if (recorder != null) return
        publishState(RecordingState.STARTING)
        try {
            createChannel()
            startForeground(NOTIFICATION_ID, notification())
            val directory = File(filesDir, "recordings").apply { mkdirs() }
            id = UUID.randomUUID().toString()
            startedAt = System.currentTimeMillis()
            output = File(directory, "${id}.m4a")
            val instance = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder = instance
            instance.setAudioSource(MediaRecorder.AudioSource.MIC)
            instance.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            instance.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            instance.setAudioEncodingBitRate(128_000)
            instance.setAudioSamplingRate(44_100)
            instance.setOutputFile(output!!.absolutePath)
            instance.prepare()
            instance.start()
            publishState(RecordingState.RECORDING)
        } catch (error: Exception) {
            release()
            output?.delete()
            output = null
            id = null
            publishState(RecordingState.FAILED, error.message ?: error.javaClass.simpleName)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun finishRecording() {
        val active = recorder ?: return
        publishState(RecordingState.STOPPING)
        val duration = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
        try {
            active.stop()
            active.release()
            recorder = null
            val file = output
            val recordingId = id
            if (file != null && recordingId != null && file.exists() && file.length() > 0L) {
                scope.launch {
                    try {
                        val label = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date(startedAt))
                        QalDatabase.get(this@RecordingService).audioRecordingDao().insert(
                            AudioRecordingEntity(recordingId, "Recording $label", file.absolutePath, duration, startedAt)
                        )
                        publishState(RecordingState.STOPPED)
                    } catch (error: Exception) {
                        publishState(RecordingState.FAILED, "Recording saved to device but library update failed: ${error.message}")
                    } finally {
                        stopSelf()
                    }
                }
            } else {
                publishState(RecordingState.FAILED, "The recording file is empty.")
                stopSelf()
            }
        } catch (error: RuntimeException) {
            release()
            output?.delete()
            publishState(RecordingState.FAILED, error.message ?: "Unable to finalize recording.")
            stopSelf()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun release() {
        try { recorder?.release() } catch (_: Exception) { }
        recorder = null
    }

    private fun publishState(state: RecordingState, detail: String? = null) {
        currentState = state
        sendBroadcast(
            Intent(ACTION_STATUS)
                .setPackage(packageName)
                .putExtra(EXTRA_STATE, state.name)
                .putExtra(EXTRA_DETAIL, detail)
        )
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "QAL Studio recording", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("ቃል ስቱዲዮ")
            .setContentText("Recording audio")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()

    override fun onDestroy() {
        if (recorder != null) {
            try {
                recorder?.stop()
                val file = output
                val recordingId = id
                if (file != null && recordingId != null && file.exists() && file.length() > 0L) {
                    val duration = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
                    runBlocking(Dispatchers.IO) {
                        QalDatabase.get(this@RecordingService).audioRecordingDao().insert(
                            AudioRecordingEntity(recordingId, "Recovered recording", file.absolutePath, duration, startedAt, "recovered")
                        )
                    }
                    publishState(RecordingState.RECOVERED)
                } else {
                    publishState(RecordingState.FAILED, "Recording ended before a usable file was created.")
                }
            } catch (error: Exception) {
                output?.delete()
                publishState(RecordingState.FAILED, error.message ?: "Recording recovery failed.")
            }
            release()
        }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.qalstudio.app.audio.START"
        const val ACTION_STOP = "com.qalstudio.app.audio.STOP"
        const val ACTION_STATUS = "com.qalstudio.app.audio.STATUS"
        const val EXTRA_STATE = "recording_state"
        const val EXTRA_DETAIL = "recording_detail"
        private const val CHANNEL_ID = "qal_recording"
        private const val NOTIFICATION_ID = 4102

        @Volatile
        var currentState: RecordingState = RecordingState.IDLE
            internal set
    }
}
