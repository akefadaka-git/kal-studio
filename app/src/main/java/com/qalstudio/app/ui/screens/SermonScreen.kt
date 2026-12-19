package com.qalstudio.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.qalstudio.app.data.local.QalDatabase
import com.qalstudio.app.data.local.SermonDraftEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

private data class SermonTemplate(val id: String, val en: String, val am: String, val sections: List<String>)
private val sermonTemplates = listOf(
    SermonTemplate("expository","Expository","ገላጭ", listOf("Text and context","Main idea","Verse-by-verse exposition","Application","Conclusion")),
    SermonTemplate("textual","Textual","ጽሑፋዊ", listOf("Primary text","Key words","Text divisions","Doctrinal truth","Application")),
    SermonTemplate("topical","Topical","ርዕሰ ጉዳያዊ", listOf("Topic and definition","Key biblical truths","Supporting passages","Practical response","Conclusion")),
    SermonTemplate("narrative","Narrative","ትረካዊ", listOf("Setting","Characters","Conflict","Turning point","Resolution and application")),
    SermonTemplate("character","Character study","የግለ ባሕርይ ጥናት", listOf("Character background","Faith and choices","Strengths","Failures and lessons","Application")),
    SermonTemplate("doctrinal","Doctrinal","ትምህርተ እምነት", listOf("Doctrine definition","Biblical foundation","Explanation","Common questions","Life implications")),
    SermonTemplate("evangelistic","Evangelistic","ወንጌላዊ", listOf("Human need","God's holiness and love","Christ's work","Call to faith","Prayer and response")),
    SermonTemplate("devotional","Devotional","መንፈሳዊ ማነቃቂያ", listOf("Scripture reading","Reflection","Promise or truth","Personal response","Prayer")),
    SermonTemplate("biblical-theology","Biblical theology","መጽሐፍ ቅዱሳዊ ሥነ መለኮት", listOf("Canonical context","Theme across Scripture","Fulfilment in Christ","Theological synthesis","Application")),
    SermonTemplate("problem-response","Problem and response","ችግርና መፍትሔ", listOf("Presenting the problem","Biblical diagnosis","God's answer","Steps of response","Encouragement")),
    SermonTemplate("seasonal","Seasonal","ወቅታዊ", listOf("Season and occasion","Relevant Scripture","Meaning of the occasion","Church response","Closing exhortation")),
    SermonTemplate("thanksgiving","Thanksgiving","ምስጋና", listOf("Reason for gratitude","Remembering God's work","Biblical examples","Corporate response","Prayer of thanks"))
)

@Composable
fun SermonScreen(english: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dao = remember { QalDatabase.get(context).sermonDao() }
    val drafts by dao.observeDrafts().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var draftId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var passage by remember { mutableStateOf("") }
    var outline by remember { mutableStateOf("") }
    var selectedTemplate by remember { mutableStateOf("blank") }
    var targetMinutes by remember { mutableStateOf("40") }
    var plannedMinutes by remember { mutableStateOf("34") }
    var status by remember { mutableStateOf("") }

    fun templateOutline(template: SermonTemplate?): String {
        val header = if (template == null) "Template: Blank" else "Template: ${template.id}"
        val sections = template?.sections ?: emptyList()
        val timing = if (english) "Delivery plan: $plannedMinutes minutes (target $targetMinutes minutes)" else "የስብከት ጊዜ፦ $plannedMinutes ደቂቃ (ዒላማ $targetMinutes ደቂቃ)"
        return (listOf(header, timing, "") + sections.mapIndexed { index, section -> "${index + 1}. $section\n   Scripture:\n   Explanation:\n   Application:\n   Time: " }).joinToString("\n")
    }
    fun saveDraft() {
        if (title.isBlank()) {
            status = if (english) "Add a title first." else "እባክህ ርዕስ አስገባ።"
            return
        }
        val now = System.currentTimeMillis()
        val id = draftId ?: UUID.randomUUID().toString()
        draftId = id
        scope.launch {
            dao.save(SermonDraftEntity(id, title.trim(), passage.trim(), outline,
                drafts.firstOrNull { it.id == id }?.createdAt ?: now, now))
            status = if (english) "Saved on this device." else "በዚህ መሣሪያ ላይ ተቀምጧል።"
        }
    }
    LaunchedEffect(title, passage, outline, draftId) {
        if (title.isNotBlank()) { delay(900); saveDraft() }
    }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row {
            Icon(Icons.Default.AutoStories, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(10.dp))
            Text(if (english) "Sermon studio" else "የስብከት ስቱዲዮ", style = MaterialTheme.typography.headlineSmall)
        }
        Text(if (english) "Choose one of 12 guided templates or start with a blank outline. Drafts save offline." else "ከ12 የስብከት አብነቶች አንዱን ይምረጡ ወይም ባዶ አወቃቀር ይጀምሩ። ረቂቆች ከመስመር ውጭ ይቀመጣሉ።",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = {
                selectedTemplate = "blank"
                outline = templateOutline(null)
            }) { Text(if (english) "Blank" else "ባዶ") }
            sermonTemplates.forEach { template ->
                OutlinedButton(onClick = {
                    selectedTemplate = template.id
                    outline = templateOutline(template)
                }) { Text(if (english) template.en else template.am) }
            }
        }
        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(),
            label = { Text(if (english) "Sermon title" else "የስብከት ርዕስ") }, singleLine = true)
        OutlinedTextField(passage, { passage = it }, Modifier.fillMaxWidth(),
            label = { Text(if (english) "Main Bible passage" else "ዋና የመጽሐፍ ቅዱስ ክፍል") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(targetMinutes, { targetMinutes = it.filter(Char::isDigit).take(3) },
                Modifier.weight(1f), label = { Text(if (english) "Target min" else "ዒላማ ደቂቃ") }, singleLine = true)
            OutlinedTextField(plannedMinutes, { plannedMinutes = it.filter(Char::isDigit).take(3) },
                Modifier.weight(1f), label = { Text(if (english) "Planned min" else "የታቀደ ደቂቃ") }, singleLine = true)
        }
        OutlinedButton(onClick = {
            val template = sermonTemplates.firstOrNull { it.id == selectedTemplate }
            outline = templateOutline(template)
        }) { Text(if (english) "Regenerate template structure" else "የአብነት አወቃቀር አድስ") }
        OutlinedTextField(outline, { outline = it }, Modifier.fillMaxWidth(),
            label = { Text(if (english) "Structured sermon outline" else "የስብከት አወቃቀር") }, minLines = 8)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { saveDraft() }) { Text(if (english) "Save now" else "አሁን አስቀምጥ") }
            OutlinedButton(onClick = {
                draftId = null; title = ""; passage = ""; selectedTemplate = "blank"
                outline = ""; status = ""
            }) { Text(if (english) "New" else "አዲስ") }
        }
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.secondary)
        Text(if (english) "SAVED DRAFTS" else "የተቀመጡ ረቂቆች", style = MaterialTheme.typography.labelLarge)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(drafts, key = { it.id }) { draft ->
                Card(Modifier.fillMaxWidth().clickable {
                    draftId = draft.id; title = draft.title; passage = draft.passage; outline = draft.outline
                    selectedTemplate = Regex("Template: ([^\\n]+)").find(draft.outline)?.groupValues?.get(1)
                        ?.takeIf { it == "Blank" || sermonTemplates.any { t -> t.id == it } } ?: "blank"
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
