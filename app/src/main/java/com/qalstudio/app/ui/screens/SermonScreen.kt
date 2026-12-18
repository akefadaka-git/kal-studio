package com.qalstudio.app.ui.screens

import android.content.Context
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.qalstudio.app.data.local.QalDatabase
import com.qalstudio.app.data.local.SermonDraftEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

@Composable
fun SermonScreen(english: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val dao = remember { QalDatabase.get(context).sermonDao() }
    val drafts by dao.observeDrafts().collectAsState(initial = emptyList())
    var draftId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var title by remember { mutableStateOf("") }
    var passage by remember { mutableStateOf("") }
    var outline by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }

    val currentDraft = rememberUpdatedState(
        if (title.isNotBlank()) {
            val now = System.currentTimeMillis()
            SermonDraftEntity(
                id = draftId,
                title = title.trim(),
                passage = passage.trim(),
                outline = outline,
                createdAt = drafts.firstOrNull { it.id == draftId }?.createdAt ?: now,
                updatedAt = now
            )
        } else null
    )

    fun queueSave() {
        val draft = currentDraft.value
        if (draft == null) {
            status = if (english) "Add a title first." else "እባክህ ርዕስ አስገባ።"
        } else {
            SermonDraftWriter.enqueue(context, draft)
            status = if (english) "Save queued on this device." else "በዚህ መሣሪያ ላይ ለማስቀመጥ ተልኳል።"
        }
    }

    LaunchedEffect(title, passage, outline, draftId) {
        if (title.isNotBlank()) {
            delay(900)
            currentDraft.value?.let { SermonDraftWriter.enqueue(context, it) }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            currentDraft.value?.let { SermonDraftWriter.enqueue(context, it) }
        }
    }

    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row {
            Icon(Icons.Default.AutoStories, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(10.dp))
            Text(if (english) "Sermon studio" else "የስብከት ስቱዲዮ", style = MaterialTheme.typography.headlineSmall)
        }
        Text(if (english) "Drafts save automatically on this device." else "ረቂቆች በዚህ መሣሪያ ላይ በራስ-ሰር ይቀመጣሉ።", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text(if (english) "Sermon title" else "የስብከት ርዕስ") }, singleLine = true)
        OutlinedTextField(passage, { passage = it }, Modifier.fillMaxWidth(), label = { Text(if (english) "Main Bible passage" else "ዋና የመጽሐፍ ቅዱስ ክፍል") }, singleLine = true)
        OutlinedTextField(outline, { outline = it }, Modifier.fillMaxWidth(), label = { Text(if (english) "Notes and outline" else "ማስታወሻና የስብከት አወቃቀር") }, minLines = 4)
        Row {
            Button(onClick = { queueSave() }) { Text(if (english) "Save now" else "አሁን አስቀምጥ") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                queueSave()
                draftId = UUID.randomUUID().toString()
                title = ""
                passage = ""
                outline = ""
                status = ""
            }) { Text(if (english) "New" else "አዲስ") }
        }
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.secondary)
        Text(if (english) "SAVED DRAFTS" else "የተቀመጡ ረቂቆች", style = MaterialTheme.typography.labelLarge)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(drafts, key = { it.id }) { draft ->
                Card(
                    Modifier.fillMaxWidth().clickable {
                        queueSave()
                        draftId = draft.id
                        title = draft.title
                        passage = draft.passage
                        outline = draft.outline
                        status = ""
                    }
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(draft.title, style = MaterialTheme.typography.titleMedium)
                        Text(draft.passage, color = MaterialTheme.colorScheme.secondary)
                        Text(draft.outline, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

internal object SermonDraftWriter {
    private const val OUTBOX = "qal_sermon_draft_outbox"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = Channel<Pair<Context, SermonDraftEntity>>(Channel.UNLIMITED)
    @Volatile private var initialized = false
    private val lastEnqueuedAt = mutableMapOf<String, Long>()

    init {
        scope.launch {
            for ((context, draft) in queue) {
                persistBeforeDatabaseWrite(context, draft)
            }
        }
    }

    @Synchronized
    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        val appContext = context.applicationContext
        scope.launch(Dispatchers.IO) {
            val pending = appContext.getSharedPreferences(OUTBOX, Context.MODE_PRIVATE).all.values
                .filterIsInstance<String>()
                .mapNotNull { encoded -> runCatching { decode(encoded) }.getOrNull() }
            pending.forEach { queue.send(appContext to it) }
        }
    }

    fun enqueue(context: Context, draft: SermonDraftEntity) {
        val monotonicDraft = synchronized(lastEnqueuedAt) {
            val nextTimestamp = maxOf(draft.updatedAt, (lastEnqueuedAt[draft.id] ?: Long.MIN_VALUE) + 1L)
            lastEnqueuedAt[draft.id] = nextTimestamp
            draft.copy(updatedAt = nextTimestamp)
        }
        queue.trySend(context.applicationContext to monotonicDraft)
    }

    private suspend fun persistBeforeDatabaseWrite(context: Context, draft: SermonDraftEntity) {
        val preferences = context.getSharedPreferences(OUTBOX, Context.MODE_PRIVATE)
        val encoded = encode(draft)
        // Commit the outbox record on the IO worker before touching Room. If the
        // process dies after this commit, initialize() replays it on next launch.
        if (!preferences.edit().putString(draft.id, encoded).commit()) {
            android.util.Log.e("QAL_SERMON", "Could not persist pending sermon draft ${draft.id}")
            return
        }
        try {
            QalDatabase.get(context).sermonDao().saveIfNewer(
                draft.id, draft.title, draft.passage, draft.outline, draft.createdAt, draft.updatedAt
            )
            if (!preferences.edit().remove(draft.id).commit()) {
                android.util.Log.w("QAL_SERMON", "Draft saved; stale outbox entry will be replayed: ${draft.id}")
            }
        } catch (error: Exception) {
            // Keep the durable outbox entry for retry during the next app launch.
            android.util.Log.e("QAL_SERMON", "Draft remains in durable outbox: ${draft.id}", error)
        }
    }

    private fun encode(draft: SermonDraftEntity): String = JSONObject()
        .put("id", draft.id)
        .put("title", draft.title)
        .put("passage", draft.passage)
        .put("outline", draft.outline)
        .put("createdAt", draft.createdAt)
        .put("updatedAt", draft.updatedAt)
        .toString()

    private fun decode(encoded: String): SermonDraftEntity {
        val json = JSONObject(encoded)
        return SermonDraftEntity(
            id = json.getString("id"),
            title = json.getString("title"),
            passage = json.getString("passage"),
            outline = json.getString("outline"),
            createdAt = json.getLong("createdAt"),
            updatedAt = json.getLong("updatedAt")
        )
    }
}
