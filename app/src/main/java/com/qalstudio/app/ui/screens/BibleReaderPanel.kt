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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qalstudio.app.data.local.BibleBookOption
import com.qalstudio.app.data.local.BibleDao
import com.qalstudio.app.data.local.BibleVerseEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Offline chapter reader. All navigation is backed by the installed translation
 * and the canonical book ordering stored with each verse.
 */
@Composable
fun BibleReaderPanel(
    translationId: String,
    english: Boolean,
    dao: BibleDao,
    modifier: Modifier = Modifier
) {
    var books by remember(translationId) { mutableStateOf<List<BibleBookOption>>(emptyList()) }
    var chapters by remember(translationId) { mutableStateOf<List<Int>>(emptyList()) }
    var verses by remember(translationId) { mutableStateOf<List<BibleVerseEntity>>(emptyList()) }
    var selectedBookCode by remember(translationId) { mutableStateOf<String?>(null) }
    var selectedChapter by remember(translationId) { mutableStateOf<Int?>(null) }
    var bookMenuExpanded by remember { mutableStateOf(false) }
    var chapterMenuExpanded by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }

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
        if (selectedChapter !in chapters) selectedChapter = chapters.firstOrNull()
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
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                if (verse.verseEndNumber > verse.verseNumber) "${verse.verseNumber}–${verse.verseEndNumber}" else verse.verseNumber.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(verse.text, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
}
