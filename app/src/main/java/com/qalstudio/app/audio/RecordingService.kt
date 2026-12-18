package com.qalstudio.app.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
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
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Properties
import java.util.UUID

class RecordingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recorder: MediaRecorder? = null
    private var output: File? = null
    private var sidecar: File? = null
    private var startedAt = 0L
    private var id: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> begin()
            ACTION_STOP -> finishRecording(startId)
            else -> {
                // A killed recorder cannot resume its microphone stream. Recover its
                // durable partial file instead of pretending that recording resumed.
                recoverPending(applicationContext)
                stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }

    private fun begin() {
        if (recorder != null) return
        try {
            createChannel()
            startForeground(NOTIFICATION_ID, notification())
            val directory = File(filesDir, "recordings").apply { mkdirs() }
            id = UUID.randomUUID().toString()
            startedAt = System.currentTimeMillis()
            output = File(directory, "${id}.m4a")
            // Reserve this identity before creating the sidecar. A concurrent scan
            // can then distinguish this live recording from orphaned recordings.
            recoveryGate.recordingStarted(id!!)
            sidecar = File(directory, "${id}.meta").also { marker ->
                Properties().apply {
                    setProperty("id", id!!)
                    setProperty("startedAt", startedAt.toString())
                }.store(marker.outputStream(), "QAL Studio recording recovery metadata")
            }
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
            setRecordingState(true)
        } catch (_: Exception) {
            release()
            persistPartialAsRecovered()
            stopForeground(STOP_FOREGROUND_REMOVE)
            setRecordingState(false)
            stopSelf()
        }
    }

    private fun finishRecording(startId: Int) {
        val active = recorder
        if (active == null) {
            setRecordingState(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return
        }
        val duration = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
        try {
            active.stop()
            release()
            setRecordingState(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            val file = output
            val recordingId = id
            if (file != null && recordingId != null && file.exists() && file.length() > 0L) {
                val createdAt = startedAt
                scope.launch {
                    runCatching {
                        val label = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date(createdAt))
                        QalDatabase.get(applicationContext).audioRecordingDao().insert(
                            AudioRecordingEntity(recordingId, "Recording $label", file.absolutePath, duration, createdAt)
                        )
                        sidecar?.delete()
                    }.onFailure {
                        // Keep the sidecar so the next app launch can recover the file.
                    }
                    stopSelfResult(startId)
                }
            } else {
                sidecar?.delete()
                stopSelf(startId)
            }
        } catch (_: RuntimeException) {
            release()
            setRecordingState(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            persistPartialAsRecovered(startId)
        }
    }

    private fun persistPartialAsRecovered(startId: Int? = null) {
        val file = output
        val recordingId = id
        val createdAt = startedAt
        if (file == null || recordingId == null || !file.exists() || file.length() == 0L) {
            sidecar?.delete()
            startId?.let { stopSelfResult(it) } ?: stopSelf()
            return
        }
        val duration = (System.currentTimeMillis() - createdAt).coerceAtLeast(0L)
        scope.launch {
            runCatching {
                QalDatabase.get(applicationContext).audioRecordingDao().insert(
                    AudioRecordingEntity(recordingId, "Recovered recording", file.absolutePath, duration, createdAt, "recovered")
                )
                sidecar?.delete()
            }
            startId?.let { stopSelfResult(it) } ?: stopSelf()
        }
    }

    private fun release() {
        try { recorder?.release() } catch (_: Exception) { }
        recorder = null
    }

    private fun setRecordingState(active: Boolean) {
        if (!active) recoveryGate.recordingStopped()
        getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit().putBoolean(KEY_ACTIVE, active).apply()
        sendBroadcast(
            Intent(ACTION_STATE_CHANGED)
                .setPackage(packageName)
                .putExtra(EXTRA_ACTIVE, active)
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
        val active = recorder
        if (active != null) {
            try { active.stop() } catch (_: Exception) { }
            release()
            persistPartialAsRecovered()
        }
        setRecordingState(false)
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.qalstudio.app.audio.START"
        const val ACTION_STOP = "com.qalstudio.app.audio.STOP"
        const val ACTION_STATE_CHANGED = "com.qalstudio.app.audio.STATE_CHANGED"
        const val EXTRA_ACTIVE = "recording_active"
        private const val CHANNEL_ID = "qal_recording"
        private const val NOTIFICATION_ID = 4102
        private const val PREFERENCES = "qal_recording_state"
        private const val KEY_ACTIVE = "active"
        private val recoveryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val recoveryGate = RecordingRecoveryGate()

        fun recoverPending(context: Context) {
            val generation = recoveryGate.beginRecovery() ?: return
            val appContext = context.applicationContext
            recoveryScope.launch {
                try {
                    val directory = File(appContext.filesDir, "recordings")
                    directory.listFiles { file -> file.extension == "meta" }.orEmpty().forEach { marker ->
                        runCatching {
                            val properties = Properties().apply { marker.inputStream().use(::load) }
                            val recordingId = properties.getProperty("id") ?: marker.nameWithoutExtension
                            val createdAt = properties.getProperty("startedAt")?.toLongOrNull() ?: marker.lastModified()
                            if (recoveryGate.isCurrentRecording(recordingId)) return@runCatching
                            val audio = File(directory, "$recordingId.m4a")
                            if (audio.exists() && audio.length() > 0L) {
                                val duration = (System.currentTimeMillis() - createdAt).coerceAtLeast(0L)
                                QalDatabase.get(appContext).audioRecordingDao().insert(
                                    AudioRecordingEntity(recordingId, "Recovered recording", audio.absolutePath, duration, createdAt, "recovered")
                                )
                                marker.delete()
                            } else if (!audio.exists()) {
                                marker.delete()
                            }
                        }
                    }
                } finally {
                    // A newer recording session owns state if its generation changed
                    // while this scan was running. Never publish stale inactive state.
                    recoveryGate.finishRecovery(generation) {
                        appContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                            .edit().putBoolean(KEY_ACTIVE, false).apply()
                        appContext.sendBroadcast(
                            Intent(ACTION_STATE_CHANGED).setPackage(appContext.packageName).putExtra(EXTRA_ACTIVE, false)
                        )
                    }
                }
            }
        }
    }
}
