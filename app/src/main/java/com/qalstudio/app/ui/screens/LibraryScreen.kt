package com.qalstudio.app.ui.screens

import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.qalstudio.app.data.backup.KalBackupArchive
import com.qalstudio.app.data.local.AudioRecordingEntity
import com.qalstudio.app.data.local.BibleBookmarkEntity
import com.qalstudio.app.data.local.BibleHighlightEntity
import com.qalstudio.app.data.local.BibleStudyNoteEntity
import com.qalstudio.app.data.local.QalDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

private enum class BackupPasswordPurpose { EXPORT, RESTORE }

@Composable
fun LibraryScreen(english: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val database = remember { QalDatabase.get(context) }
    val audioDao = database.audioRecordingDao()
    val studyDao = database.bibleStudyDao()
    val recordings by audioDao.observeRecordings().collectAsState(initial = emptyList())
    val bookmarks by studyDao.observeBookmarks().collectAsState(initial = emptyList())
    val highlights by studyDao.observeHighlights().collectAsState(initial = emptyList())
    val notes by studyDao.observeNotes().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(0) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playingId by remember { mutableStateOf<String?>(null) }
    var deleteRecording by remember { mutableStateOf<AudioRecordingEntity?>(null) }
    var feedback by remember { mutableStateOf("") }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var passwordDialog by remember { mutableStateOf(false) }
    var passwordPurpose by remember { mutableStateOf(BackupPasswordPurpose.EXPORT) }
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var pendingPassphrase by remember { mutableStateOf("") }
    val backupArchive = remember(context, database) { KalBackupArchive(context, database) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri == null) pendingPassphrase = ""
        if (uri != null) scope.launch {
            runCatching {
                val password = pendingPassphrase.toCharArray()
                pendingPassphrase = ""
                try {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: error("Unable to open the selected backup destination.")
                    stream.use { backupArchive.export(it, password) }
                } finally { password.fill('\u0000') }
            }.onSuccess { result ->
                feedback = if (english) "Backup created: ${result.records} records and ${result.recordings} recordings."
                    else "ምትኬ ተፈጥሯል፤ ${result.records} መዝገቦች፣ ${result.recordings} ቅጂዎች።"
            }.onFailure { error ->
                feedback = error.message ?: if (english) "Backup failed." else "ምትኬ አልተሳካም።"
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            restoreUri = uri
            passwordPurpose = BackupPasswordPurpose.RESTORE
            passphrase = ""
            confirmPassphrase = ""
            passwordDialog = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            player?.release()
            player = null
        }
    }

    fun stopPlayback() {
        runCatching { player?.stop() }
        player?.release()
        player = null
        playingId = null
    }

    fun playRecording(recording: AudioRecordingEntity) {
        stopPlayback()
        val file = File(recording.filePath)
        if (!file.isFile || file.length() == 0L) {
            feedback = if (english) "Recording file is missing or empty." else "የቅጂ ፋይሉ የለም ወይም ባዶ ነው።"
            return
        }
        runCatching {
            MediaPlayer().also { mediaPlayer ->
                player = mediaPlayer
                playingId = recording.id
                mediaPlayer.setDataSource(file.absolutePath)
                mediaPlayer.setOnPreparedListener { it.start() }
                mediaPlayer.setOnCompletionListener {
                    it.release()
                    player = null
                    playingId = null
                }
                mediaPlayer.setOnErrorListener { failed, _, _ ->
                    failed.release()
                    player = null
                    playingId = null
                    feedback = if (english) "Unable to play this recording." else "ይህን ቅጂ ማጫወት አልተቻለም።"
                    true
                }
                mediaPlayer.prepareAsync()
            }
        }.onFailure {
            stopPlayback()
            feedback = if (english) "Unable to open this recording." else "ቅጂውን መክፈት አልተቻለም።"
        }
    }

    val tabs = if (english) listOf("Recordings", "Bookmarks", "Highlights", "Notes")
        else listOf("ቅጂዎች", "ዕልባቶች", "ማድመቂያዎች", "ማስታወሻዎች")

    Column(
        modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row {
            Icon(Icons.Default.LibraryBooks, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(10.dp))
            Text(if (english) "Your library" else "የእኔ ቤተ መጻሕፍት", style = MaterialTheme.typography.headlineSmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { passwordPurpose = BackupPasswordPurpose.EXPORT; passphrase = ""; confirmPassphrase = ""; passwordDialog = true }) {
                Text(if (english) "Back up" else "ምትኬ ፍጠር")
            }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/octet-stream", "application/x-kalbackup")) }) {
                Text(if (english) "Restore" else "ከምትኬ መልስ")
            }
        }
        Text(
            if (english) "Your recordings and Scripture study material stay private on this device."
            else "የድምፅ ቅጂዎችዎና የመጽሐፍ ቅዱስ ጥናት ሥራዎችዎ በዚህ መሣሪያ የግል ማከማቻ ውስጥ ይቀመጣሉ።",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, label ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(label, maxLines = 1) }
                )
            }
        }
        if (feedback.isNotBlank()) {
            Text(feedback, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
        }
        when (selectedTab) {
            0 -> {
                if (recordings.isEmpty()) {
                    EmptyLibraryState(english, if (english) "No recordings yet." else "ገና ቅጂ የለም።")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(recordings, key = { it.id }) { recording ->
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(recording.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${recording.durationMs / 1000}s · ${recording.recoveryState}",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            if (playingId == recording.id) stopPlayback() else playRecording(recording)
                                        }) {
                                            Text(if (playingId == recording.id) {
                                                if (english) "Stop" else "አቁም"
                                            } else {
                                                if (english) "Play" else "አጫውት"
                                            })
                                        }
                                        OutlinedButton(onClick = { deleteRecording = recording }) {
                                            Text(if (english) "Delete" else "ሰርዝ")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                if (bookmarks.isEmpty()) EmptyLibraryState(english, if (english) "No bookmarks yet. Save a verse from the Bible reader." else "ገና ዕልባት የለም። ከመጽሐፍ ቅዱስ አንባቢው ጥቅስ ያስቀምጡ።")
                else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(bookmarks, key = { it.id }) { bookmark ->
                        AnnotationCard(
                            title = bookmark.label,
                            reference = reference(bookmark.bookName, bookmark.chapter, bookmark.verseNumber, bookmark.verseEndNumber),
                            onDelete = { scope.launch(Dispatchers.IO) { studyDao.deleteBookmark(bookmark.id) } },
                            english = english
                        )
                    }
                }
            }
            2 -> {
                if (highlights.isEmpty()) EmptyLibraryState(english, if (english) "No highlighted verses yet." else "ገና የተደመቀ ጥቅስ የለም።")
                else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(highlights, key = { it.id }) { highlight ->
                        AnnotationCard(
                            title = if (english) "Yellow highlight" else "ቢጫ ማድመቂያ",
                            reference = reference(highlight.bookName, highlight.chapter, highlight.verseNumber, highlight.verseEndNumber),
                            onDelete = { scope.launch(Dispatchers.IO) { studyDao.deleteHighlight(highlight.id) } },
                            english = english
                        )
                    }
                }
            }
            else -> {
                if (notes.isEmpty()) EmptyLibraryState(english, if (english) "No study notes yet. Add a note from any verse in the Bible reader." else "ገና የጥናት ማስታወሻ የለም። በመጽሐፍ ቅዱስ አንባቢው ከማንኛውም ጥቅስ ላይ ማስታወሻ ያክሉ።")
                else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(notes, key = { it.id }) { note ->
                        NoteCard(
                            note = note,
                            onDelete = { scope.launch(Dispatchers.IO) { studyDao.deleteNote(note.id) } },
                            english = english
                        )
                    }
                }
            }
        }
    }

    if (passwordDialog) {
        AlertDialog(
            onDismissRequest = {
                passwordDialog = false
                passphrase = ""
                confirmPassphrase = ""
                if (passwordPurpose == BackupPasswordPurpose.RESTORE) restoreUri = null
            },
            title = { Text(if (english) {
                if (passwordPurpose == BackupPasswordPurpose.EXPORT) "Protect your backup" else "Unlock backup"
            } else {
                if (passwordPurpose == BackupPasswordPurpose.EXPORT) "ምትኬውን በይለፍ ቃል ጠብቅ" else "ምትኬውን ክፈት"
            }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (english) "Use at least 12 characters. This password is not stored by Kal Studio. If you lose it, the backup cannot be recovered."
                        else "ቢያንስ 12 ቁምፊዎችን ይጠቀሙ። ይህ ይለፍ ቃል በቃል ስቱዲዮ አይቀመጥም። ከጠፋ ምትኬውን መመለስ አይቻልም።")
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text(if (english) "Backup password" else "የምትኬ ይለፍ ቃል") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    if (passwordPurpose == BackupPasswordPurpose.EXPORT) {
                        OutlinedTextField(
                            value = confirmPassphrase,
                            onValueChange = { confirmPassphrase = it },
                            label = { Text(if (english) "Confirm password" else "ይለፍ ቃሉን ያረጋግጡ") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (passphrase.length < KalBackupArchive.MIN_PASSPHRASE_LENGTH) {
                        feedback = if (english) "Use at least 12 characters." else "ቢያንስ 12 ቁምፊዎችን ይጠቀሙ።"
                    } else if (passwordPurpose == BackupPasswordPurpose.EXPORT && passphrase != confirmPassphrase) {
                        feedback = if (english) "Passwords do not match." else "የይለፍ ቃሎቹ አይዛመዱም።"
                    } else {
                        pendingPassphrase = passphrase
                        passwordDialog = false
                        passphrase = ""
                        confirmPassphrase = ""
                        if (passwordPurpose == BackupPasswordPurpose.EXPORT) {
                            exportLauncher.launch("kal-studio-backup.kalbackup")
                        }
                    }
                }) { Text(if (english) "Continue" else "ቀጥል") }
            },
            dismissButton = {
                TextButton(onClick = {
                    passwordDialog = false
                    passphrase = ""
                    confirmPassphrase = ""
                    if (passwordPurpose == BackupPasswordPurpose.RESTORE) restoreUri = null
                }) { Text(if (english) "Cancel" else "ይቅር") }
            }
        )
    }

    val pendingRestore = restoreUri
    if (pendingRestore != null && !passwordDialog && pendingPassphrase.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { restoreUri = null; pendingPassphrase = "" },
            title = { Text(if (english) "Replace local data?" else "የአሁኑ ውሂብ ይተካ?") },
            text = { Text(if (english)
                "Restoring replaces sermons, Bible editions, study notes, bookmarks, highlights and recordings on this device."
                else "ከምትኬ መመለስ በዚህ መሣሪያ ያሉ ስብከቶችን፣ የመጽሐፍ ቅዱስ እትሞችን፣ ማስታወሻዎችን፣ ዕልባቶችን፣ ማድመቂያዎችንና ቅጂዎችን ይተካል።") },
            confirmButton = {
                TextButton(onClick = {
                    restoreUri = null
                    scope.launch {
                        runCatching {
                            val password = pendingPassphrase.toCharArray()
                            pendingPassphrase = ""
                            try {
                                val stream = context.contentResolver.openInputStream(pendingRestore)
                                    ?: error("Unable to read the selected backup.")
                                stream.use { backupArchive.restore(it, password) }
                            } finally { password.fill('\u0000') }
                        }.onSuccess { result ->
                            feedback = if (english) "Restore complete: ${result.records} records and ${result.recordings} recordings."
                                else "የምትኬ መመለስ ተጠናቋል፤ ${result.records} መዝገቦች፣ ${result.recordings} ቅጂዎች።"
                        }.onFailure { error ->
                            feedback = error.message ?: if (english) "Restore failed; existing data was not replaced." else "መመለስ አልተሳካም፤ ያለው ውሂብ አልተተካም።"
                        }
                    }
                }) { Text(if (english) "Replace and restore" else "ተካና መልስ") }
            },
            dismissButton = {
                TextButton(onClick = { restoreUri = null; pendingPassphrase = "" }) { Text(if (english) "Cancel" else "ይቅር") }
            }
        )
    }

    val pendingDelete = deleteRecording
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteRecording = null },
            title = { Text(if (english) "Delete recording?" else "ቅጂው ይሰረዝ?") },
            text = {
                Text(if (english) "This permanently deletes the audio file and its library entry from this device."
                    else "ይህ የድምፅ ፋይሉንና የቤተ መጻሕፍት መዝገቡን ከዚህ መሣሪያ በቋሚነት ይሰርዛል።")
            },
            confirmButton = {
                TextButton(onClick = {
                    if (playingId == pendingDelete.id) stopPlayback()
                    scope.launch(Dispatchers.IO) {
                        File(pendingDelete.filePath).delete()
                        audioDao.delete(pendingDelete.id)
                    }
                    deleteRecording = null
                    feedback = if (english) "Recording deleted." else "ቅጂው ተሰርዟል።"
                }) { Text(if (english) "Delete" else "ሰርዝ") }
            },
            dismissButton = {
                TextButton(onClick = { deleteRecording = null }) {
                    Text(if (english) "Cancel" else "ተወው")
                }
            }
        )
    }
}

@Composable
private fun EmptyLibraryState(english: Boolean, message: String) {
    Card(Modifier.fillMaxWidth()) {
        Text(message, Modifier.padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AnnotationCard(
    title: String,
    reference: String,
    onDelete: () -> Unit,
    english: Boolean
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(reference, color = MaterialTheme.colorScheme.secondary)
            TextButton(onClick = onDelete) { Text(if (english) "Remove" else "አስወግድ") }
        }
    }
}

@Composable
private fun NoteCard(
    note: BibleStudyNoteEntity,
    onDelete: () -> Unit,
    english: Boolean
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(note.title, style = MaterialTheme.typography.titleMedium)
            Text(reference(note.bookName, note.chapter, note.verseNumber, note.verseEndNumber), color = MaterialTheme.colorScheme.secondary)
            Text(note.content, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onDelete) { Text(if (english) "Delete note" else "ማስታወሻውን ሰርዝ") }
        }
    }
}

private fun reference(book: String, chapter: Int, start: Int, end: Int): String =
    "$book $chapter:$start" + if (end > start) "–$end" else ""
