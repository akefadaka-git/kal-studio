package com.qalstudio.app.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.compose.ui.unit.sp
import com.qalstudio.app.data.local.BibleBookSummary
import com.qalstudio.app.data.local.BibleSearchMode
import com.qalstudio.app.data.local.BibleSearchQuery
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
import org.json.JSONArray
import org.json.JSONObject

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

private data class SavedBibleSearch(val query: String, val mode: String, val scope: String, val translationId: String?)

private val searchModes = listOf(BibleSearchMode.ALL_WORDS, BibleSearchMode.ANY_WORD, BibleSearchMode.EXACT_PHRASE, BibleSearchMode.PREFIX)
private fun BibleSearchMode.label(english: Boolean) = when (this) {
    BibleSearchMode.ALL_WORDS -> if (english) "All words" else "ሁሉም ቃላት"
    BibleSearchMode.ANY_WORD -> if (english) "Any word" else "ማንኛውም ቃል"
    BibleSearchMode.EXACT_PHRASE -> if (english) "Exact phrase" else "ትክክለኛ ሐረግ"
    BibleSearchMode.PREFIX -> if (english) "Word prefix" else "የቃል መጀመሪያ"
}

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
    val localPrefs = remember { context.getSharedPreferences("qal_bible_reader", android.content.Context.MODE_PRIVATE) }

    var pageName by rememberSaveable { mutableStateOf(BiblePage.READER.name) }
    val page = runCatching { BiblePage.valueOf(pageName) }.getOrDefault(BiblePage.READER)
    var translationId by rememberSaveable { mutableStateOf(localPrefs.getString("last_read_translation_id", null)) }
    var books by remember { mutableStateOf<List<BibleBookSummary>>(emptyList()) }
    var chapters by remember { mutableStateOf<List<Int>>(emptyList()) }
    var verses by remember { mutableStateOf<List<BibleVerseEntity>>(emptyList()) }
    var results by remember { mutableStateOf<List<BibleVerseEntity>>(emptyList()) }
    var bookCode by rememberSaveable { mutableStateOf(localPrefs.getString("last_read_book_code", null)) }
    var chapter by rememberSaveable { mutableIntStateOf(localPrefs.getInt("last_read_chapter", 1).coerceAtLeast(1)) }
    var verseTarget by rememberSaveable { mutableStateOf(localPrefs.getInt("last_read_verse", 0).takeIf { it > 0 }) }
    var pendingVerse by rememberSaveable { mutableStateOf<Int?>(null) }
    var query by rememberSaveable { mutableStateOf(localPrefs.getString("last_search", "").orEmpty()) }
    var searchModeName by rememberSaveable { mutableStateOf(localPrefs.getString("search_mode", BibleSearchMode.ALL_WORDS.name) ?: BibleSearchMode.ALL_WORDS.name) }
    val searchMode = runCatching { BibleSearchMode.valueOf(searchModeName) }.getOrDefault(BibleSearchMode.ALL_WORDS)
    var searchScope by rememberSaveable { mutableStateOf(localPrefs.getString("search_scope", "ALL_BOOKS") ?: "ALL_BOOKS") }
    var totalResults by remember { mutableIntStateOf(0) }
    var searchDurationMs by remember { mutableLongStateOf(0L) }
    var searchHistory by remember { mutableStateOf(runCatching {
        val saved = JSONArray(localPrefs.getString("search_history", "[]"))
        (0 until saved.length()).mapNotNull { index ->
            val item = saved.optJSONObject(index) ?: return@mapNotNull null
            val savedQuery = item.optString("query").trim()
            if (savedQuery.isBlank()) null else SavedBibleSearch(
                savedQuery,
                item.optString("mode", BibleSearchMode.ALL_WORDS.name),
                item.optString("scope", "ALL_BOOKS"),
                item.optString("translationId").takeIf { it.isNotBlank() }
            )
        }.distinctBy { it.query.lowercase() }.take(12)
    }.getOrDefault(emptyList())) }
    var fontSize by rememberSaveable { mutableFloatStateOf(localPrefs.getFloat("reader_font_size", 19f)) }
    var lineScale by rememberSaveable { mutableFloatStateOf(localPrefs.getFloat("reader_line_scale", 1.55f)) }
    var status by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var isIndexingSearch by remember { mutableStateOf(false) }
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
    LaunchedEffect(query, translationId, page, searchModeName, searchScope, bookCode) {
        val id = translationId
        val term = query.trim()
        val match = BibleSearchQuery.toFtsExpression(term, searchMode)
        if (page == BiblePage.SEARCH && id != null && match != null) {
            val indexKey = "bible_search_index_ready_$id"
            val needsIndex = !localPrefs.getBoolean(indexKey, false)
            isSearching = true
            isIndexingSearch = needsIndex
            status = if (needsIndex) {
                if (english) "Preparing the word index for fast search…" else "ለፈጣን ፍለጋ የቃላት መዝገብ በማዘጋጀት ላይ…"
            } else {
                if (english) "Searching Scripture…" else "ቅዱስ መጽሐፍን በመፈለግ ላይ…"
            }
            delay(350)
            val started = System.nanoTime()
            val scopeBook = if (searchScope == "CURRENT_BOOK") bookCode else null
            val found = runCatching {
                withContext(Dispatchers.IO) {
                    val indexReady = if (needsIndex) runCatching {
                        dao.rebuildSearchIndex(SimpleSQLiteQuery("INSERT INTO bible_verse_search(bible_verse_search) VALUES('rebuild')"))
                        true
                    }.getOrDefault(false) else true
                    if (indexReady) localPrefs.edit().putBoolean(indexKey, true).apply()
                    val indexedCount = if (indexReady) runCatching {
                        dao.countSearchVerses(match, id, scopeBook)
                    }.getOrDefault(0) else 0
                    val indexedRows = if (indexedCount > 0) runCatching {
                        dao.searchVerses(match, id, limit = 250, bookCode = scopeBook)
                    }.getOrDefault(emptyList()) else emptyList()
                    if (indexedRows.isNotEmpty()) indexedCount to indexedRows else {
                        val terms = BibleSearchQuery.terms(term).distinct()
                        val candidates = terms.map { token ->
                            dao.searchVersesFallback(token, id, limit = 40000, bookCode = scopeBook)
                        }
                        val candidateRows = if (searchMode == BibleSearchMode.ANY_WORD) {
                            candidates.flatten().distinctBy { it.id }
                        } else {
                            val remainingIds = candidates.drop(1).map { rows -> rows.mapTo(hashSetOf()) { it.id } }
                            candidates.firstOrNull().orEmpty().filter { verse ->
                                remainingIds.all { verse.id in it }
                            }
                        }
                        val matched = candidateRows.filter { verse ->
                            BibleSearchQuery.fallbackMatches(verse.text, term, searchMode)
                        }.sortedWith(compareBy({ it.bookOrder }, { it.chapter }, { it.verseNumber }))
                        matched.size to matched.take(250)
                    }
                }
            }
            searchDurationMs = (System.nanoTime() - started) / 1_000_000L
            isSearching = false
            isIndexingSearch = false
            if (found.isSuccess) {
                totalResults = found.getOrThrow().first
                results = found.getOrThrow().second
                status = if (results.isEmpty()) {
                    if (english) "No matches for “$term”. Check the selected Bible edition or try a shorter word."
                    else "“$term” አልተገኘም። የተመረጠውን ትርጉም ያረጋግጡ ወይም አጭር ቃል ይሞክሩ።"
                } else ""
                localPrefs.edit().putString("last_search", term).putString("search_mode", searchModeName)
                    .putString("search_scope", searchScope).apply()
                val savedSearch = SavedBibleSearch(term, searchModeName, searchScope, id)
                searchHistory = (listOf(savedSearch) + searchHistory.filterNot { it.query.equals(term, true) }).take(12)
                val historyJson = JSONArray().apply {
                    searchHistory.forEach { entry ->
                        put(JSONObject().put("query", entry.query).put("mode", entry.mode)
                            .put("scope", entry.scope).put("translationId", entry.translationId ?: ""))
                    }
                }
                localPrefs.edit().putString("search_history", historyJson.toString()).apply()
            } else {
                totalResults = 0
                results = emptyList()
                status = found.exceptionOrNull()?.message ?: "Search could not be completed."
            }
        } else if (term.isBlank() || match == null) {
            isSearching = false
            isIndexingSearch = false
            status = ""
            results = emptyList()
            totalResults = 0
            searchDurationMs = 0L
        }
    }
    LaunchedEffect(fontSize, lineScale) {
        localPrefs.edit().putFloat("reader_font_size", fontSize).putFloat("reader_line_scale", lineScale).apply()
    }
    LaunchedEffect(listState, translationId, bookCode, chapter, verses) {
        val id = translationId
        val code = bookCode
        if (id != null && code != null && verses.isNotEmpty()) {
            snapshotFlow { listState.firstVisibleItemIndex }.collect { visibleIndex ->
                val currentVerse = verses.getOrNull((visibleIndex - 1).coerceAtLeast(0)) ?: verses.first()
                localPrefs.edit()
                    .putString("last_read_translation_id", id)
                    .putString("last_read_book_code", code)
                    .putString("last_read_book_name", currentVerse.bookName)
                    .putInt("last_read_chapter", chapter)
                    .putInt("last_read_verse", currentVerse.verseNumber)
                    .putLong("last_read_at", System.currentTimeMillis())
                    .apply()
            }
        }
    }
    LaunchedEffect(verseTarget, verses) {
        val target = verseTarget ?: return@LaunchedEffect
        val index = verses.indexOfFirst { it.verseNumber == target }
        if (index >= 0) listState.animateScrollToItem(index + 1)
    }

    val useEnglishBookNames = english || translations.firstOrNull { it.id == translationId }?.languageCode == "en"
    val selectedBook = books.firstOrNull { it.bookCode == bookCode }
    val bookIndex = books.indexOfFirst { it.bookCode == bookCode }
    val chapterCounts = books.map { it.chapterCount }
    val location = if (bookIndex >= 0) BibleLocation(bookIndex, chapter) else null

    fun openPage(destination: BiblePage) {
        pageName = destination.name
    }

    BackHandler(enabled = true) {
        when (page) {
            BiblePage.READER -> onExit()
            BiblePage.MODULES -> openPage(BiblePage.READER)
            else -> openPage(BiblePage.MODULES)
        }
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
                            selectedBook?.let { bookTitle(it, useEnglishBookNames) } ?: if (english) "Bible" else "መጽሐፍ ቅዱስ",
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
                                (selectedBook?.let { bookTitle(it, useEnglishBookNames) } ?: "") + " " + chapter,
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
                            BookNavigatorRow(canonical.code, canonical.name, summary, useEnglishBookNames) { summary?.let { chooseBook(it) } }
                        }
                        item { Text(if (english) "NEW TESTAMENT · 27 BOOKS" else "አዲስ ኪዳን · 27 መጻሕፍት", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp)) }
                        items(ProtestantCanon66.books.filter { it.order > 39 }, key = { it.code }) { canonical ->
                            val summary = books.firstOrNull { it.bookCode == canonical.code }
                            BookNavigatorRow(canonical.code, canonical.name, summary, useEnglishBookNames) { summary?.let { chooseBook(it) } }
                        }
                    }
                }

                BiblePage.SEARCH -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { openPage(BiblePage.MODULES) }) { Text("‹ " + if (english) "Tools" else "መሣሪያዎች") }
                        Spacer(Modifier.weight(1f))
                        Text(if (english) "Search Scripture" else "ቅዱስ መጽሐፍን ፈልግ", style = MaterialTheme.typography.titleLarge)
                    }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (english) "SEARCH THE BIBLE" else "መጽሐፍ ቅዱስን ፈልግ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(if (english) "Search words or phrases" else "ቃላትን ወይም ሐረጎችን ፈልግ") },
                        trailingIcon = {
                            if (query.isNotEmpty()) TextButton(onClick = { query = ""; localPrefs.edit().remove("last_search").apply() }) {
                                Text(if (english) "Clear" else "አጽዳ")
                            }
                        }
                            )
                        }
                    }
                    var modeMenu by remember { mutableStateOf(false) }
                    var scopeMenu by remember { mutableStateOf(false) }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (english) "SEARCH FILTERS" else "የፍለጋ ማጣሪያዎች", style = MaterialTheme.typography.labelLarge)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            OutlinedButton(onClick = { modeMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(searchMode.label(english), maxLines = 1)
                            }
                            DropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                                searchModes.forEach { mode ->
                                    DropdownMenuItem(text = { Text(mode.label(english)) }, onClick = {
                                        searchModeName = mode.name
                                        modeMenu = false
                                    })
                                }
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            OutlinedButton(onClick = { scopeMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (searchScope == "CURRENT_BOOK") (if (english) "This book" else "ይህ መጽሐፍ") else (if (english) "All books" else "ሁሉም መጻሕፍት"), maxLines = 1)
                            }
                            DropdownMenu(expanded = scopeMenu, onDismissRequest = { scopeMenu = false }) {
                                DropdownMenuItem(text = { Text(if (english) "All books" else "ሁሉም መጻሕፍት") }, onClick = { searchScope = "ALL_BOOKS"; scopeMenu = false })
                                DropdownMenuItem(text = { Text(if (english) "Current book" else "ይህ መጽሐፍ") }, onClick = { searchScope = "CURRENT_BOOK"; scopeMenu = false })
                            }
                            }
                            }
                        }
                    }
                    if (isSearching) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(
                            if (isIndexingSearch) {
                                if (english) "Building a one-time full-text index of every word in this Bible edition. Search will be faster afterwards."
                                else "በዚህ የመጽሐፍ ቅዱስ ትርጉም ያሉትን ሁሉንም ቃላት ለአንድ ጊዜ ፈጣን ፍለጋ በመዝገብ ላይ ነው። ከዚያ በኋላ ፍለጋው ፈጣን ይሆናል።"
                            } else {
                                if (english) "Searching the indexed Bible text…" else "በተዘጋጀው የቃላት መዝገብ ውስጥ በመፈለግ ላይ…"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (query.isNotBlank() && !isSearching) {
                        Text(
                            if (english) "${totalResults} matches · showing ${results.size} · ${searchDurationMs} ms"
                            else "${totalResults} ውጤቶች · ${results.size} ታይተዋል · ${searchDurationMs} ሚሴ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (status.isNotBlank() && !isSearching) {
                        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    if (searchHistory.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (english) "Recent searches" else "የቅርብ ጊዜ ፍለጋዎች", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                            TextButton(onClick = {
                                searchHistory = emptyList()
                                localPrefs.edit().remove("search_history").apply()
                            }) { Text(if (english) "Clear history" else "ታሪክ አጽዳ") }
                        }
                        searchHistory.take(5).forEach { savedSearch ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = {
                                    query = savedSearch.query
                                    searchModeName = savedSearch.mode
                                    searchScope = savedSearch.scope
                                    savedSearch.translationId?.let { translationId = it }
                                }, modifier = Modifier.weight(1f)) {
                                    Text(savedSearch.query, maxLines = 1)
                                }
                                TextButton(onClick = {
                                    searchHistory = searchHistory.filterNot { it == savedSearch }
                                    val historyJson = JSONArray().apply {
                                        searchHistory.forEach { entry ->
                                            put(JSONObject().put("query", entry.query).put("mode", entry.mode)
                                                .put("scope", entry.scope).put("translationId", entry.translationId ?: ""))
                                        }
                                    }
                                    localPrefs.edit().putString("search_history", historyJson.toString()).apply()
                                }) { Text("×") }
                            }
                        }
                    }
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
                                    val title = books.firstOrNull { it.bookCode == result.bookCode }?.let { bookTitle(it, useEnglishBookNames) } ?: result.bookName
                                    Text("$title ${result.chapter}:${result.verseNumber}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    Text(result.text, maxLines = 4)
                                }
                            }
                        }
                        if (query.isNotBlank() && results.isEmpty()) {
                            item { Text(if (english) "No matching verses found. Try another search mode or clear the book filter." else "ተዛማጅ ጥቅሶች አልተገኙም። የፍለጋ አይነቱን ወይም የመጽሐፍ ማጣሪያውን ይቀይሩ።", modifier = Modifier.padding(12.dp)) }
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
                    Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 15f..30f, steps = 14)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf(16f, 19f, 22f, 26f).forEach { preset ->
                            FilterChip(
                                selected = fontSize.toInt() == preset.toInt(),
                                onClick = { fontSize = preset },
                                label = { Text(preset.toInt().toString()) }
                            )
                        }
                    }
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
