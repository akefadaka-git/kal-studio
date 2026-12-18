package com.qalstudio.app.ui.screens

import android.content.Context
import android.util.AtomicFile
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
import java.io.File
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

    fun persistEdit(nextTitle: String, nextPassage: String, nextOutline: String) {
        if (nextTitle.isBlank()) return
        val now = System.currentTimeMillis()
        val draft = SermonDraftEntity(
            id = draftId,
            title = nextTitle.trim(),
            passage = nextPassage.trim(),
            outline = nextOutline,
            createdAt = drafts.firstOrNull { it.id == draftId }?.createdAt ?: now,
            updatedAt = now
        )
        // enqueue() fsyncs the outbox atomically before returning. Every edit is
        // therefore crash-recoverable; the debounce below only controls Room writes.
        if (!SermonDraftWriter.enqueue(context, draft)) {
            status = if (english) "Draft could not be durably queued. Keep this screen open and retry." else "ረቂቁ በደህና ሊቀመጥ አልቻለም። እባክህ ገጹን አትዝጋና እንደገና ሞክር።"
        } else {
            status = if (english) "Draft safely queued on this device." else "ረቂቁ በዚህ መሣሪያ በደህና ተመዝግቧል።"
        }
    }

    fun queueSave() {
        val draft = currentDraft.value
        if (draft == null) {
            status = if (english) "Add a title first." else "እባክህ ርዕስ አስገባ።"
        } else if (!SermonDraftWriter.enqueue(context, draft)) {
            status = if (english) "Draft could not be durably queued. Retry." else "ረቂቁ ሊቀመጥ አልቻለም። እንደገና ሞክር።"
        } else {
            status = if (english) "Draft safely queued on this device." else "ረቂቁ በዚህ መሣሪያ በደህና ተመዝግቧል።"
        }
    }

    LaunchedEffect(title, passage, outline, draftId) {
        if (title.isNotBlank()) {
            delay(900)
            currentDraft.value?.let { SermonDraftWriter.enqueue(context, it) }
        }
    }

    DisposableEffect(Unit) {
        onDispose { currentDraft.value?.let { SermonDraftWriter.enqueue(context, it) } }
    }

    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row {
            Icon(Icons.Default.AutoStories, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(10.dp))
            Text(if (english) "Sermon studio" else "የስብከት ስቱዲዮ", style = MaterialTheme.typography.headlineSmall)
        }
        Text(if (english) "Draft edits are durably queued on this device." else "የረቂቅ ለውጦች በዚህ መሣሪያ በደህና ይመዘገባሉ።", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(title, { value -> title = value; persistEdit(value, passage, outline) }, Modifier.fillMaxWidth(), label = { Text(if (english) "Sermon title" else "የስብከት ርዕስ") }, singleLine = true)
        OutlinedTextField(passage, { value -> passage = value; persistEdit(title, value, outline) }, Modifier.fillMaxWidth(), label = { Text(if (english) "Main Bible passage" else "ዋና የመጽሐፍ ቅዱስ ክፍል") }, singleLine = true)
        OutlinedTextField(outline, { value -> outline = value; persistEdit(title, passage, value) }, Modifier.fillMaxWidth(), label = { Text(if (english) "Notes and outline" else "ማስታወሻና የስብከት አወቃቀር") }, minLines = 4)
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
                Card(Modifier.fillMaxWidth().clickable {
                    queueSave()
                    draftId = draft.id
                    title = draft.title
                    passage = draft.passage
                    outline = draft.outline
                    status = ""
                }) {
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
    private const val OUTBOX_DIRECTORY = "sermon-draft-outbox"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = Channel<Pair<Context, SermonDraftEntity>>(Channel.UNLIMITED)
    @Volatile private var initialized = false
    private val lastEnqueuedAt = mutableMapOf<String, Long>()
    private val outboxLock = Any()

    init {
        scope.launch {
            for ((context, draft) in queue) {
                try {
                    QalDatabase.get(context).sermonDao().saveIfNewer(draft)
                    removeOutboxIfUnchanged(context, draft)
                } catch (error: Exception) {
                    // The fsynced outbox file remains for replay on next launch.
                    android.util.Log.e("QAL_SERMON", "Draft remains in durable outbox: ${draft.id}", error)
                }
            }
        }
    }

    @Synchronized
    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        val appContext = context.applicationContext
        scope.launch(Dispatchers.IO) {
            pendingOutbox(appContext).forEach { draft -> queue.send(appContext to draft) }
        }
    }

    fun enqueue(context: Context, draft: SermonDraftEntity): Boolean {
        val monotonicDraft = synchronized(lastEnqueuedAt) {
            val nextTimestamp = maxOf(draft.updatedAt, (lastEnqueuedAt[draft.id] ?: Long.MIN_VALUE) + 1L)
            lastEnqueuedAt[draft.id] = nextTimestamp
            draft.copy(updatedAt = nextTimestamp)
        }
        val appContext = context.applicationContext
        // This is deliberately synchronous: the edit callback does not return
        // until AtomicFile has fsynced and committed the outbox record.
        if (!persistOutbox(appContext, monotonicDraft)) return false
        return queue.trySend(appContext to monotonicDraft).isSuccess
    }

    internal fun persistOutbox(context: Context, draft: SermonDraftEntity): Boolean = synchronized(outboxLock) {
        runCatching {
            val file = outboxFile(context, draft.id)
            file.parentFile?.mkdirs()
            val atomic = AtomicFile(file)
            val output = atomic.startWrite()
            try {
                output.write(encode(draft).toByteArray(Charsets.UTF_8))
                output.fd.sync()
                atomic.finishWrite(output)
            } catch (error: Exception) {
                atomic.failWrite(output)
                throw error
            }
        }.isSuccess
    }

    internal fun pendingOutbox(context: Context): List<SermonDraftEntity> {
        val directory = File(context.filesDir, OUTBOX_DIRECTORY)
        return directory.listFiles()?.filter { it.isFile && it.name.endsWith(".json") }
            ?.mapNotNull { file ->
                runCatching { decode(AtomicFile(file).openRead().bufferedReader().use { it.readText() }) }.getOrNull()
            }?.sortedBy { it.updatedAt } ?: emptyList()
    }

    // A successful older Room write must never delete a newer edit that has
    // already replaced the same draft's durable outbox snapshot.
    internal fun removeOutboxIfUnchanged(context: Context, savedDraft: SermonDraftEntity): Boolean =
        synchronized(outboxLock) {
            runCatching {
                val file = outboxFile(context, savedDraft.id)
                if (!file.exists()) return@synchronized false
                val current = decode(AtomicFile(file).openRead().bufferedReader().use { it.readText() })
                if (current != savedDraft) return@synchronized false
                AtomicFile(file).delete()
                true
            }.getOrDefault(false)
        }

    private fun outboxFile(context: Context, id: String): File {
        val safeId = id.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return File(File(context.filesDir, OUTBOX_DIRECTORY), "$safeId.json")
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
