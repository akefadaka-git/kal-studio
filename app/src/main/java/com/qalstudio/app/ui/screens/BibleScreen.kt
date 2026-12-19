package com.qalstudio.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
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
import com.qalstudio.app.data.local.BiblePackageImporter
import com.qalstudio.app.data.local.BibleBootstrap
import com.qalstudio.app.data.local.BibleBootstrapResult
import com.qalstudio.app.data.local.BibleVerseEntity
import com.qalstudio.app.data.local.QalDatabase
import com.qalstudio.app.data.local.TrustedBibleSourceRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BibleScreen(english: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dao = remember { QalDatabase.get(context).bibleDao() }
    val translations by dao.observeAvailableTranslations().collectAsState(initial = emptyList())
    val bootstrap by BibleBootstrap.state.collectAsState()
    val scope = rememberCoroutineScope()
    var selectedTranslationId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<BibleVerseEntity>>(emptyList()) }
    var books by remember { mutableStateOf<List<BibleVerseEntity>>(emptyList()) }
    var chapters by remember { mutableStateOf<List<BibleVerseEntity>>(emptyList()) }
    var chapterVerses by remember { mutableStateOf<List<BibleVerseEntity>>(emptyList()) }
    var selectedBookCode by remember { mutableStateOf<String?>(null) }
    var selectedChapter by remember { mutableStateOf(1) }
    var status by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            status = if (english) "Installing translation…" else "ትርጉሙ በመጫን ላይ ነው…"
            val outcome = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { BiblePackageImporter.install(it, dao) }
                        ?: error("Unable to open selected Bible package.")
                }
            }
            status = outcome.fold(
                { count -> if (english) "Installed $count verse records." else "$count ጥቅሶች ተጭነዋል።" },
                { error -> if (english) "Import failed: ${error.message}" else "መጫን አልተሳካም፦ ${error.message}" }
            )
        }
    }

    LaunchedEffect(translations) {
        if (selectedTranslationId == null || translations.none { it.id == selectedTranslationId }) {
            selectedTranslationId = translations.firstOrNull { it.id == TrustedBibleSourceRegistry.AMH_FULL_ID }?.id
                ?: translations.firstOrNull()?.id
        }
    }
    LaunchedEffect(selectedTranslationId) {
        val id = selectedTranslationId
        books = if (id == null) emptyList() else withContext(Dispatchers.IO) { dao.getBooksForTranslation(id) }
        selectedBookCode = books.firstOrNull()?.bookCode
        selectedChapter = 1
    }
    LaunchedEffect(selectedTranslationId, selectedBookCode) {
        val id = selectedTranslationId
        val book = selectedBookCode
        chapters = if (id == null || book == null) emptyList() else withContext(Dispatchers.IO) {
            dao.getChaptersForBook(id, book)
        }
        if (chapters.none { it.chapter == selectedChapter }) selectedChapter = chapters.firstOrNull()?.chapter ?: 1
    }
    LaunchedEffect(selectedTranslationId, selectedBookCode, selectedChapter) {
        val id = selectedTranslationId
        val book = selectedBookCode
        chapterVerses = if (id == null || book == null) emptyList() else withContext(Dispatchers.IO) {
            dao.getChapterVerses(id, book, selectedChapter)
        }
    }
    LaunchedEffect(query, selectedTranslationId) {
        val id = selectedTranslationId
        val term = query.trim()
        if (id != null && term.isNotEmpty()) {
            delay(250)
            val match = "\"" + term.replace("\"", "").replace("*", "") + "\""
            results = runCatching { withContext(Dispatchers.IO) { dao.searchVerses(match, id) } }.getOrDefault(emptyList())
        } else results = emptyList()
    }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        androidx.compose.material3.Icon(Icons.Default.Book, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
        Text(if (english) "Bible library" else "የመጽሐፍ ቅዱስ ቤተ መጻሕፍት", style = MaterialTheme.typography.headlineSmall)
        if (bootstrap is BibleBootstrapResult.Installing) Text(if (english) "Installing complete Amharic Bible…" else "ሙሉ መጽሐፍ ቅዱስ በመጫን ላይ…")
        if (bootstrap is BibleBootstrapResult.Failed) {
            Card { Column(Modifier.padding(12.dp)) {
                Text((bootstrap as BibleBootstrapResult.Failed).message, color = MaterialTheme.colorScheme.error)
                Button(onClick = { scope.launch(Dispatchers.IO) { BibleBootstrap.install(context) } }) {
                    Text(if (english) "Retry installation" else "እንደገና ሞክር")
                }
            } }
        }
        if (translations.isEmpty()) {
            Text(if (english) "No Bible edition installed. Retry installation or import a package." else "የተጫነ ትርጉም የለም። እንደገና ይሞክሩ ወይም ጥቅል ያስገቡ።")
        } else {
            Text(if (english) "EDITIONS" else "ትርጉሞች", style = MaterialTheme.typography.labelLarge)
            translations.forEach { edition ->
                Card(Modifier.fillMaxWidth().clickable { selectedTranslationId = edition.id }) {
                    Text("${if (selectedTranslationId == edition.id) "✓ " else ""}${edition.displayName}",
                        Modifier.padding(12.dp))
                }
            }
            Text(if (english) "BOOKS · 66-book Protestant canon" else "መጻሕፍት · 66 መጻሕፍት", style = MaterialTheme.typography.labelLarge)
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = { selectedBookCode = null }) { Text(if (english) "All books" else "ሁሉም") }
                        Button(onClick = { query = "" }) { Text(if (english) "Read" else "አንብብ") }
                    }
                }
                items(books, key = { "book-${it.bookCode}" }) { book ->
                    Card(Modifier.fillMaxWidth().clickable {
                        selectedBookCode = book.bookCode
                        selectedChapter = 1
                        query = ""
                    }) {
                        Text("${if (selectedBookCode == book.bookCode) "● " else ""}${book.bookName}",
                            Modifier.padding(10.dp), color = if (selectedBookCode == book.bookCode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    }
                }
                if (selectedBookCode != null) {
                    item { Text(if (english) "CHAPTER" else "ምዕራፍ", style = MaterialTheme.typography.titleMedium) }
                    item {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            chapters.forEach { chapter ->
                                Button(onClick = { selectedChapter = chapter.chapter }) {
                                    Text(if (selectedChapter == chapter.chapter) "✓ ${chapter.chapter}" else chapter.chapter.toString())
                                }
                            }
                        }
                    }
                    item {
                        val bookName = books.firstOrNull { it.bookCode == selectedBookCode }?.bookName.orEmpty()
                        Text("$bookName $selectedChapter", style = MaterialTheme.typography.titleLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { if (selectedChapter > 1) selectedChapter-- }) { Text(if (english) "Previous" else "ቀዳሚ") }
                            Button(onClick = { if (selectedChapter < (chapters.maxOfOrNull { it.chapter } ?: 1)) selectedChapter++ }) { Text(if (english) "Next" else "ቀጣይ") }
                        }
                    }
                    items(chapterVerses, key = { "verse-${it.id}" }) { verse ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val ref = if (verse.verseEndNumber != null) "${verse.verseNumber}-${verse.verseEndNumber}" else verse.verseNumber.toString()
                                Text(ref, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                                Text(verse.text)
                            }
                        }
                    }
                }
                if (query.isNotBlank()) {
                    item { Text(if (english) "SEARCH RESULTS" else "የፍለጋ ውጤቶች", style = MaterialTheme.typography.titleMedium) }
                    items(results, key = { "result-${it.id}" }) { verse ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text("${verse.bookName} ${verse.chapter}:${verse.verseNumber}", style = MaterialTheme.typography.labelLarge)
                                Text(verse.text)
                            }
                        }
                    }
                }
            }
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                label = { Text(if (english) "Search Scripture" else "መጽሐፍ ቅዱስ ፈልግ") }, singleLine = true)
            Button(onClick = { importLauncher.launch(arrayOf("application/json", "text/json")) }) {
                Text(if (english) "Import another Bible package" else "ሌላ ትርጉም ጫን")
            }
        }
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.secondary)
    }
}
