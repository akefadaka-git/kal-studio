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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.qalstudio.app.sermon.SermonPlan
import com.qalstudio.app.sermon.SermonPlanCodec
import com.qalstudio.app.sermon.SermonSection
import com.qalstudio.app.sermon.SermonTemplateCatalog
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
    var plan by remember { mutableStateOf(SermonTemplateCatalog.createPlan("expository")) }
    var status by remember { mutableStateOf("") }
    var templateMenu by remember { mutableStateOf(false) }

    val currentDraft = rememberUpdatedState(
        if (plan.title.isNotBlank()) {
            val now = System.currentTimeMillis()
            SermonDraftEntity(
                id = draftId,
                title = plan.title.trim(),
                passage = plan.mainPassage.trim(),
                outline = SermonPlanCodec.encode(plan),
                createdAt = drafts.firstOrNull { it.id == draftId }?.createdAt ?: now,
                updatedAt = now
            )
        } else null
    )

    fun persistPlan(next: SermonPlan) {
        plan = next
        if (next.title.isBlank()) return
        val now = System.currentTimeMillis()
        val draft = SermonDraftEntity(
            id = draftId,
            title = next.title.trim(),
            passage = next.mainPassage.trim(),
            outline = SermonPlanCodec.encode(next),
            createdAt = drafts.firstOrNull { it.id == draftId }?.createdAt ?: now,
            updatedAt = now
        )
        if (!SermonDraftWriter.enqueue(context, draft)) {
            status = if (english) "Draft could not be queued. Keep this screen open and retry." else "ረቂቁ ሊቀመጥ አልቻለም። እንደገና ይሞክሩ።"
        } else {
            status = if (english) "Saved on this device." else "በዚህ መሣሪያ ላይ ተቀምጧል።"
        }
    }

    fun queueSave() {
        val draft = currentDraft.value
        if (draft == null) {
            status = if (english) "Add a sermon title first." else "እባክዎ የስብከት ርዕስ ያስገቡ።"
        } else if (!SermonDraftWriter.enqueue(context, draft)) {
            status = if (english) "Draft could not be queued. Retry." else "ረቂቁ ሊቀመጥ አልቻለም።"
        } else {
            status = if (english) "Saved on this device." else "በዚህ መሣሪያ ላይ ተቀምጧል።"
        }
    }

    LaunchedEffect(plan, draftId) {
        if (plan.title.isNotBlank()) {
            delay(900)
            currentDraft.value?.let { SermonDraftWriter.enqueue(context, it) }
        }
    }

    DisposableEffect(Unit) {
        onDispose { currentDraft.value?.let { SermonDraftWriter.enqueue(context, it) } }
    }

    val selectedTemplate = SermonTemplateCatalog.find(plan.templateId)
    val allocatedMinutes = plan.sections.sumOf { it.minutes }
    val targetRange = SermonTemplateCatalog.targetRange(plan.allowedMinutes)

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row {
            Icon(Icons.Default.AutoStories, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(10.dp))
            Text(if (english) "Sermon studio" else "የስብከት ስቱዲዮ", style = MaterialTheme.typography.headlineSmall)
        }
        Text(
            if (english) "Start with a blank outline or choose a guided template. Your sermon remains editable and stored offline."
            else "ባዶ አወቃቀር ይጀምሩ ወይም ከተዘጋጁ አብነቶች ይምረጡ። ስብከትዎን ማስተካከልና ከመስመር ውጭ ማስቀመጥ ይችላሉ።",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (english) "SERMON TEMPLATE" else "የስብከት አብነት", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                Row {
                    OutlinedButton(onClick = { templateMenu = true }) {
                        Text(if (english) selectedTemplate.nameEn else selectedTemplate.nameAm)
                    }
                    DropdownMenu(expanded = templateMenu, onDismissRequest = { templateMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(if (english) "Blank sermon" else "ባዶ ስብከት") },
                            onClick = {
                                templateMenu = false
                                persistPlan(SermonPlan(templateId = "blank", allowedMinutes = plan.allowedMinutes, targetMinutes = SermonTemplateCatalog.recommendedMinutes(plan.allowedMinutes)))
                            }
                        )
                        SermonTemplateCatalog.templates.forEach { template ->
                            DropdownMenuItem(
                                text = { Text(if (english) template.nameEn else template.nameAm) },
                                onClick = {
                                    templateMenu = false
                                    val next = SermonTemplateCatalog.createPlan(template.id, plan.allowedMinutes).copy(
                                        title = plan.title,
                                        mainPassage = plan.mainPassage,
                                        audience = plan.audience,
                                        purpose = plan.purpose,
                                        centralTruth = plan.centralTruth
                                    )
                                    persistPlan(next)
                                }
                            )
                        }
                    }
                }
                Text(if (english) selectedTemplate.descriptionEn else selectedTemplate.descriptionAm, style = MaterialTheme.typography.bodySmall)
                Text(if (english) "12 guided templates + blank sermon" else "12 የተመሩ አብነቶች + ባዶ ስብከት", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
        }

        SermonField(plan.title, { persistPlan(plan.copy(title = it)) }, if (english) "Sermon title" else "የስብከት ርዕስ")
        SermonField(plan.mainPassage, { persistPlan(plan.copy(mainPassage = it)) }, if (english) "Main Bible passage (e.g. John 15:1–8)" else "ዋና የመጽሐፍ ቅዱስ ክፍል")
        SermonField(plan.audience, { persistPlan(plan.copy(audience = it)) }, if (english) "Audience / occasion" else "አድማጭ / የስብከት አጋጣሚ")
        SermonField(plan.purpose, { persistPlan(plan.copy(purpose = it)) }, if (english) "Sermon purpose" else "የስብከቱ ዓላማ", minLines = 2)
        SermonField(plan.centralTruth, { persistPlan(plan.copy(centralTruth = it)) }, if (english) "Big idea / central biblical truth" else "ዋና ሐሳብ / የመጽሐፍ ቅዱስ እውነት", minLines = 2)

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (english) "DELIVERY TIME PLAN" else "የስብከት ጊዜ ዕቅድ", style = MaterialTheme.typography.titleMedium)
                Text(if (english) "Allowed preaching time (minutes)" else "የተፈቀደ የስብከት ጊዜ (ደቂቃ)")
                OutlinedTextField(
                    value = plan.allowedMinutes.toString(),
                    onValueChange = { raw ->
                        raw.toIntOrNull()?.takeIf { it in 1..240 }?.let { allowed ->
                            val nextTarget = SermonTemplateCatalog.recommendedMinutes(allowed)
                            val weights = plan.sections.map { it.minutes.coerceAtLeast(1) }
                            val nextMinutes = if (weights.isNotEmpty()) SermonTemplateCatalog.allocateMinutes(nextTarget, weights) else emptyList()
                            persistPlan(plan.copy(
                                allowedMinutes = allowed,
                                targetMinutes = nextTarget,
                                sections = plan.sections.mapIndexed { index, section -> section.copy(minutes = nextMinutes[index]) }
                            ))
                        }
                    },
                    singleLine = true,
                    label = { Text(if (english) "Minutes" else "ደቂቃ") }
                )
                Text(
                    if (english) "Recommended sermon: ${plan.targetMinutes} min (80–90% range: ${targetRange.first}–${targetRange.last} min). Buffer: ${(plan.allowedMinutes - plan.targetMinutes).coerceAtLeast(0)} min."
                    else "የሚመከር ስብከት፦ ${plan.targetMinutes} ደቂቃ (80–90%፦ ${targetRange.first}–${targetRange.last} ደቂቃ)። ቀሪ ጊዜ፦ ${(plan.allowedMinutes - plan.targetMinutes).coerceAtLeast(0)} ደቂቃ።",
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    if (english) "Section allocation: ${allocatedMinutes} / ${plan.targetMinutes} minutes"
                    else "የክፍሎች ድምር፦ ${allocatedMinutes} / ${plan.targetMinutes} ደቂቃ",
                    style = MaterialTheme.typography.labelLarge
                )
                if (allocatedMinutes != plan.targetMinutes) {
                    Text(if (english) "Adjust the outline schedule so its sections add up to the target." else "የክፍሎችን ጊዜ ከታለመው ጊዜ ጋር እኩል ያድርጉ።", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        SermonField(plan.introduction, { persistPlan(plan.copy(introduction = it)) }, if (english) "Introduction — connect the audience to the passage" else "መግቢያ — አድማጮችን ከጽሑፉ ጋር ያገናኙ", minLines = 3)

        Text(if (english) "MESSAGE MOVEMENTS" else "የመልእክቱ ዋና ክፍሎች", style = MaterialTheme.typography.titleMedium)
        plan.sections.forEachIndexed { index, section ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${index + 1}. ${section.heading} · ${section.minutes} min", style = MaterialTheme.typography.titleSmall)
                    Text(section.purpose, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SermonField(section.mainReference, { value -> persistPlan(plan.updateSection(index) { copy(mainReference = value) }) }, if (english) "Main Scripture reference" else "ዋና የመጽሐፍ ቅዱስ ማጣቀሻ")
                    SermonField(section.supportingReferences, { value -> persistPlan(plan.updateSection(index) { copy(supportingReferences = value) }) }, if (english) "Supporting references" else "ተጨማሪ የመጽሐፍ ቅዱስ ማጣቀሻዎች")
                    SermonField(section.contextNotes, { value -> persistPlan(plan.updateSection(index) { copy(contextNotes = value) }) }, if (english) "Verse explanation and context notes" else "የቁጥሩ ማብራሪያና የአውድ ማስታወሻ", minLines = 3)
                    SermonField(section.mainPoints, { value -> persistPlan(plan.updateSection(index) { copy(mainPoints = value) }) }, if (english) "Main points / evidence from the text" else "ዋና ነጥቦች / ከጽሑፉ የተገኙ ማስረጃዎች", minLines = 3)
                    SermonField(section.application, { value -> persistPlan(plan.updateSection(index) { copy(application = value) }) }, if (english) "Application and response" else "ተግባራዊ አተገባበርና ምላሽ", minLines = 2)
                    SermonField(section.deliveryNotes, { value -> persistPlan(plan.updateSection(index) { copy(deliveryNotes = value) }) }, if (english) "Illustration, transition and delivery notes" else "ምሳሌ፣ ሽግግርና የአቀራረብ ማስታወሻ", minLines = 2)
                }
            }
        }

        SermonField(plan.conclusion, { persistPlan(plan.copy(conclusion = it)) }, if (english) "Conclusion — summary and clear call to action" else "መደምደሚያ — ማጠቃለያና ግልጽ ጥሪ", minLines = 3)
        SermonField(plan.speakerNotes, { persistPlan(plan.copy(speakerNotes = it)) }, if (english) "Private speaker notes" else "የግል የአቅራቢ ማስታወሻ", minLines = 2)

        Row {
            Button(onClick = { queueSave() }) { Text(if (english) "Save sermon" else "ስብከቱን አስቀምጥ") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                queueSave()
                draftId = UUID.randomUUID().toString()
                plan = SermonTemplateCatalog.createPlan("expository", plan.allowedMinutes)
                status = ""
            }) { Text(if (english) "New blank draft" else "አዲስ ረቂቅ") }
        }
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.secondary)

        Text(if (english) "SAVED SERMONS" else "የተቀመጡ ስብከቶች", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        drafts.forEach { draft ->
            Card(Modifier.fillMaxWidth().clickable {
                queueSave()
                draftId = draft.id
                plan = SermonPlanCodec.decodeOrNull(draft.outline) ?: SermonTemplateCatalog.createPlan("expository").copy(
                    title = draft.title,
                    mainPassage = draft.passage,
                    speakerNotes = draft.outline
                )
                status = ""
            }) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(draft.title, style = MaterialTheme.typography.titleMedium)
                    Text(draft.passage, color = MaterialTheme.colorScheme.secondary)
                    val savedPlan = SermonPlanCodec.decodeOrNull(draft.outline)
                    if (savedPlan != null) Text(
                        "${savedPlan.targetMinutes} min · ${SermonTemplateCatalog.find(savedPlan.templateId).nameEn}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SermonField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    minLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        minLines = minLines
    )
}

private fun SermonPlan.updateSection(index: Int, update: SermonSection.() -> SermonSection): SermonPlan =
    copy(sections = sections.mapIndexed { itemIndex, section -> if (itemIndex == index) section.update() else section })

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
