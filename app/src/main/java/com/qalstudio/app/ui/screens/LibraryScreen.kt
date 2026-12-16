package com.qalstudio.app.ui.screens

import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.qalstudio.app.data.local.QalDatabase
import java.io.File

@Composable
fun LibraryScreen(english: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dao = remember { QalDatabase.get(context).audioRecordingDao() }
    val recordings by dao.observeRecordings().collectAsState(initial = emptyList())
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playingId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { player?.release(); player = null }
    }

    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row {
            Icon(Icons.Default.LibraryBooks, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(10.dp))
            Text(if (english) "Your library" else "የእኔ ቤተ መጻሕፍት", style = MaterialTheme.typography.headlineSmall)
        }
        Text(if (english) "Sermon recordings are private to this device." else "የስብከት ቅጂዎች በዚህ መሣሪያ የግል ማከማቻ ውስጥ ይቀመጣሉ።", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (recordings.isEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Text(if (english) "No recordings yet." else "ገና ቅጂ የለም።", Modifier.padding(18.dp))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(recordings, key = { it.id }) { recording ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(recording.title, style = MaterialTheme.typography.titleMedium)
                            Text("${recording.durationMs / 1000}s · ${recording.recoveryState}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = {
                                if (playingId == recording.id) {
                                    player?.stop()
                                    player?.release()
                                    player = null
                                    playingId = null
                                } else {
                                    player?.release()
                                    val file = File(recording.filePath)
                                    if (file.exists()) {
                                        player = MediaPlayer().apply {
                                            setDataSource(file.absolutePath)
                                            setOnCompletionListener {
                                                it.release()
                                                player = null
                                                playingId = null
                                            }
                                            prepare()
                                            start()
                                        }
                                        playingId = recording.id
                                    }
                                }
                            }) {
                                Text(if (playingId == recording.id) {
                                    if (english) "Stop playback" else "ማጫወት አቁም"
                                } else {
                                    if (english) "Play recording" else "ቅጂውን አጫውት"
                                })
                            }
                        }
                    }
                }
            }
        }
    }
}