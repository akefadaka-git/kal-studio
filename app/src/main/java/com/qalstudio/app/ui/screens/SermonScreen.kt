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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qalstudio.app.data.local.BibleVerseEntity
import com.qalstudio.app.data.local.QalDatabase
import com.qalstudio.app.data.local.SermonDraftEntity
import com.qalstudio.app.data.local.SermonDraftSectionEntity
import com.qalstudio.app.data.local.SermonStudyAssistant
import com.qalstudio.app.data.local.TrustedBibleSourceRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private data class SermonTemplateChoice(val key: String, val am: String, val en: String)

private val sermonTemplateChoices = listOf(
    SermonTemplateChoice("expository", "ገላጭ ስብከት", "Expository"),
    SermonTemplateChoice("textual", "ጽሑፋዊ", "Textual"),
    SermonTemplateChoice("narrative", "ትረካዊ", "Narrative"),
    SermonTemplateChoice("topical", "ርዕሰ ጉዳያዊ", "Topical"),
    SermonTemplateChoice("character", "የግለ ባሕርይ", "Character")
)

private data class SermonEditorField(
    val key: String,
    val titleAm: String,
    val titleEn: String,
    val hintAm: String,
    val hintEn: String,
    val generated: Boolean = false,
    val minLines: Int = 4
)

private val sermonEditorFields = listOf(
    SermonEditorField("BOOK_EXPOSITION", "የመጽሐፉ አውድና ገላጭ ጥናት", "Book context & exposition", "የመጽሐፉን ፍሰት፣ አውድና ዋና ጭብጦች ያስተካክሉ።", "Review the book's flow, context and major themes.", true, 7),
    SermonEditorField("CHARACTERS", "በክፍሉ ውስጥ ያሉ ገጸ ባሕርያት", "Passage characters", "የተጠቆሙትን ሰዎች እና ማስረጃ ጥቅሶች ያስተካክሉ።", "Review suggested people and the verses where their names occur.", true, 5),
    SermonEditorField("MAIN_TEACHINGS", "ዋና ትምህርቶች", "Main teachings", "ዋና ሐሳብ፣ የሚደግፉ እውነቶችና ማስረጃ ጥቅሶች።", "Main proposition, supporting truths and evidence verses.", true, 6),
    SermonEditorField("EXPLANATION", "ማብራሪያና ትርጓሜ", "Explanation & exposition", "ቁጥር በቁጥር ማብራሪያ፣ ቃላት፣ አውድና ጥያቄዎች።", "Verse-by-verse explanation, key words, context and questions.", false, 6),
    SermonEditorField("ILLUSTRATIONS", "ምሳሌዎችና ታሪኮች", "Illustrations & stories", "የምሳሌው ምንጭ፣ የሚያብራራው ነጥብና ከጥቅሱ ጋር ያለው ግንኙነት።", "Source, point illustrated and connection to the passage.", false, 5),
    SermonEditorField("APPLICATION", "ተግባራዊ አተገባበር", "Application", "ለግል፣ ለቤተሰብ፣ ለቤተ ክርስቲያንና ለማኅበረሰብ።", "Personal, family, church and community application.", false, 5),
    SermonEditorField("NOTES", "የግል ማስታወሻዎች", "Preacher notes", "ጥያቄዎች፣ ምርምር፣ ማጣቀሻዎችና የግል ማስታወሻዎች።", "Questions, research, references and private notes.", false, 5),
    SermonEditorField("CONCLUSION", "መደምደሚያና ምላሽ", "Conclusion & response", "የመልእክቱ ማጠቃለያ፣ ጥሪ፣ ፈተና ወይም ጸሎት።", "Summary, invitation, challenge or prayer.", false, 4)
)

@Composable
fun SermonScreen(english: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val database = remember { QalDatabase.get(context) }
    val dao = database.sermonDao()
    val bibleDao = database.bibleDao()
    val drafts by dao.observeDrafts().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val workspacePreferences = remember { context.getSharedPreferences("qal_sermon_workspace", 0) }

    var draftId by rememberSaveable { mutableStateOf<String?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var passage by rememberSaveable { mutableStateOf("") }
    var supportingPassages by rememberSaveable { mutableStateOf("") }
    var supportingPassageText by remember { mutableStateOf("") }
    var occasion by rememberSaveable { mutableStateOf("") }
    var audience by rememberSaveable { mutableStateOf("") }
    var purpose by rememberSaveable { mutableStateOf("") }
    var sectionOrder by remember { mutableStateOf(sermonEditorFields.map { it.key }) }
    val listState = rememberLazyListState()
    var translationId by rememberSaveable { mutableStateOf("") }
    var selectedTemplate by rememberSaveable { mutableStateOf("expository") }
    var targetMinutes by rememberSaveable { mutableStateOf("35") }
    var sectionValues by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var sectionOrigins by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var scriptureText by remember { mutableStateOf("") }
    var isLoadingPassage by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var savedAt by remember { mutableStateOf<Long?>(null) }

    fun openDraft(draft: SermonDraftEntity) {
        scope.launch {
            draftId = draft.id
            title = draft.title
            passage = draft.passage
            val sections = dao.observeSections(draft.id).first()
            sectionValues = sections.filter { it.sectionKey in sermonEditorFields.map(SermonEditorField::key) }
                .associate { it.sectionKey to it.content }
            sectionOrigins = sections.associate { it.sectionKey to it.origin }
            scriptureText = sections.firstOrNull { it.sectionKey == "PASSAGE_TEXT" }?.content.orEmpty()
            translationId = sections.firstOrNull { it.sectionKey == "TRANSLATION" }?.content
                ?.takeIf { it.isNotBlank() } ?: translationId
            selectedTemplate = sections.firstOrNull { it.sectionKey == "TEMPLATE" }?.content ?: "expository"
            targetMinutes = sections.firstOrNull { it.sectionKey == "TARGET_MINUTES" }?.content ?: "35"
            occasion = sections.firstOrNull { it.sectionKey == "OCCASION" }?.content.orEmpty()
            audience = sections.firstOrNull { it.sectionKey == "AUDIENCE" }?.content.orEmpty()
            purpose = sections.firstOrNull { it.sectionKey == "PURPOSE" }?.content.orEmpty()
            supportingPassages = sections.firstOrNull { it.sectionKey == "SUPPORTING_PASSAGES" }?.content.orEmpty()
            supportingPassageText = sections.firstOrNull { it.sectionKey == "SUPPORTING_PASSAGE_TEXT" }?.content.orEmpty()
            val knownKeys = sermonEditorFields.map { it.key }
            val savedOrder = sections.firstOrNull { it.sectionKey == "SECTION_ORDER" }?.content
                ?.split(",")?.filter { it in knownKeys }.orEmpty()
            sectionOrder = (savedOrder + knownKeys).distinct()
            sections.firstOrNull { it.sectionKey == "LEGACY_OUTLINE" }?.content?.let { legacy ->
                sectionValues = sectionValues + ("NOTES" to legacy)
            }
            workspacePreferences.edit().remove("open_draft_id").apply()
            status = if (english) "Draft opened. Continue editing." else "ረቂቁ ተከፍቷል። ማስተካከልዎን ይቀጥሉ።"
        }
    }

    LaunchedEffect(drafts) {
        val requestedId = workspacePreferences.getString("open_draft_id", null) ?: return@LaunchedEffect
        drafts.firstOrNull { it.id == requestedId }?.let(::openDraft)
    }
    LaunchedEffect(english) {
        translationId = if (english) TrustedBibleSourceRegistry.ENG_WEBU_ID else TrustedBibleSourceRegistry.AMH_FULL_ID
    }

    fun setSection(key: String, value: String, origin: String = "USER") {
        sectionValues = sectionValues + (key to value)
        sectionOrigins = sectionOrigins + (key to origin)
    }

    fun saveDraft(showMessage: Boolean = false) {
        if (title.isBlank()) return
        val now = System.currentTimeMillis()
        val id = draftId ?: UUID.randomUUID().toString()
        draftId = id
        val oldCreated = drafts.firstOrNull { it.id == id }?.createdAt ?: now
        val sectionEntities = sectionOrder.mapIndexed { index, key ->
            val field = sermonEditorFields.first { it.key == key }
            SermonDraftSectionEntity(
                draftId = id,
                sectionKey = field.key,
                title = if (english) field.titleEn else field.titleAm,
                content = sectionValues[field.key].orEmpty(),
                origin = sectionOrigins[field.key] ?: if (field.generated) "APP_SUGGESTION" else "USER",
                sortOrder = index,
                updatedAt = now
            )
        } + listOf(
            SermonDraftSectionEntity(id, "PASSAGE_TEXT", if (english) "Selected Scripture" else "የተመረጠ ጥቅስ",
                scriptureText, "SCRIPTURE", -2, now),
            SermonDraftSectionEntity(id, "TEMPLATE", "Template", selectedTemplate, "USER", -1, now),
            SermonDraftSectionEntity(id, "TRANSLATION", "Translation", translationId, "SYSTEM", -3, now),
            SermonDraftSectionEntity(id, "TARGET_MINUTES", "Target duration", targetMinutes, "USER", 20, now),
            SermonDraftSectionEntity(id, "OCCASION", "Occasion", occasion, "USER", 21, now),
            SermonDraftSectionEntity(id, "AUDIENCE", "Audience", audience, "USER", 22, now),
            SermonDraftSectionEntity(id, "PURPOSE", "Sermon purpose", purpose, "USER", 23, now),
            SermonDraftSectionEntity(id, "SUPPORTING_PASSAGES", "Supporting passages", supportingPassages, "USER", 24, now),
            SermonDraftSectionEntity(id, "SUPPORTING_PASSAGE_TEXT", "Supporting passage text", supportingPassageText, "SCRIPTURE", 26, now),
            SermonDraftSectionEntity(id, "SECTION_ORDER", "Section order", sectionOrder.joinToString(","), "USER", 25, now)
        )
        val draft = SermonDraftEntity(id, title.trim(), passage.trim(), "", oldCreated, now)
        scope.launch {
            dao.saveDraftWithSections(draft, sectionEntities)
            savedAt = now
            if (showMessage) status = if (english) "Saved on this device." else "በዚህ መሣሪያ ላይ ተቀምጧል።"
        }
    }

    LaunchedEffect(title, passage, supportingPassages, supportingPassageText, occasion, audience, purpose, sectionValues, sectionOrder, scriptureText, translationId, selectedTemplate, targetMinutes, draftId) {
        if (title.isNotBlank()) {
            delay(1000)
            saveDraft()
        }
    }

    fun loadPassage() {
        if (passage.isBlank()) {
            status = if (english) "Enter a Bible reference first." else "መጀመሪያ የመጽሐፍ ቅዱስ ማጣቀሻ ያስገቡ።"
            return
        }
        isLoadingPassage = true
        status = if (english) "Loading Scripture and study cues…" else "ጥቅሱንና የጥናት መመሪያዎችን በማዘጋጀት ላይ…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val books = bibleDao.getBookSummaries(translationId)
                val resolved = SermonStudyAssistant.resolveReference(passage, books)
                if (resolved == null) return@withContext null
                val chapterVerses = bibleDao.getChapterVerses(translationId, resolved.book.bookCode, resolved.chapter)
                val selectedVerses = chapterVerses.filter { it.verseNumber in resolved.startVerse..resolved.endVerse }
                if (selectedVerses.isEmpty()) return@withContext null
                val bookVerses = bibleDao.getVersesForBook(translationId, resolved.book.bookCode)
                val supportingText = supportingPassages.split(',', '\n')
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .mapNotNull { reference ->
                        val supporting = SermonStudyAssistant.resolveReference(reference, books)
                            ?: return@mapNotNull null
                        val rows = bibleDao.getChapterVerses(translationId, supporting.book.bookCode, supporting.chapter)
                            .filter { it.verseNumber in supporting.startVerse..supporting.endVerse }
                        if (rows.isEmpty()) null else {
                            supporting.reference() + "\n" + rows.joinToString("\n") { "${it.verseNumber}. ${it.text}" }
                        }
                    }.joinToString("\n\n")
                Triple(resolved, selectedVerses, bookVerses) to supportingText
            }
            isLoadingPassage = false
            if (result == null) {
                status = if (english) "Reference not found. Check the book name, chapter and verse range for this Bible edition."
                    else "ማጣቀሻው አልተገኘም። የመጽሐፉን ስም፣ ምዕራፍና ቁጥር ያረጋግጡ።"
            } else {
                val (passageData, supportingText) = result
                val (resolved, verses, bookVerses) = passageData
                scriptureText = verses.joinToString("\n") { "${it.verseNumber}. ${it.text}" }
                supportingPassageText = supportingText
                setSection("BOOK_EXPOSITION", SermonStudyAssistant.bookContext(resolved.book, resolved, english, bookVerses, verses), "APP_SUGGESTION")
                val characterMatches = SermonStudyAssistant.characters(verses, english)
                val characterText = if (characterMatches.isEmpty()) {
                    if (english) "No indexed character names were detected in the selected verse text. Add names manually and cite the supporting verses."
                    else "በተመረጡት ጥቅሶች ውስጥ ከተመዘገበው የገጸ ባሕርይ መዝገብ ጋር የተዛመደ ስም አልተገኘም። ስሞችንና ማስረጃ ጥቅሶችን በእጅ ያክሉ።"
                } else characterMatches.joinToString("\n") { "${it.displayName}: ${it.references.joinToString(", ")}" }
                setSection("CHARACTERS", characterText, "APP_SUGGESTION")
                val themes = SermonStudyAssistant.themeSuggestions(verses, english)
                val themeText = if (themes.isEmpty()) {
                    if (english) "No indexed theme cues were detected. Read the passage in context and add the main teachings below."
                    else "ከተመዘገቡት የጭብጥ ቃላት ጋር የተዛመደ ምልክት አልተገኘም። ክፍሉን በአውድ ያንብቡና ዋና ትምህርቶችን ያክሉ።"
                } else themes.joinToString("\n")
                setSection("MAIN_TEACHINGS", themeText, "APP_SUGGESTION")
                setSection("EXPLANATION", if (english)
                    "VERSE-BY-VERSE EXPOSITION\n\nObserve the words and grammar.\nExplain each verse in its immediate context.\nCompare supporting Scripture.\nState what the text meant to its first audience before applying it today."
                    else "ቁጥር በቁጥር ገላጭ ጥናት\n\nቃላትንና የአረፍተ ነገሩን አወቃቀር ይመርምሩ።\nእያንዳንዱን ቁጥር በቅርብ አውዱ ያብራሩ።\nተዛማጅ የመጽሐፍ ቅዱስ ጥቅሶችን ያነጻጽሩ።\nለዛሬ ከማመልከትዎ በፊት ለመጀመሪያዎቹ ተቀባዮች ምን ማለት እንደነበር ያብራሩ።", "APP_SUGGESTION")
                status = if (english) "Scripture loaded. Review every app suggestion and edit it for your message."
                    else "ጥቅሱ ተጭኗል። የመተግበሪያውን ጥቆማዎች ይመርምሩና ከመልእክትዎ ጋር እንዲስማሙ ያስተካክሉ።"
            }
        }
    }

    fun moveSection(key: String, delta: Int) {
        val from = sectionOrder.indexOf(key)
        val to = (from + delta).coerceIn(0, sectionOrder.lastIndex)
        if (from >= 0 && from != to) {
            val reordered = sectionOrder.toMutableList()
            val moved = reordered.removeAt(from)
            reordered.add(to, moved)
            sectionOrder = reordered
        }
    }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.AutoStories, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Column(Modifier.weight(1f)) {
                    Text(if (english) "Sermon Preparation Studio" else "የስብከት ዝግጅት ስቱዲዮ",
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text(if (english) "A structured, editable, offline-first preaching workspace."
                        else "በመዋቅር የተደራጀ፣ ሊስተካከል የሚችልና ከመስመር ውጭ የሚሠራ የስብከት ቦታ።",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(if (english) "MESSAGE OVERVIEW" else "የመልእክት አጠቃላይ መረጃ",
                        color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelLarge)
                    OutlinedTextField(value = title, onValueChange = { title = it }, modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (english) "Sermon title" else "የስብከት ርዕስ") }, singleLine = true)
                    OutlinedTextField(value = passage, onValueChange = { passage = it }, modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (english) "Main Bible passage (e.g. John 3:16-18)" else "ዋና የመጽሐፍ ቅዱስ ክፍል (ለምሳሌ ዮሐንስ 3:16-18)") },
                        singleLine = true)
                    OutlinedTextField(value = occasion, onValueChange = { occasion = it }, modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (english) "Occasion / service" else "የአጋጣሚ ወይም የአገልግሎት አውድ") }, singleLine = true)
                    OutlinedTextField(value = audience, onValueChange = { audience = it }, modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (english) "Intended audience" else "የታሰበው አድማጭ") }, singleLine = true)
                    OutlinedTextField(value = purpose, onValueChange = { purpose = it }, modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (english) "Sermon purpose / desired response" else "የስብከቱ ዓላማ / የሚፈለገው ምላሽ") }, minLines = 2)
                    OutlinedTextField(value = supportingPassages, onValueChange = { supportingPassages = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (english) "Supporting Bible passages (comma or new line separated)" else "ተጨማሪ የመጽሐፍ ቅዱስ ክፍሎች (በኮማ ወይም በአዲስ መስመር)") },
                        minLines = 2)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = {
                            translationId = if (translationId == TrustedBibleSourceRegistry.ENG_WEBU_ID)
                                TrustedBibleSourceRegistry.AMH_FULL_ID else TrustedBibleSourceRegistry.ENG_WEBU_ID
                        }) { Text(if (translationId == TrustedBibleSourceRegistry.ENG_WEBU_ID) "WEBU" else "አማርኛ") }
                        OutlinedButton(onClick = { selectedTemplate = "expository" }) {
                            Text(if (english) "Expository" else "ገላጭ")
                        }
                        Spacer(Modifier.weight(1f))
                        Button(onClick = { loadPassage() }, enabled = !isLoadingPassage) {
                            Text(if (isLoadingPassage) "…" else if (english) "Load passage" else "ጥቅሱን ጫን")
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (english) "SERMON APPROACH" else "የስብከት አቀራረብ",
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    sermonTemplateChoices.forEach { choice ->
                        if (selectedTemplate == choice.key) {
                            Button(onClick = { selectedTemplate = choice.key }) {
                                Text(if (english) choice.en else choice.am)
                            }
                        } else {
                            OutlinedButton(onClick = { selectedTemplate = choice.key }) {
                                Text(if (english) choice.en else choice.am)
                            }
                        }
                    }
                }
            }
        }
        if (supportingPassageText.isNotBlank()) {
            item {
                EditorSectionCard(
                    title = if (english) "SUPPORTING SCRIPTURE" else "ተጨማሪ ቅዱስ ጽሑፍ",
                    subtitle = if (english) "Loaded from the installed Bible edition" else "ከተጫነው የመጽሐፍ ቅዱስ ትርጉም የተጫነ",
                    origin = if (english) "SCRIPTURE TEXT" else "የቅዱስ ጽሑፍ",
                    icon = { Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) }
                ) { Text(supportingPassageText, style = MaterialTheme.typography.bodyMedium) }
            }
        }
        item {
            EditorSectionCard(
                title = if (english) "SELECTED SCRIPTURE" else "የተመረጠው ቅዱስ ጽሑፍ",
                subtitle = if (english) "Exact verse text from the installed Bible edition" else "ከተጫነው የመጽሐፍ ቅዱስ ትርጉም የተወሰደ ትክክለኛ ጽሑፍ",
                origin = if (english) "SCRIPTURE TEXT" else "የቅዱስ ጽሑፍ",
                icon = { Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) }
            ) {
                Text(if (scriptureText.isBlank()) {
                    if (english) "Load a passage to populate the verse text here." else "ጥቅሱን ለመሙላት የመጽሐፍ ቅዱስ ክፍል ይጫኑ።"
                } else scriptureText, style = MaterialTheme.typography.bodyMedium)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (english) "SECTION NAVIGATOR" else "የክፍል መቆጣጠሪያ",
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sectionOrder.forEachIndexed { index, key ->
                        val field = sermonEditorFields.first { it.key == key }
                        OutlinedButton(onClick = { scope.launch { listState.animateScrollToItem(index + 5) } }) {
                            Text(if (english) field.titleEn else field.titleAm, maxLines = 1)
                        }
                    }
                }
            }
        }
        items(sectionOrder, key = { it }) { fieldKey ->
            val field = sermonEditorFields.first { it.key == fieldKey }
            val generated = field.generated
            EditorSectionCard(
                title = if (english) field.titleEn else field.titleAm,
                subtitle = if (english) field.hintEn else field.hintAm,
                origin = when (sectionOrigins[field.key] ?: if (generated) "APP_SUGGESTION" else "USER") {
                    "APP_SUGGESTION" -> if (english) "APP SUGGESTION · REVIEW" else "የመተግበሪያ ጥቆማ · ይመርምሩ"
                    else -> if (english) "YOUR EDITABLE NOTES" else "የእርስዎ ማስታወሻ"
                },
                icon = {
                    Icon(
                        when (field.key) {
                            "BOOK_EXPOSITION" -> Icons.Default.MenuBook
                            "MAIN_TEACHINGS" -> Icons.Default.Lightbulb
                            else -> Icons.Default.Notes
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            ) {
                Row(horizontalArrangement = Arrangement.End) {
                    val position = sectionOrder.indexOf(field.key)
                    OutlinedButton(onClick = { moveSection(field.key, -1) }, enabled = position > 0) { Text("↑") }
                    OutlinedButton(onClick = { moveSection(field.key, 1) }, enabled = position >= 0 && position < sectionOrder.lastIndex) { Text("↓") }
                }
                OutlinedTextField(
                    value = sectionValues[field.key].orEmpty(),
                    onValueChange = { setSection(field.key, it) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(if (english) field.hintEn else field.hintAm) },
                    minLines = field.minLines
                )
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (english) "DELIVERY PLAN" else "የስብከት አቀራረብ ዕቅድ",
                        style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = targetMinutes, onValueChange = { targetMinutes = it.filter(Char::isDigit).take(3) },
                        modifier = Modifier.fillMaxWidth(), label = { Text(if (english) "Target duration (minutes)" else "የስብከት ጊዜ (ደቂቃ)") }, singleLine = true)
                    Text(if (english) "Allocate time across introduction, exposition, application and conclusion. The timing remains editable."
                        else "ጊዜውን በመግቢያ፣ በገላጭ ጥናት፣ በአተገባበርና በመደምደሚያ መካከል ያከፋፍሉ። የጊዜ ዕቅዱ ሊስተካከል ይችላል።",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { saveDraft(showMessage = true) }, enabled = title.isNotBlank()) {
                    Text(if (english) "Save sermon" else "ስብከቱን አስቀምጥ")
                }
                OutlinedButton(onClick = {
                    draftId = null
                    title = ""
                    passage = ""
                    supportingPassages = ""
                    supportingPassageText = ""
                    occasion = ""
                    audience = ""
                    purpose = ""
                    sectionOrder = sermonEditorFields.map { it.key }
                    scriptureText = ""
                    sectionValues = emptyMap()
                    sectionOrigins = emptyMap()
                    status = ""
                    savedAt = null
                }) { Text(if (english) "New sermon" else "አዲስ ስብከት") }
            }
            if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
            savedAt?.let {
                Text(if (english) "Last saved locally" else "በመሣሪያው ላይ የተቀመጠበት ጊዜ",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Text(if (english) "SAVED SERMONS" else "የተቀመጡ ስብከቶች",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        }
        items(drafts, key = { "draft-${it.id}" }) { draft ->
            Card(Modifier.fillMaxWidth().clickable { openDraft(draft) }, shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(draft.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(draft.passage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    Text(if (english) "Tap to continue" else "ለመቀጠል ይንኩ",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun EditorSectionCard(
    title: String,
    subtitle: String,
    origin: String,
    icon: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                icon()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(origin, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            content()
        }
    }
}
