package com.qalstudio.app.ui.screens

import android.Manifest
import android.content.BroadcastReceiver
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.qalstudio.app.audio.RecordingService

@Composable
fun RecordingScreen(english: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var recording by remember {
        mutableStateOf(
            context.getSharedPreferences("qal_recording_state", android.content.Context.MODE_PRIVATE)
                .getBoolean("active", false)
        )
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: android.content.Context?, intent: Intent?) {
                if (intent?.action == RecordingService.ACTION_STATE_CHANGED) {
                    recording = intent.getBooleanExtra(RecordingService.EXTRA_ACTIVE, false)
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(RecordingService.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, RecordingService::class.java).setAction(RecordingService.ACTION_START)
            )
        }
    }
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row {
            Icon(Icons.Default.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(10.dp))
            Text(if (english) "Recording studio" else "የድምፅ ቅጂ ስቱዲዮ", style = MaterialTheme.typography.headlineSmall)
        }
        Text(if (english) "Record sermons locally in private app storage." else "ስብከቶችን በመተግበሪያው የግል ማከማቻ ውስጥ ቅዳ።", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (recording) {
                        if (english) "Recording is active" else "ቅጂ በመካሄድ ላይ ነው"
                    } else {
                        if (english) "Ready to record" else "ለመቅዳት ዝግጁ ነው"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                Row {
                    Button(enabled = !recording, onClick = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            ContextCompat.startForegroundService(
                                context,
                                Intent(context, RecordingService::class.java).setAction(RecordingService.ACTION_START)
                            )
                        } else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }) { Text(if (english) "Start recording" else "ቅጂ ጀምር") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(enabled = recording, onClick = {
                        context.startService(Intent(context, RecordingService::class.java).setAction(RecordingService.ACTION_STOP))
                    }) { Text(if (english) "Stop" else "አቁም") }
                }
            }
        }
        Text(if (english) "Keep Kal Studio visible when starting a recording. Android requires microphone permission and a foreground microphone service." else "ቅጂ ሲጀምር ቃል ስቱዲዮን ክፍት አድርግ። Android የማይክሮፎን ፈቃድና foreground service ይፈልጋል።", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
