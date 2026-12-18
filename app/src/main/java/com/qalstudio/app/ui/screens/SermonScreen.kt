package com.qalstudio.app.ui.screens

import android.content.Context
import android.os.Handler
import android.os.Looper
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.qalstudio.app.data.local.BibleDao
import com.qalstudio.app.data.local.BibleTranslationEntity
import com.qalstudio.app.data.local.QalDatabase
import com.qalstudio.app.data.local.SermonDraftEntity
import com.qalstudio.app.sermon.SermonPlan
import com.qalstudio.app.sermon.SermonPlanCodec
import com.qalstudio.app.sermon.SermonSection
import com.qalstudio.app.sermon.SermonTemplateCatalog
import kotlinx.coroutines.CompletableDeferred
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
    val bibleDao = remember { QalDatabase.get(context).bibleDao() }
    val licensedTranslations by bibleDao.observeLicensedTranslations().collectAsState(initial = emptyList())
    var draftId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var plan by remember { mutableStateOf(SermonTemplateCatalog.createBlankPlan()) }
    var status by remember { mutableStateOf("") }
    var templateMenu by remember { mutableStateOf(false) }
    var deliveryMode by remember { mutableStateOf(false) }
    var allowedMinutesInput by remember { mutableStateOf("40") }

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
        if (!SermonDraftWriter.enqueue(context, draft) { saved ->
                status = if (saved) {
                    if (english) "Saved on this device." else "በዚህ መሣሪያ ላይ ተቀምጧል።"
                } else {
                    if (english) "Save failed; the recovery copy was retained when possible. Retry." else "ማስቀመጥ አልተሳካም፤ የመመለሻ ቅጂው ከተቻለ ተጠብቋል። እንደገና ይሞክሩ።"
                }
            }) {
            status = if (english) "Draft could not be queued. Keep this screen open and retry." else "ረቂቁ ወደ ማስቀመጫ ዝርዝር ሊጨመር አልቻለም።"
        } else {
            status = if (english) "Saving on this device…" else "በዚህ መሣሪያ ላይ በማስቀመጥ ላይ…"
        }
    }

    fun queueSave() {
        val draft = currentDraft.value
        if (draft == null) {
            status = if (english) "Add a sermon title first." else "እባክዎ የስብከት ርዕስ ያስገቡ።"
        } else if (!SermonDraftWriter.enqueue(context, draft) { saved ->
                status = if (saved) {
                    if (english) "Saved on this device." else "በዚህ መሣሪያ ላይ ተቀምጧል።"
                } else {
                    if (english) "Save failed; the recovery copy was retained when possible. Retry." else "ማስቀመጥ አልተሳካም፤ የመመለሻ ቅጂው ከተቻለ ተጠብቋል። እንደገና ይሞክሩ።"
                }
            }) {
            status = if (english) "Draft could not be queued. Retry." else "ረቂቁ ወደ ማስቀመጫ ዝርዝር ሊጨመር አልቻለም።"
        } else {
            status = if (english) "Saving on this device…" else "በዚህ መሣሪያ ላይ በማስቀመጥ ላይ…"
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
    val allocatedMinutes = plan.introductionMinutes + plan.sections.sumOf { it.minutes } + plan.conclusionMinutes
    val targetRange = SermonTemplateCatalog.targetRange(plan.allowedMinutes)

    if (deliveryMode) {
        SermonDeliveryPreview(plan, english, onBack = { deliveryMode = false })
        return
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row {
            Icon(Icons.Default.AutoStories, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(10.dp))
            Text(if (english) "Sermon studio" else "የስብከት ስቱዲዮ", style = MaterialTheme.typography.headlineSmall)
        }
        OutlinedButton(onClick = { deliveryMode = true }, modifier = Modifier.fillMaxWidth()) { Text(if (english) "Preview final delivery outline" else "የመጨረሻ የስብከት አቀራረብ ቅድመ እይታ") }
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
                        Text(if (plan.templateId == "blank") { if (english) "Blank sermon" else "ባዶ ስብከት" } else { if (english) selectedTemplate.nameEn else selectedTemplate.nameAm })
                    }
                    DropdownMenu(expanded = templateMenu, onDismissRequest = { templateMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(if (english) "Blank sermon" else "ባዶ ስብከት") },
                            onClick = {
                                templateMenu = false
                                persistPlan(SermonTemplateCatalog.createBlankPlan(plan.allowedMinutes))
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
                Text(if (plan.templateId == "blank") { if (english) "A clean outline with editable points and no pre-written sermon content." else "የተዘጋጀ ይዘት የሌለው፣ በራስዎ የሚሞሉት አወቃቀር።" } else { if (english) selectedTemplate.descriptionEn else selectedTemplate.descriptionAm }, style = MaterialTheme.typography.bodySmall)
                Text(if (english) "12 guided templates + blank sermon" else "12 የተመሩ አብነቶች + ባዶ ስብከት", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
        }

        SermonField(plan.title, { persistPlan(plan.copy(title = it)) }, if (english) "Sermon title" else "የስብከት ርዕስ")
        ScriptureReferenceField(plan.mainPassage, { persistPlan(plan.copy(mainPassage = it, mainPassageText = "")) }, if (english) "Main Bible passage (e.g. John 15:1-8)" else "ዋና የመጽሐፍ ቅዱስ ክፍል", english, bibleDao, licensedTranslations) { text -> persistPlan(plan.copy(mainPassageText = text)) }
        SermonField(plan.audience, { persistPlan(plan.copy(audience = it)) }, if (english) "Audience / occasion" else "አድማጭ / የስብከት አጋጣሚ")
        SermonField(plan.purpose, { persistPlan(plan.copy(purpose = it)) }, if (english) "Sermon purpose" else "የስብከቱ ዓላማ", minLines = 2)
        SermonField(plan.centralTruth, { persistPlan(plan.copy(centralTruth = it)) }, if (english) "Big idea / central biblical truth" else "ዋና ሐሳብ / የመጽሐፍ ቅዱስ እውነት", minLines = 2)

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (english) "DELIVERY TIME PLAN" else "የስብከት ጊዜ ዕቅድ", style = MaterialTheme.typography.titleMedium)
                Text(if (english) "Allowed preaching time (minutes)" else "የተፈቀደ የስብከት ጊዜ (ደቂቃ)")
                OutlinedTextField(
                    value = allowedMinutesInput,
                    onValueChange = { raw ->
                        allowedMinutesInput = raw
                        raw.toIntOrNull()?.takeIf { it in 1..240 }?.let { allowed ->
                            val nextTarget = SermonTemplateCatalog.recommendedMinutes(allowed)
                            val weights = listOf(plan.introductionMinutes.coerceAtLeast(1)) + plan.sections.map { it.minutes.coerceAtLeast(1) } + listOf(plan.conclusionMinutes.coerceAtLeast(1))
                            val nextMinutes = SermonTemplateCatalog.allocateMinutes(nextTarget, weights)
                            persistPlan(plan.copy(
                                allowedMinutes = allowed,
                                targetMinutes = nextTarget,
                                introductionMinutes = nextMinutes.first(),
                                sections = plan.sections.mapIndexed { index, section -> section.copy(minutes = nextMinutes[index + 1]) },
                                conclusionMinutes = nextMinutes.last()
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

        Text((if (english) "INTRODUCTION · " else "መግቢያ · ") + plan.introductionMinutes + (if (english) " min" else " ደቂቃ"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        SermonField(plan.introduction, { persistPlan(plan.copy(introduction = it)) }, if (english) "Introduction — connect the audience to the passage" else "መግቢያ — አድማጮችን ከጽሑፉ ጋር ያገናኙ", minLines = 3)

        Text(if (english) "MESSAGE MOVEMENTS" else "የመልእክቱ ዋና ክፍሎች", style = MaterialTheme.typography.titleMedium)
        plan.sections.forEachIndexed { index, section ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val displayHeading = SermonTemplateCatalog.displaySectionHeading(section, english)
                    Text("${index + 1}. $displayHeading · ${section.minutes} ${if (english) "min" else "ደቂቃ"}", style = MaterialTheme.typography.titleSmall)
                    SermonField(displayHeading, { value -> persistPlan(plan.updateSection(index) { copy(heading = value) }) }, if (english) "Section heading" else "የክፍሉ ርዕስ")
                    SermonField(section.purpose, { value -> persistPlan(plan.updateSection(index) { copy(purpose = value) }) }, if (english) "Section purpose" else "የክፍሉ ዓላማ", minLines = 2)
                    ScriptureReferenceField(section.mainReference, { value -> persistPlan(plan.updateSection(index) { copy(mainReference = value, mainVerseText = "") }) }, if (english) "Main Scripture reference" else "ዋና የመጽሐፍ ቅዱስ ማጣቀሻ", english, bibleDao, licensedTranslations) { text -> persistPlan(plan.updateSection(index) { copy(mainVerseText = text) }) }
                    ScriptureReferenceField(section.supportingReferences, { value -> persistPlan(plan.updateSection(index) { copy(supportingReferences = value, supportingVerseText = "") }) }, if (english) "Supporting references (separate with ;)" else "ተጨማሪ ማጣቀሻዎች (በ ; ይለዩ)", english, bibleDao, licensedTranslations) { text -> persistPlan(plan.updateSection(index) { copy(supportingVerseText = text) }) }
                    SermonField(section.contextNotes, { value -> persistPlan(plan.updateSection(index) { copy(contextNotes = value) }) }, if (english) "Verse explanation and context notes" else "የቁጥሩ ማብራሪያና የአውድ ማስታወሻ", minLines = 3)
                    SermonField(section.mainPoints, { value -> persistPlan(plan.updateSection(index) { copy(mainPoints = value) }) }, if (english) "Main points / evidence from the text" else "ዋና ነጥቦች / ከጽሑፉ የተገኙ ማስረጃዎች", minLines = 3)
                    SermonField(section.application, { value -> persistPlan(plan.updateSection(index) { copy(application = value) }) }, if (english) "Application and response" else "ተግባራዊ አተገባበርና ምላሽ", minLines = 2)
                    SermonField(section.deliveryNotes, { value -> persistPlan(plan.updateSection(index) { copy(deliveryNotes = value) }) }, if (english) "Illustration, transition and delivery notes" else "ምሳሌ፣ ሽግግርና የአቀራረብ ማስታወሻ", minLines = 2)
                }
            }
        }

        Text((if (english) "CONCLUSION · " else "መደምደሚያ · ") + plan.conclusionMinutes + (if (english) " min" else " ደቂቃ"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        SermonField(plan.conclusion, { persistPlan(plan.copy(conclusion = it)) }, if (english) "Conclusion — summary and clear call to action" else "መደምደሚያ — ማጠቃለያና ግልጽ ጥሪ", minLines = 3)
        SermonField(plan.speakerNotes, { persistPlan(plan.copy(speakerNotes = it)) }, if (english) "Private speaker notes" else "የግል የአቅራቢ ማስታወሻ", minLines = 2)

        Row {
            Button(onClick = { queueSave() }) { Text(if (english) "Save sermon" else "ስብከቱን አስቀምጥ") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                queueSave()
                draftId = UUID.randomUUID().toString()
                plan = SermonTemplateCatalog.createBlankPlan(plan.allowedMinutes)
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
                allowedMinutesInput = plan.allowedMinutes.toString()
                status = ""
            }) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(draft.title, style = MaterialTheme.typography.titleMedium)
                    Text(draft.passage, color = MaterialTheme.colorScheme.secondary)
                    val savedPlan = SermonPlanCodec.decodeOrNull(draft.outline)
                    if (savedPlan != null) Text(
                        "${savedPlan.targetMinutes} ${if (english) "min" else "ደቂቃ"} · ${if (savedPlan.templateId == "blank") { if (english) "Blank sermon" else "ባዶ ስብከት" } else { if (english) SermonTemplateCatalog.find(savedPlan.templateId).nameEn else SermonTemplateCatalog.find(savedPlan.templateId).nameAm }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SermonDeliveryPreview(plan: SermonPlan, english: Boolean, onBack: () -> Unit) {
    var timerRunning by remember(plan.title, plan.targetMinutes) { mutableStateOf(false) }
    var remainingSeconds by remember(plan.title, plan.targetMinutes) { mutableStateOf(plan.targetMinutes * 60) }
    LaunchedEffect(timerRunning, remainingSeconds) {
        if (timerRunning && remainingSeconds > 0) {
            delay(1000)
            remainingSeconds -= 1
        } else if (remainingSeconds == 0) {
            timerRunning = false
        }
    }
    val elapsedSeconds = plan.targetMinutes * 60 - remainingSeconds
    val elapsedMinutes = elapsedSeconds / 60
    var cumulativeMinutes = 0
    val currentSectionIndex = plan.sections.indexOfFirst { section ->
        cumulativeMinutes += section.minutes
        elapsedMinutes - plan.introductionMinutes < cumulativeMinutes
    }.takeIf { elapsedMinutes >= plan.introductionMinutes } ?: -1
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(onClick = onBack) { Text(if (english) "Back to editing" else "ወደ አርትዖት ተመለስ") }
        Text(if (english) "PREACHING DELIVERY OUTLINE" else "የስብከት ማቅረቢያ አወቃቀር", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        Text(plan.title.ifBlank { if (english) "Untitled sermon" else "ርዕስ ያልተሰጠው ስብከት" }, style = MaterialTheme.typography.headlineSmall)
        Text(plan.mainPassage, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
        if (plan.mainPassageText.isNotBlank()) Text(plan.mainPassageText, style = MaterialTheme.typography.bodyMedium)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (english) "TIME TARGET" else "የጊዜ ግብ", style = MaterialTheme.typography.labelLarge)
                Text("${plan.targetMinutes} / ${plan.allowedMinutes} ${if (english) "min" else "ደቂቃ"}", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "${String.format("%02d:%02d", remainingSeconds / 60, remainingSeconds % 60)}",
                    style = MaterialTheme.typography.displaySmall,
                    color = if (remainingSeconds == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { timerRunning = !timerRunning }, enabled = remainingSeconds > 0) {
                        Text(if (timerRunning) { if (english) "Pause timer" else "አቁም" } else { if (english) "Start timer" else "ጀምር" })
                    }
                    OutlinedButton(onClick = { timerRunning = false; remainingSeconds = plan.targetMinutes * 60 }) {
                        Text(if (english) "Reset" else "እንደገና ጀምር")
                    }
                }
                if (elapsedMinutes < plan.introductionMinutes && remainingSeconds > 0) {
                    Text(if (english) "Current section: Introduction" else "አሁን ያለው ክፍል፦ መግቢያ", style = MaterialTheme.typography.titleSmall)
                } else if (currentSectionIndex >= 0) {
                    Text(
                        (if (english) "Current section: " else "አሁን ያለው ክፍል፦ ") + plan.sections[currentSectionIndex].heading,
                        style = MaterialTheme.typography.titleSmall
                    )
                } else if (elapsedMinutes >= plan.introductionMinutes + plan.sections.sumOf { it.minutes } && remainingSeconds > 0) {
                    Text(if (english) "Current section: Conclusion" else "አሁን ያለው ክፍል፦ መደምደሚያ", style = MaterialTheme.typography.titleSmall)
                } else if (remainingSeconds == 0) {
                    Text(if (english) "Target time reached. Conclude the message." else "የታለመው ጊዜ ደርሷል። ስብከቱን ይደምድሙ።", color = MaterialTheme.colorScheme.error)
                }
                Text(
                    if (english) "Aim for ${plan.targetMinutes} minutes; keep ${(plan.allowedMinutes - plan.targetMinutes).coerceAtLeast(0)} minutes as a buffer. The target is a guide, not a reason to rush Scripture or omit essential explanation."
                    else "${plan.targetMinutes} ደቂቃ ያነጣጥሩ፤ ${(plan.allowedMinutes - plan.targetMinutes).coerceAtLeast(0)} ደቂቃ ተጨማሪ ጊዜ ይተዉ። ይህ መመሪያ ነው፤ ቃሉን በችኮላ ለማቅረብ ወይም አስፈላጊ ማብራሪያን ለመተው ምክንያት አይደለም።",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        if (plan.centralTruth.isNotBlank()) Text(plan.centralTruth, style = MaterialTheme.typography.titleMedium)
        if (plan.introduction.isNotBlank()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text((if (english) "INTRODUCTION · " else "መግቢያ · ") + plan.introductionMinutes + (if (english) " min" else " ደቂቃ"), style = MaterialTheme.typography.labelLarge)
                    Text(plan.introduction)
                }
            }
        }
        plan.sections.forEachIndexed { index, section ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${index + 1}. ${SermonTemplateCatalog.displaySectionHeading(section, english)}", style = MaterialTheme.typography.titleMedium)
                    Text("${section.minutes} ${if (english) "min" else "ደቂቃ"}", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelLarge)
                    if (section.purpose.isNotBlank()) Text(section.purpose, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (section.mainReference.isNotBlank()) Text(section.mainReference, style = MaterialTheme.typography.titleSmall)
                    if (section.mainVerseText.isNotBlank()) Text(section.mainVerseText, style = MaterialTheme.typography.bodyMedium)
                    if (section.supportingReferences.isNotBlank()) Text((if (english) "Also read: " else "ተጨማሪ ንባብ፦ ") + section.supportingReferences)
                    if (section.supportingVerseText.isNotBlank()) Text(section.supportingVerseText, style = MaterialTheme.typography.bodySmall)
                    if (section.contextNotes.isNotBlank()) Text(section.contextNotes)
                    if (section.mainPoints.isNotBlank()) Text(section.mainPoints)
                    if (section.application.isNotBlank()) Text(section.application)
                    if (section.deliveryNotes.isNotBlank()) Text(section.deliveryNotes, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (plan.conclusion.isNotBlank()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text((if (english) "CONCLUSION · " else "መደምደሚያ · ") + plan.conclusionMinutes + (if (english) " min" else " ደቂቃ"), style = MaterialTheme.typography.labelLarge)
                    Text(plan.conclusion)
                }
            }
        }
        val scheduled = plan.sections.sumOf { it.minutes }
        Text(
            if (english) "Scheduled sections: $scheduled minutes. End by the target; use the remaining slot as a buffer, not extra unplanned content."
            else "የታቀዱ ክፍሎች፦ $scheduled ደቂቃ። በታለመው ጊዜ ይጨርሱ፤ ቀሪውን ጊዜ ለተጨማሪ ያልታቀደ ይዘት ሳይሆን እንደ መጠባበቂያ ይጠቀሙ።",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
private fun ScriptureReferenceField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    english: Boolean,
    bibleDao: BibleDao,
    translations: List<BibleTranslationEntity>,
    onVerified: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var verification by remember(value) { mutableStateOf("") }
    var resolvedText by remember(value) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(label) },
            minLines = 1
        )
        Row {
            OutlinedButton(onClick = {
                verification = ""
                resolvedText = ""
                val translation = translations.firstOrNull()
                if (translation == null) {
                    verification = if (english) "Import a licensed Bible translation to verify this reference." else "ማጣቀሻውን ለማረጋገጥ ፈቃድ ያለውን የመጽሐፍ ቅዱስ ትርጉም ያስገቡ።"
                } else {
                    scope.launch {
                        val references = value.split(';', ',').map { it.trim() }.filter { it.isNotBlank() }
                        if (references.isEmpty()) {
                            verification = if (english) "Enter a reference first." else "መጀመሪያ ማጣቀሻ ያስገቡ።"
                        } else {
                            val output = mutableListOf<String>()
                            val errors = mutableListOf<String>()
                            references.forEach { reference ->
                                val match = Regex("^(.+?)\\s+(\\d+):(\\d+)(?:[-–](\\d+))?$").matchEntire(reference)
                                if (match == null) {
                                    errors += reference
                                } else {
                                    val book = match.groupValues[1].trim()
                                    val chapter = match.groupValues[2].toInt()
                                    val start = match.groupValues[3].toInt()
                                    val end = match.groupValues[4].takeIf { it.isNotBlank() }?.toInt() ?: start
                                    if (start < 1 || end < start) {
                                        errors += reference
                                    } else {
                                        val verses = bibleDao.getVerseRange(translation.id, book, chapter, start, end)
                                        if (verses.isEmpty() || verses.first().verseNumber != start || verses.last().verseEndNumber < end) {
                                            errors += reference
                                        } else {
                                            output += verses.joinToString(System.lineSeparator()) { verse ->
                                                "${verse.bookName} ${verse.chapter}:${verse.verseNumber}  ${verse.text}"
                                            }
                                        }
                                    }
                                }
                            }
                            resolvedText = output.joinToString(System.lineSeparator() + System.lineSeparator())
                            if (errors.isEmpty() && resolvedText.isNotBlank()) onVerified(resolvedText)
                            verification = when {
                                errors.isNotEmpty() && output.isNotEmpty() -> (if (english) "Verified some references in ${translation.displayName}; not found or invalid: " else "${translation.displayName} ውስጥ አንዳንድ ማጣቀሻዎች ተረጋግጠዋል፤ ያልተገኙ/ልክ ያልሆኑ፦ ") + errors.joinToString()
                                errors.isNotEmpty() -> (if (english) "Could not verify: " else "ማረጋገጥ አልተቻለም፦ ") + errors.joinToString()
                                else -> if (english) "Verified against ${translation.displayName}." else "በ${translation.displayName} ተረጋግጧል።"
                            }
                        }
                    }
                }
            }) { Text(if (english) "Verify in Bible" else "በመጽሐፍ ቅዱስ አረጋግጥ") }
        }
        if (verification.isNotBlank()) Text(verification, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        if (resolvedText.isNotBlank()) Text(resolvedText, style = MaterialTheme.typography.bodySmall)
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
    private val queue = Channel<QueueItem>(Channel.UNLIMITED)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val outboxLock = Any()
    @Volatile private var initialized = false

    private sealed interface QueueItem {
        data class Recover(val context: Context) : QueueItem
        data class Save(
            val context: Context,
            val draft: SermonDraftEntity,
            val onDurable: ((Boolean) -> Unit)? = null
        ) : QueueItem
        data class Barrier(val completed: CompletableDeferred<Unit>) : QueueItem
    }

    init {
        scope.launch {
            for (item in queue) {
                when (item) {
                    is QueueItem.Recover -> {
                        pendingOutbox(item.context).forEach { draft ->
                            runCatching { processDraft(item.context, draft, QalDatabase.get(item.context).sermonDao()) }
                                .onFailure { error -> android.util.Log.e("QAL_SERMON", "Outbox recovery failed: ${draft.id}", error) }
                        }
                    }
                    is QueueItem.Save -> {
                        val saved = runCatching {
                            processDraft(item.context, item.draft, QalDatabase.get(item.context).sermonDao())
                        }.onFailure { error ->
                            android.util.Log.e("QAL_SERMON", "Draft remains in durable outbox: ${item.draft.id}", error)
                        }.getOrDefault(false)
                        item.onDurable?.let { callback ->
                            mainHandler.post { callback(saved) }
                        }
                    }
                    is QueueItem.Barrier -> item.completed.complete(Unit)
                }
            }
        }
    }

    @Synchronized
    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        queue.trySend(QueueItem.Recover(context.applicationContext))
    }

    /**
     * Non-blocking UI contract: true means accepted into the ordered in-process
     * queue, not yet durable. onDurable(true) is posted to the main thread only
     * after the outbox is fsynced, Room contains the exact snapshot, and cleanup
     * succeeds. A failed write leaves the outbox for startup recovery when possible.
     */
    fun enqueue(
        context: Context,
        draft: SermonDraftEntity,
        onDurable: ((Boolean) -> Unit)? = null
    ): Boolean = queue.trySend(
        QueueItem.Save(context.applicationContext, draft, onDurable)
    ).isSuccess

    internal suspend fun awaitIdle() {
        val completed = CompletableDeferred<Unit>()
        queue.send(QueueItem.Barrier(completed))
        completed.await()
    }

    internal suspend fun processDraft(
        context: Context,
        draft: SermonDraftEntity,
        dao: com.qalstudio.app.data.local.SermonDao
    ): Boolean {
        val existing = dao.getDraft(draft.id)
        val nextAfterExisting = when (existing?.updatedAt) {
            null -> draft.updatedAt
            Long.MAX_VALUE -> throw IllegalStateException("Sermon draft timestamp exhausted.")
            else -> existing.updatedAt + 1L
        }
        // A wall-clock rollback or same-millisecond edit must never make a new
        // edit older than the Room row it is intended to replace.
        val normalized = draft.copy(updatedAt = maxOf(draft.updatedAt, nextAfterExisting))

        // The durable recovery point is written on Dispatchers.IO before Room.
        if (!persistOutbox(context, normalized)) return false
        dao.saveIfNewer(normalized)

        // saveIfNewer may intentionally skip a conflicting write. Never delete
        // the recovery copy unless Room proves it contains this exact snapshot.
        val persisted = dao.getDraft(normalized.id)
        if (persisted != normalized) return false

        return removeOutboxIfUnchanged(context, normalized)
    }

    internal fun persistOutbox(context: Context, draft: SermonDraftEntity): Boolean =
        synchronized(outboxLock) {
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
