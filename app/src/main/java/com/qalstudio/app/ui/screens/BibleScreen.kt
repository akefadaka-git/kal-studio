package com.qalstudio.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qalstudio.app.data.local.BibleBookSummary
import com.qalstudio.app.data.local.BibleBootstrap
import com.qalstudio.app.data.local.BibleBootstrapResult
import com.qalstudio.app.data.local.BiblePackageImporter
import com.qalstudio.app.data.local.BibleVerseEntity
import com.qalstudio.app.data.local.ProtestantCanon66
import com.qalstudio.app.data.local.QalDatabase
import com.qalstudio.app.data.local.TrustedBibleSourceRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val amharicBookNames = mapOf(
 "GEN" to "ዘፍጥረት","EXO" to "ዘፀአት","LEV" to "ዘሌዋውያን","NUM" to "ዘኍልቍ","DEU" to "ዘዳግም",
 "JOS" to "ኢያሱ","JDG" to "መሳፍንት","RUT" to "ሩት","1SA" to "1 ሳሙኤል","2SA" to "2 ሳሙኤል",
 "1KI" to "1 ነገሥት","2KI" to "2 ነገሥት","1CH" to "1 ዜና መዋዕል","2CH" to "2 ዜና መዋዕል",
 "EZR" to "ዕዝራ","NEH" to "ነህምያ","EST" to "አስቴር","JOB" to "ኢዮብ","PSA" to "መዝሙረ ዳዊት",
 "PRO" to "ምሳሌ","ECC" to "መክብብ","SNG" to "መኃልየ መኃልይ","ISA" to "ኢሳይያስ","JER" to "ኤርምያስ",
 "LAM" to "ሰቆቃወ ኤርምያስ","EZK" to "ሕዝቅኤል","DAN" to "ዳንኤል","HOS" to "ሆሴዕ","JOL" to "ኢዩኤል",
 "AMO" to "አሞጽ","OBA" to "አብድዩ","JON" to "ዮናስ","MIC" to "ሚክያስ","NAM" to "ናሆም",
 "HAB" to "ዕንባቆም","ZEP" to "ሶፎንያስ","HAG" to "ሐጌ","ZEC" to "ዘካርያስ","MAL" to "ሚልክያስ",
 "MAT" to "ማቴዎስ","MRK" to "ማርቆስ","LUK" to "ሉቃስ","JHN" to "ዮሐንስ","ACT" to "የሐዋርያት ሥራ",
 "ROM" to "ሮሜ","1CO" to "1 ቆሮንቶስ","2CO" to "2 ቆሮንቶስ","GAL" to "ገላትያ","EPH" to "ኤፌሶን",
 "PHP" to "ፊልጵስዩስ","COL" to "ቆላስይስ","1TH" to "1 ተሰሎንቄ","2TH" to "2 ተሰሎንቄ",
 "1TI" to "1 ጢሞቴዎስ","2TI" to "2 ጢሞቴዎስ","TIT" to "ቲቶ","PHM" to "ፊልሞና","HEB" to "ዕብራውያን",
 "JAS" to "ያዕቆብ","1PE" to "1 ጴጥሮስ","2PE" to "2 ጴጥሮስ","1JN" to "1 ዮሐንስ",
 "2JN" to "2 ዮሐንስ","3JN" to "3 ዮሐንስ","JUD" to "ይሁዳ","REV" to "ራእይ"
)

private fun bookTitle(book: BibleBookSummary, english: Boolean) =
    if (english) book.bookName else amharicBookNames[book.bookCode] ?: book.bookName

private enum class BiblePage { READER, MODULES, NAVIGATOR, SEARCH, EDITIONS, SETTINGS }

@Composable
fun BibleScreen(
    english: Boolean,
    modifier: Modifier = Modifier,
    onExit: () -> Unit = {},
    onToggleLanguage: () -> Unit = {},
    onToggleTheme: () -> Unit = {}
) {
    val context = LocalContext.current
    val dao = remember { QalDatabase.get(context).bibleDao() }
    val translations by dao.observeAvailableTranslations().collectAsState(initial = emptyList())
    val bootstrap by BibleBootstrap.state.collectAsState()
    val scope = rememberCoroutineScope()

    var pageName by rememberSaveable { mutableStateOf(BiblePage.READER.name) }
    val page = runCatching { BiblePage.valueOf(pageName) }.getOrDefault(BiblePage.READER)
    var translationId by rememberSaveable { mutableStateOf<String?>(null) }
    var books by remember { mutableStateOf<List<BibleBookSummary>>(emptyList()) }
    var chapters by remember { mutableStateOf<List<Int>>(emptyList()) }
    var verses by remember { mutableStateOf<List<BibleVerseEntity>>(emptyList()) }
    var results by remember { mutableStateOf<List<BibleVerseEntity>>(emptyList()) }
    var bookCode by rememberSaveable { mutableStateOf<String?>(null) }
    var chapter by rememberSaveable { mutableIntStateOf(1) }
    var verseTarget by rememberSaveable { mutableStateOf<Int?>(null) }
    var pendingVerse by rememberSaveable { mutableStateOf<Int?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var fontSize by rememberSaveable { mutableFloatStateOf(19f) }
    var lineScale by rememberSaveable { mutableFloatStateOf(1.55f) }
    var status by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            status = if (english) "Installing Bible edition…" else "የመጽሐፍ ቅዱስ ትርጉም በመጫን ላይ…"
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { BiblePackageImporter.install(it, dao) }
                        ?: error("Unable to open Bible package")
                }
            }
            status = result.fold(
                { count -> if (english) "Installed $count verse records." else "$count ጥቅሶች ተጭነዋል።" },
                { error -> if (english) "Import failed: ${error.message}" else "መጫን አልተሳካም፦ ${error.message}" }
            )
            pageName = BiblePage.EDITIONS.name
        }
    }

    LaunchedEffect(translations) {
        if (translationId == null || translations.none { it.id == translationId }) {
            translationId = translations.firstOrNull { it.id == TrustedBibleSourceRegistry.AMH_FULL_ID }?.id
                ?: translations.firstOrNull()?.id
        }
    }
    LaunchedEffect(translationId) {
        val id = translationId
        books = if (id == null) emptyList() else withContext(Dispatchers.IO) { dao.getBookSummaries(id) }
        if (books.none { it.bookCode == bookCode }) {
            bookCode = books.firstOrNull()?.bookCode
            chapter = 1
        }
    }
    LaunchedEffect(translationId, bookCode) {
        val id = translationId
        val code = bookCode
        chapters = if (id == null || code == null) emptyList() else withContext(Dispatchers.IO) {
            dao.getChaptersForBook(id, code).map { it.chapter }
        }
        if (chapter !in chapters) chapter = chapters.firstOrNull() ?: 1
        verseTarget = null
    }
    LaunchedEffect(translationId, bookCode, chapter) {
        val id = translationId
        val code = bookCode
        verses = if (id == null || code == null) emptyList() else withContext(Dispatchers.IO) {
            dao.getChapterVerses(id, code, chapter)
        }
        verseTarget = pendingVerse?.takeIf { target -> verses.any { it.verseNumber == target } }
        pendingVerse = null
    }
    LaunchedEffect(query, translationId, page) {
        val id = translationId
        val term = query.trim()
        if (page == BiblePage.SEARCH && id != null && term.isNotEmpty()) {
            delay(250)
            val match = "\"" + term.replace("\"", "").replace("*", "") + "\""
            results = runCatching {
                withContext(Dispatchers.IO) { dao.searchVerses(match, id) }
            }.getOrDefault(emptyList())
        } else if (term.isBlank()) results = emptyList()
    }
    LaunchedEffect(verseTarget, verses) {
        val target = verseTarget ?: return@LaunchedEffect
        val index = verses.indexOfFirst { it.verseNumber == target }
        if (index >= 0) listState.animateScrollToItem(index + 1)
    }

    val selectedBook = books.firstOrNull { it.bookCode == bookCode }
    val bookIndex = books.indexOfFirst { it.bookCode == bookCode }
    val chapterCounts = books.map { it.chapterCount }
    val location = if (bookIndex >= 0) BibleLocation(bookIndex, chapter) else null

    fun openPage(destination: BiblePage) {
        pageName = destination.name
        if (destination != BiblePage.SEARCH) query = ""
    }
    fun chooseBook(book: BibleBookSummary) {
        bookCode = book.bookCode
        chapter = 1
        verseTarget = null
        pendingVerse = null
        pageName = BiblePage.READER.name
    }
    fun moveTo(next: BibleLocation?) {
        if (next == null) return
        bookCode = books.getOrNull(next.bookIndex)?.bookCode
        chapter = next.chapter
        verseTarget = null
        pendingVerse = null
    }

    Column(
        modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (bootstrap is BibleBootstrapResult.Installing) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        if (bootstrap is BibleBootstrapResult.Failed) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text((bootstrap as BibleBootstrapResult.Failed).message, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { scope.launch(Dispatchers.IO) { BibleBootstrap.install(context) } }) {
                        Text(if (english) "Retry installation" else "እንደገና ሞክር")
                    }
                }
            }
        }

        if (translations.isEmpty()) {
            Text(if (english) "No Bible edition installed." else "የተጫነ የመጽሐፍ ቅዱስ ትርጉም የለም።")
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/json")) }) {
                Text(if (english) "Import Bible edition" else "የመጽሐፍ ቅዱስ ትርጉም አስገባ")
            }
        } else {
            when (page) {
                BiblePage.READER -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = onExit, contentPadding = PaddingValues(horizontal = 6.dp)) {
                            Text("⌂", style = MaterialTheme.typography.titleLarge)
                        }
                        Text(
                            selectedBook?.let { bookTitle(it, english) } ?: if (english) "Bible" else "መጽሐፍ ቅዱስ",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        TextButton(onClick = { openPage(BiblePage.MODULES) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                            Text("☰", style = MaterialTheme.typography.titleLarge)
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        var chapterMenu by remember { mutableStateOf(false) }
                        var verseMenu by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { chapterMenu = true }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)) {
                                Text((if (english) "Chapter " else "ምዕራፍ ") + chapter + " ▾")
                            }
                            DropdownMenu(expanded = chapterMenu, onDismissRequest = { chapterMenu = false }) {
                                chapters.forEach { number ->
                                    DropdownMenuItem(
                                        text = { Text(number.toString()) },
                                        onClick = { chapter = number; verseTarget = null; chapterMenu = false }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Box {
                            OutlinedButton(onClick = { verseMenu = true }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)) {
                                Text((if (english) "Verse " else "ጥቅስ ") + (verseTarget ?: "—") + " ▾")
                            }
                            DropdownMenu(expanded = verseMenu, onDismissRequest = { verseMenu = false }) {
                                verses.forEach { verse ->
                                    DropdownMenuItem(
                                        text = { Text(verse.verseNumber.toString()) },
                                        onClick = { verseTarget = verse.verseNumber; verseMenu = false }
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(
                            onClick = { moveTo(location?.let { BibleNavigation.previousBook(chapterCounts, it) }) },
                            enabled = location?.let { BibleNavigation.previousBook(chapterCounts, it) != null } == true
                        ) { Text("≪", style = MaterialTheme.typography.titleMedium) }
                        IconButton(
                            onClick = { moveTo(location?.let { BibleNavigation.previousChapter(chapterCounts, it) }) },
                            enabled = location?.let { BibleNavigation.previousChapter(chapterCounts, it) != null } == true
                        ) { Text("‹", style = MaterialTheme.typography.titleLarge) }
                        Text(
                            if (english) "${bookIndex + 1} / ${books.size}" else "${bookIndex + 1} / ${books.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(
                            onClick = { moveTo(location?.let { BibleNavigation.nextChapter(chapterCounts, it) }) },
                            enabled = location?.let { BibleNavigation.nextChapter(chapterCounts, it) != null } == true
                        ) { Text("›", style = MaterialTheme.typography.titleLarge) }
                        IconButton(
                            onClick = { moveTo(location?.let { BibleNavigation.nextBook(chapterCounts, it) }) },
                            enabled = location?.let { BibleNavigation.nextBook(chapterCounts, it) != null } == true
                        ) { Text("≫", style = MaterialTheme.typography.titleMedium) }
                    }

                    HorizontalDivider()
                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth(),
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        item {
                            Text(
                                (selectedBook?.let { bookTitle(it, english) } ?: "") + " " + chapter,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                        items(verses, key = { "verse-" + it.id }) { verse ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable { verseTarget = verse.verseNumber }
                                    .padding(vertical = 9.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                val reference = if (verse.verseEndNumber != null)
                                    "${verse.verseNumber}-${verse.verseEndNumber}" else verse.verseNumber.toString()
                                Text(
                                    reference,
                                    modifier = Modifier.padding(end = 12.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    verse.text,
                                    fontSize = fontSize.sp,
                                    lineHeight = (fontSize * lineScale).sp,
                                    color = if (verseTarget == verse.verseNumber)
                                        MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        }
                    }
                }

                BiblePage.MODULES -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { openPage(BiblePage.READER) }) { Text("‹ " + if (english) "Reader" else "አንባቢ") }
                        Spacer(Modifier.weight(1f))
                        Text(if (english) "Bible tools" else "የመጽሐፍ ቅዱስ መሣሪያዎች", style = MaterialTheme.typography.titleLarge)
                    }
                    val modules = listOf(
                        Triple(BiblePage.NAVIGATOR, if (english) "Book navigator" else "የመጻሕፍት ዝርዝር", if (english) "Browse all 66 books" else "66ቱን መጻሕፍት ያስሱ"),
                        Triple(BiblePage.SEARCH, if (english) "Scripture search" else "የቅዱስ መጽሐፍ ፍለጋ", if (english) "Find a word or passage" else "ቃል ወይም ክፍል ይፈልጉ"),
                        Triple(BiblePage.EDITIONS, if (english) "Bible editions" else "የመጽሐፍ ቅዱስ ትርጉሞች", if (english) "Select or import translations" else "ትርጉም ይምረጡ ወይም ያስገቡ"),
                        Triple(BiblePage.SETTINGS, if (english) "Reader settings" else "የአንባቢ ቅንብሮች", if (english) "Typography and reading preferences" else "የጽሑፍና የንባብ ምርጫዎች")
                    )
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(modules) { (destination, title, description) ->
                            Card(Modifier.fillMaxWidth().clickable { openPage(destination) }) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(title, style = MaterialTheme.typography.titleMedium)
                                    Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                BiblePage.NAVIGATOR -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { openPage(BiblePage.MODULES) }) { Text("‹ " + if (english) "Tools" else "መሣሪያዎች") }
                        Spacer(Modifier.weight(1f))
                        Text(if (english) "Books" else "መጻሕፍት", style = MaterialTheme.typography.titleLarge)
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        item { Text(if (english) "OLD TESTAMENT · 39 BOOKS" else "ብሉይ ኪዳን · 39 መጻሕፍት", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
                        items(ProtestantCanon66.books.filter { it.order <= 39 }, key = { it.code }) { canonical ->
                            val summary = books.firstOrNull { it.bookCode == canonical.code }
                            BookNavigatorRow(canonical.code, canonical.name, summary, english) { summary?.let { chooseBook(it) } }
                        }
                        item { Text(if (english) "NEW TESTAMENT · 27 BOOKS" else "አዲስ ኪዳን · 27 መጻሕፍት", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp)) }
                        items(ProtestantCanon66.books.filter { it.order > 39 }, key = { it.code }) { canonical ->
                            val summary = books.firstOrNull { it.bookCode == canonical.code }
                            BookNavigatorRow(canonical.code, canonical.name, summary, english) { summary?.let { chooseBook(it) } }
                        }
                    }
                }

                BiblePage.SEARCH -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { openPage(BiblePage.MODULES) }) { Text("‹ " + if (english) "Tools" else "መሣሪያዎች") }
                        Spacer(Modifier.weight(1f))
                        Text(if (english) "Search Scripture" else "ቅዱስ መጽሐፍን ፈልግ", style = MaterialTheme.typography.titleLarge)
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(if (english) "Search words or phrases" else "ቃላትን ወይም ሐረጎችን ፈልግ") }
                    )
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(results, key = { "result-" + it.id }) { result ->
                            Card(Modifier.fillMaxWidth().clickable {
                                if (bookCode == result.bookCode && chapter == result.chapter) {
                                    verseTarget = result.verseNumber
                                } else {
                                    pendingVerse = result.verseNumber
                                    bookCode = result.bookCode
                                    chapter = result.chapter
                                }
                                pageName = BiblePage.READER.name
                            }) {
                                Column(Modifier.padding(12.dp)) {
                                    val title = books.firstOrNull { it.bookCode == result.bookCode }?.let { bookTitle(it, english) } ?: result.bookName
                                    Text("$title ${result.chapter}:${result.verseNumber}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    Text(result.text, maxLines = 4)
                                }
                            }
                        }
                        if (query.isNotBlank() && results.isEmpty()) {
                            item { Text(if (english) "No matching verses found." else "ተዛማጅ ጥቅሶች አልተገኙም።", modifier = Modifier.padding(12.dp)) }
                        }
                    }
                }

                BiblePage.EDITIONS -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { openPage(BiblePage.MODULES) }) { Text("‹ " + if (english) "Tools" else "መሣሪያዎች") }
                        Spacer(Modifier.weight(1f))
                        Text(if (english) "Bible editions" else "የመጽሐፍ ቅዱስ ትርጉሞች", style = MaterialTheme.typography.titleLarge)
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(translations, key = { it.id }) { edition ->
                            Card(Modifier.fillMaxWidth().clickable {
                                translationId = edition.id
                                bookCode = null
                                chapter = 1
                                verseTarget = null
                                pageName = BiblePage.READER.name
                            }) {
                                Column(Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(edition.displayName, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                        if (edition.id == translationId) Text(if (english) "SELECTED" else "ተመርጧል", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text(edition.languageCode.uppercase() + " · " + edition.corpusScope, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        (if (english) "Publisher: " else "አታሚ፦ ") + edition.publisher,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        (if (english) "Rights: " else "ፈቃድ፦ ") + edition.licenseName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    Button(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/json")) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (english) "Import Bible package" else "የመጽሐፍ ቅዱስ ጥቅል አስገባ") }
                }

                BiblePage.SETTINGS -> {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { openPage(BiblePage.MODULES) }) { Text("‹ " + if (english) "Tools" else "መሣሪያዎች") }
                        Spacer(Modifier.weight(1f))
                        Text(if (english) "Reader settings" else "የአንባቢ ቅንብሮች", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(if (english) "Text size" else "የጽሑፍ መጠን")
                    Text("${fontSize.toInt()} sp", style = MaterialTheme.typography.labelMedium)
                    Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 15f..30f)
                    Text(if (english) "Line spacing" else "የመስመር ክፍተት")
                    Text(String.format(java.util.Locale.ROOT, "%.2f×", lineScale), style = MaterialTheme.typography.labelMedium)
                    Slider(value = lineScale, onValueChange = { lineScale = it }, valueRange = 1.2f..2.0f)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (english) "Interface language" else "የመተግበሪያ ቋንቋ", modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = onToggleLanguage) {
                            Text(if (english) "አማርኛ" else "English")
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (english) "Appearance" else "የገጽታ ቅንብር", modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = onToggleTheme) {
                            Text(if (english) "Toggle theme" else "ገጽታ ቀይር")
                        }
                    }
                    Text(if (english) "Preview" else "ቅድመ እይታ", style = MaterialTheme.typography.titleMedium)
                    Card(Modifier.fillMaxWidth()) {
                        Text(
                            if (english) "The Lord is my shepherd; I shall not want." else "እግዚአብሔር እረኛዬ ነው፤ የሚያሳጣኝም የለም።",
                            Modifier.padding(16.dp),
                            fontSize = fontSize.sp,
                            lineHeight = (fontSize * lineScale).sp
                        )
                    }
                    TextButton(onClick = { fontSize = 19f; lineScale = 1.55f }) {
                        Text(if (english) "Reset reading settings" else "የንባብ ቅንብሮችን መልስ")
                    }
                    }
                }
            }
        }
        if (status.isNotBlank() && page == BiblePage.EDITIONS) {
            Text(status, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun BookNavigatorRow(code: String, canonicalName: String, summary: BibleBookSummary?, english: Boolean, onClick: () -> Unit) {
    val title = if (english) canonicalName else amharicBookNames[code] ?: canonicalName
    Card(Modifier.fillMaxWidth().clickable(enabled = summary != null, onClick = onClick)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                val detail = if (summary == null) {
                    if (english) "Not included in this edition" else "በዚህ ትርጉም ውስጥ አልተካተተም"
                } else if (english) {
                    "${summary.chapterCount} chapters · ${summary.verseCount} verses"
                } else {
                    "${summary.chapterCount} ምዕራፎች · ${summary.verseCount} ጥቅሶች"
                }
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (summary != null) Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}
