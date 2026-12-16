package com.qalstudio.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.qalstudio.app.data.local.BibleVerseEntity
import com.qalstudio.app.data.local.QalDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun BibleScreen(english: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dao = remember { QalDatabase.get(context).bibleDao() }
    val translations by dao.observeLicensedTranslations().collectAsState(initial = emptyList())
    var selectedTranslationId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<BibleVerseEntity>>(emptyList()) }
    var searchError by remember { mutableStateOf(false) }

    LaunchedEffect(translations) {
        if (selectedTranslationId == null) selectedTranslationId = translations.firstOrNull()?.id
    }

    LaunchedEffect(query, selectedTranslationId) {
        val translationId = selectedTranslationId
        val term = query.trim()
        if (translationId != null && term.isNotEmpty()) {
            kotlinx.coroutines.delay(250)
            val safePhrase = "\"" + term.replace("\"", "").replace("*", "").trim() + "\""
            val outcome = runCatching {
                withContext(Dispatchers.IO) { dao.searchVerses(safePhrase, translationId) }
            }
            results = outcome.getOrDefault(emptyList())
            searchError = outcome.isFailure
        } else {
            results = emptyList()
            searchError = false
        }
    }

    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        androidx.compose.material3.Icon(Icons.Default.Book, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
        Text(if (english) "Bible library" else "የመጽሐፍ ቅዱስ ቤተ መጻሕፍት", style = MaterialTheme.typography.headlineSmall)
        if (translations.isNotEmpty()) {
            Text(
                translations.joinToString(" · ") { it.displayName },
                color = MaterialTheme.colorScheme.secondary
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (english) "Search Scripture" else "መጽሐፍ ቅዱስ ፈልግ") },
                singleLine = true
            )
            if (searchError) Text(if (english) "Search could not be completed." else "ፍለጋው አልተሳካም።", color = MaterialTheme.colorScheme.error)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results, key = { it.id }) { verse ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${verse.bookName} ${verse.chapter}:${verse.verseNumber}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                            Text(verse.text)
                        }
                    }
                }
            }
        } else {
            Card {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (english) "No licensed Bible editions installed yet." else "እስካሁን ፈቃድ ያለው የመጽሐፍ ቅዱስ ትርጉም አልተጫነም።",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        if (english) "The offline reader and Ethiopic-aware full-text index are ready for editions whose distribution rights are verified. Scripture text is not bundled without permission." else "የኦፍላይን አንባቢና የጽሑፍ ፍለጋ ለስርጭት ፈቃዳቸው ለተረጋገጠ ትርጉሞች ተዘጋጅተዋል። ያለ ፈቃድ የመጽሐፍ ቅዱስ ጽሑፍ አልተካተተም።",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}