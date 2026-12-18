package com.qalstudio.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qalstudio.app.data.local.BibleBookOption
import com.qalstudio.app.data.local.BibleBookmarkEntity
import com.qalstudio.app.data.local.BibleDao
import com.qalstudio.app.data.local.BibleHighlightEntity
import com.qalstudio.app.data.local.BibleStudyDao
import com.qalstudio.app.data.local.BibleStudyNoteEntity
import com.qalstudio.app.data.local.BibleVerseEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Offline chapter reader and verse-level study actions. All annotations are
 * persisted locally and remain attached to stable translation/book references.
 */
@Composable
fun BibleReaderPanel(
    translationId: String,
    english: Boolean,
    dao: BibleDao,
    studyDao: BibleStudyDao,
    modifier: Modifier = Modifier
) {
    var books by remember(translationId) { mutableStateOf<List<BibleBookOption>>(emptyList()) }
    var chapters by remember(translationId) { mutableStateOf<List<Int>>(emptyList()) }
    var verses by remember(translationId) { mutableStateOf<List<BibleVerseEntity>>(emptyList()) }
    var selectedBookCode by remember(translationId) { mutableStateOf<String?>(null) }
    var selectedChapter by remember(translationId) { mutableStateOf<Int?>(null) }
    var bookMenuExpanded by remember { mutableStateOf(false) }
    var chapterMenuExpanded by remember { mutableStateOf(false) }
    var activeVerse by remember { mutableStateOf<BibleVerseEntity?>(null) }
    var noteVerse by remember { mutableStateOf<BibleVerseEntity?>(null) }
    var noteTitle by remember { mutableStateOf("") }
    var noteContent by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(translationId) {
        loading = true
        books = withContext(Dispatchers.IO) { dao.getBooks(translationId) }
        if (books.none { it.bookCode == selectedBookCode }) {
            selectedBookCode = books.firstOrNull()?.bookCode
        }
        loading = false
    }

    LaunchedEffect(translationId, selectedBookCode) {
        val bookCode = selectedBookCode ?: return@LaunchedEffect
        chapters = withContext(Dispatchers.IO) { dao.getChapters(translationId, bookCode) }
        if (selectedChapter == null || selectedChapter !in chapters) selectedChapter = chapters.firstOrNull()
    }

    LaunchedEffect(translationId, selectedBookCode, selectedChapter) {
        val bookCode = selectedBookCode ?: return@LaunchedEffect
        val chapter = selectedChapter ?: return@LaunchedEffect
        loading = true
        verses = withContext(Dispatchers.IO) { dao.getChapter(translationId, bookCode, chapter) }
        loading = false
    }

    val selectedBook = books.firstOrNull { it.bookCode == selectedBookCode }
    val chapterIndex = chapters.indexOf(selectedChapter)

    Card(modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (english) "READ SCRIPTURE" else "ቃሉን አንብብ",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { bookMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = books.isNotEmpty()
                    ) {
                        Text(selectedBook?.bookName ?: if (english) "Select book" else "መጽሐፍ ምረጥ", maxLines = 1)
                    }
                    DropdownMenu(
                        expanded = bookMenuExpanded,
                        onDismissRequest = { bookMenuExpanded = false },
                        modifier = Modifier.heightIn(max = 360.dp)
                    ) {
                        books.forEach { book ->
                            DropdownMenuItem(
                                text = { Text(book.bookName) },
                                onClick = {
                                    selectedBookCode = book.bookCode
                                    selectedChapter = null
                                    bookMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                Box {
                    OutlinedButton(
                        onClick = { chapterMenuExpanded = true },
                        enabled = chapters.isNotEmpty()
                    ) {
                        Text(selectedChapter?.let { if (english) "Ch. $it" else "ምዕ. $it" }
                            ?: if (english) "Chapter" else "ምዕራፍ")
                    }
                    DropdownMenu(
                        expanded = chapterMenuExpanded,
                        onDismissRequest = { chapterMenuExpanded = false },
                        modifier = Modifier.heightIn(max = 360.dp)
                    ) {
                        chapters.forEach { chapter ->
                            DropdownMenuItem(
                                text = { Text(if (english) "Chapter $chapter" else "ምዕራፍ $chapter") },
                                onClick = {
                                    selectedChapter = chapter
                                    chapterMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { if (chapterIndex > 0) selectedChapter = chapters[chapterIndex - 1] },
                    enabled = chapterIndex > 0,
                    modifier = Modifier.weight(1f)
                ) { Text(if (english) "Previous" else "ቀዳሚ") }
                Button(
                    onClick = { if (chapterIndex >= 0 && chapterIndex < chapters.lastIndex) selectedChapter = chapters[chapterIndex + 1] },
                    enabled = chapterIndex >= 0 && chapterIndex < chapters.lastIndex,
                    modifier = Modifier.weight(1f)
                ) { Text(if (english) "Next chapter" else "ቀጣይ ምዕራፍ") }
            }
            Text(
                selectedBook?.let { book ->
                    selectedChapter?.let { chapter -> "${book.bookName} $chapter" }
                } ?: if (english) "No chapters are available in this edition." else "በዚህ ትርጉም ውስጥ ምዕራፎች አልተገኙም።",
                style = MaterialTheme.typography.titleMedium
            )
            if (loading) {
                Text(if (english) "Loading chapter…" else "ምዕራፉን በመጫን ላይ…", color = MaterialTheme.colorScheme.secondary)
            } else if (verses.isEmpty()) {
                Text(
                    if (english) "Choose a book and chapter to begin reading." else "ለማንበብ መጽሐፍና ምዕራፍ ይምረጡ።",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(verses, key = { it.id }) { verse ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    if (verse.verseEndNumber > verse.verseNumber) "${verse.verseNumber}–${verse.verseEndNumber}" else verse.verseNumber.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(verse.text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            }
                            Box {
                                TextButton(onClick = { activeVerse = verse }) {
                                    Text(if (english) "Study this verse" else "ይህን ጥቅስ አጥና")
                                }
                                DropdownMenu(
                                    expanded = activeVerse?.id == verse.id,
                                    onDismissRequest = { activeVerse = null }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(if (english) "Add bookmark" else "ዕልባት ጨምር") },
                                        onClick = {
                                            activeVerse = null
                                            scope.launch {
                                                val outcome = runCatching {
                                                    withContext(Dispatchers.IO) {
                                                        studyDao.saveBookmark(
                                                            BibleBookmarkEntity(
                                                                id = UUID.randomUUID().toString(),
                                                                translationId = translationId,
                                                                bookCode = verse.bookCode,
                                                                bookName = verse.bookName,
                                                                bookOrder = verse.bookOrder,
                                                                chapter = verse.chapter,
                                                                verseNumber = verse.verseNumber,
                                                                verseEndNumber = verse.verseEndNumber,
                                                                label = "${verse.bookName} ${verse.chapter}:${verse.verseNumber}",
                                                                createdAt = System.currentTimeMillis()
                                                            )
                                                        )
                                                    }
                                                }
                                                feedback = outcome.fold(
                                                    onSuccess = { if (english) "Bookmark saved to your library." else "ዕልባቱ በቤተ መጻሕፍትዎ ተቀምጧል።" },
                                                    onFailure = { if (english) "Could not save bookmark." else "ዕልባቱን ማስቀመጥ አልተቻለም።" }
                                                )
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (english) "Highlight yellow" else "በቢጫ አድምቅ") },
                                        onClick = {
                                            activeVerse = null
                                            scope.launch {
                                                val outcome = runCatching {
                                                    withContext(Dispatchers.IO) {
                                                        studyDao.saveHighlight(
                                                            BibleHighlightEntity(
                                                                id = UUID.randomUUID().toString(),
                                                                translationId = translationId,
                                                                bookCode = verse.bookCode,
                                                                bookName = verse.bookName,
                                                                bookOrder = verse.bookOrder,
                                                                chapter = verse.chapter,
                                                                verseNumber = verse.verseNumber,
                                                                verseEndNumber = verse.verseEndNumber,
                                                                colorKey = "yellow",
                                                                createdAt = System.currentTimeMillis()
                                                            )
                                                        )
                                                    }
                                                }
                                                feedback = outcome.fold(
                                                    onSuccess = { if (english) "Highlight saved to your library." else "ማድመቂያው ተቀምጧል።" },
                                                    onFailure = { if (english) "Could not save highlight." else "ማድመቂያውን ማስቀመጥ አልተቻለም።" }
                                                )
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (english) "Write study note" else "የጥናት ማስታወሻ ጻፍ") },
                                        onClick = {
                                            activeVerse = null
                                            noteVerse = verse
                                            noteTitle = "${verse.bookName} ${verse.chapter}:${verse.verseNumber}"
                                            noteContent = ""
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (feedback.isNotBlank()) {
                Text(feedback, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
        }
    }

    val selectedNoteVerse = noteVerse
    if (selectedNoteVerse != null) {
        AlertDialog(
            onDismissRequest = { noteVerse = null },
            title = { Text(if (english) "Study note" else "የጥናት ማስታወሻ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it },
                        label = { Text(if (english) "Title" else "ርዕስ") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = noteContent,
                        onValueChange = { noteContent = it },
                        label = { Text(if (english) "Your notes" else "ማስታወሻዎ") },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = noteContent.isNotBlank(),
                    onClick = {
                        val now = System.currentTimeMillis()
                        scope.launch {
                            val outcome = runCatching {
                                withContext(Dispatchers.IO) {
                                    studyDao.saveNote(
                                        BibleStudyNoteEntity(
                                            id = UUID.randomUUID().toString(),
                                            translationId = translationId,
                                            bookCode = selectedNoteVerse.bookCode,
                                            bookName = selectedNoteVerse.bookName,
                                            bookOrder = selectedNoteVerse.bookOrder,
                                            chapter = selectedNoteVerse.chapter,
                                            verseNumber = selectedNoteVerse.verseNumber,
                                            verseEndNumber = selectedNoteVerse.verseEndNumber,
                                            title = noteTitle.ifBlank { "${selectedNoteVerse.bookName} ${selectedNoteVerse.chapter}:${selectedNoteVerse.verseNumber}" },
                                            content = noteContent,
                                            createdAt = now,
                                            updatedAt = now
                                        )
                                    )
                                }
                            }
                            feedback = outcome.fold(
                                onSuccess = { if (english) "Study note saved to your library." else "የጥናት ማስታወሻው ተቀምጧል።" },
                                onFailure = { if (english) "Could not save study note." else "የጥናት ማስታወሻውን ማስቀመጥ አልተቻለም።" }
                            )
                            noteVerse = null
                        }
                    }
                ) { Text(if (english) "Save note" else "አስቀምጥ") }
            },
            dismissButton = {
                TextButton(onClick = { noteVerse = null }) {
                    Text(if (english) "Cancel" else "ሰርዝ")
                }
            }
        )
    }
}
