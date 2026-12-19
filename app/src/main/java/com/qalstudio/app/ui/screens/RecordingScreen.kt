package com.qalstudio.app.ui.screens

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.qalstudio.app.audio.RecordingService
import com.qalstudio.app.audio.RecordingState

@Composable
fun RecordingScreen(english: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var state by rememberSaveable { mutableStateOf(RecordingService.currentState) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                state = RecordingState.fromWire(intent?.getStringExtra(RecordingService.EXTRA_STATE))
                detail = intent?.getStringExtra(RecordingService.EXTRA_DETAIL)
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(RecordingService.ACTION_STATUS),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        state = RecordingService.currentState
        onDispose { context.unregisterReceiver(receiver) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording(context) { state = it } else {
            RecordingService.currentState = RecordingState.FAILED
            state = RecordingState.FAILED
            detail = if (english) "Microphone permission was denied." else "የማይክሮፎን ፈቃድ ተከልክሏል።"
        }
    }

    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row {
            Icon(Icons.Default.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(10.dp))
            Text(if (english) "Recording studio" else "የድምፅ ቅጂ ስቱዲዮ", style = MaterialTheme.typography.headlineSmall)
        }
        Text(
            if (english) "Record sermons locally in private app storage." else "ስብከቶችን በመተግበሪያው የግል ማከማቻ ውስጥ ቅዳ።",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    when (state) {
                        RecordingState.STARTING -> if (english) "Starting recorder…" else "ቅጂ በመጀመር ላይ…"
                        RecordingState.RECORDING -> if (english) "Recording is active" else "ቅጂ በመካሄድ ላይ ነው"
                        RecordingState.STOPPING -> if (english) "Saving recording…" else "ቅጂው በማስቀመጥ ላይ ነው…"
                        RecordingState.STOPPED -> if (english) "Recording saved" else "ቅጂው ተቀምጧል"
                        RecordingState.RECOVERED -> if (english) "Recording recovered" else "ቅጂው ተመልሷል"
                        RecordingState.FAILED -> if (english) "Recording unavailable" else "ቅጂ ማድረግ አልተቻለም"
                        RecordingState.IDLE -> if (english) "Ready to record" else "ለመቅዳት ዝግጁ ነው"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                Row {
                    Button(
                        enabled = state.canStart(),
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (granted) startRecording(context) { state = it }
                            else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    ) { Text(if (english) "Start recording" else "ቅጂ ጀምር") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        enabled = state.canStop(),
                        onClick = {
                            state = RecordingState.STOPPING
                            context.startService(Intent(context, RecordingService::class.java).setAction(RecordingService.ACTION_STOP))
                        }
                    ) { Text(if (english) "Stop" else "አቁም") }
                }
            }
        }
        if (!detail.isNullOrBlank()) {
            Text(detail!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Text(
            if (english) "Keep QAL Studio visible when starting a recording. Android requires microphone permission and a foreground microphone service." else "ቅጂ ሲጀምር ቃል ስቱዲዮን ክፍት አድርግ። Android የማይክሮፎን ፈቃድና foreground service ይፈልጋል።",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun startRecording(context: Context, onState: (RecordingState) -> Unit) {
    onState(RecordingState.STARTING)
    try {
        ContextCompat.startForegroundService(
            context,
            Intent(context, RecordingService::class.java).setAction(RecordingService.ACTION_START)
        )
    } catch (error: Exception) {
        RecordingService.currentState = RecordingState.FAILED
        onState(RecordingState.FAILED)
    }
}
