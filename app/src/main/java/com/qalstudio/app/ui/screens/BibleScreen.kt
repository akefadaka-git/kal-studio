package com.qalstudio.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.qalstudio.app.data.local.ProtestantCanon66
import com.qalstudio.app.data.local.BiblePackageImporter
import com.qalstudio.app.data.local.BibleVerseEntity
import com.qalstudio.app.data.local.QalDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BibleScreen(english: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val database = remember { QalDatabase.get(context) }
    val dao = database.bibleDao()
    val studyDao = database.bibleStudyDao()
    val translations by dao.observeAvailableTranslations().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var selectedTranslationId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<BibleVerseEntity>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var bundledImportRunning by remember { mutableStateOf(false) }
    var bundledImportFailed by remember { mutableStateOf(false) }

    suspend fun installBundledEdition() {
        bundledImportRunning = true
        bundledImportFailed = false
        status = if (english) "Installing the bundled Amharic New Testament…" else "የተካተተው የአማርኛ አዲስ ኪዳን በመጫን ላይ…"
        try {
            withContext(Dispatchers.IO) {
                context.assets.open("bibles/amh_1962_nt.json").use { stream ->
                    BiblePackageImporter.install(stream, dao)
                }
                val stored = dao.getVersesForTranslation(BiblePackageImporter.AMH_1962_NT_ID)
                val bookCount = stored.map { it.bookCode }.toSet().size
                check(stored.size == BiblePackageImporter.EXPECTED_AMH_1962_NT_VERSES) {
                    "Database verification failed: expected ${BiblePackageImporter.EXPECTED_AMH_1962_NT_VERSES} verses, found ${stored.size}."
                }
                check(bookCount == BiblePackageImporter.EXPECTED_AMH_1962_NT_BOOKS) {
                    "Database verification failed: expected 27 New Testament books, found $bookCount."
                }
                check(dao.getTranslation(BiblePackageImporter.AMH_1962_NT_ID) != null) {
                    "Database verification failed: translation metadata was not saved."
                }
            }
            status = if (english) "Amharic New Testament installed and verified: 27 books, 7,369 verses." else "የአማርኛ አዲስ ኪዳን ተጭኖ ተረጋግጧል፦ 27 መጻሕፍት፣ 7,369 ጥቅሶች።"
        } catch (error: Exception) {
            bundledImportFailed = true
            status = if (english) "Automatic Bible installation failed: ${error.message ?: error.javaClass.simpleName}" else "ራስ-ሰር የመጽሐፍ ቅዱስ ጭነት አልተሳካም፦ ${error.message ?: error.javaClass.simpleName}"
            android.util.Log.e("QAL_BIBLE", "Bundled AMH_1962_NT installation or database verification failed.", error)
        } finally {
            bundledImportRunning = false
        }
    }

    LaunchedEffect(Unit) {
        val needsInstall = withContext(Dispatchers.IO) {
            val verses = dao.getVersesForTranslation(BiblePackageImporter.AMH_1962_NT_ID)
            val installedEdition = dao.getTranslation(BiblePackageImporter.AMH_1962_NT_ID)
            verses.size != BiblePackageImporter.EXPECTED_AMH_1962_NT_VERSES ||
                verses.map { it.bookCode }.toSet().size != BiblePackageImporter.EXPECTED_AMH_1962_NT_BOOKS ||
                installedEdition?.displayName != BiblePackageImporter.AMH_1962_NT_DISPLAY_NAME ||
                installedEdition?.printedEdition != BiblePackageImporter.AMH_1962_NT_PRINTED_EDITION
        }
        if (needsInstall) installBundledEdition()
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                status = if (english) "Installing translation…" else "ትርጉሙ በመጫን ላይ ነው…"
                val outcome = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BiblePackageImporter.install(stream, dao)
                        } ?: error("Unable to open selected Bible package.")
                    }
                }
                status = outcome.fold(
                    onSuccess = { count ->
                        if (english) "Installed $count verses." else "$count ጥቅሶች ተጭነዋል።"
                    },
                    onFailure = { error ->
                        if (english) "Import failed: ${error.message}" else "መጫን አልተሳካም፦ ${error.message}"
                    }
                )
            }
        }
    }

    LaunchedEffect(translations) {
        if (selectedTranslationId == null) selectedTranslationId = translations.firstOrNull()?.id
    }

    LaunchedEffect(query, selectedTranslationId) {
        val translationId = selectedTranslationId
        val term = query.trim()
        if (translationId != null && term.isNotEmpty()) {
            kotlinx.coroutines.delay(250)
            val match = "\"" + term.replace("\"", "").replace("*", "") + "\""
            val outcome = runCatching {
                withContext(Dispatchers.IO) { dao.searchVerses(match, translationId) }
            }
            results = outcome.getOrDefault(emptyList())
            if (outcome.isFailure) status = if (english) "Search syntax error." else "የፍለጋ ቅርጽ ስህተት።"
        } else results = emptyList()
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        androidx.compose.material3.Icon(Icons.Default.Book, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
        Text(if (english) "Bible library" else "የመጽሐፍ ቅዱስ ቤተ መጻሕፍት", style = MaterialTheme.typography.headlineSmall)
        Button(onClick = { importLauncher.launch(arrayOf("application/json", "text/json")) }) {
            Text(if (translations.isEmpty()) { if (english) "Import Bible package" else "የመጽሐፍ ቅዱስ ጥቅል ጫን" } else { if (english) "Import another translation" else "ሌላ ትርጉም ጫን" })
        }
        if (translations.isEmpty()) {
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (english) "No Bible editions installed yet." else "እስካሁን ምንም የመጽሐፍ ቅዱስ ትርጉም አልተጫነም።", style = MaterialTheme.typography.titleMedium)
                    Text(status.ifBlank { if (english) "Preparing the bundled Amharic New Testament…" else "የተካተተው የአማርኛ አዲስ ኪዳን በመዘጋጀት ላይ…" }, color = if (bundledImportFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary)
                    if (bundledImportFailed) {
                        Button(enabled = !bundledImportRunning, onClick = { scope.launch { installBundledEdition() } }) {
                            Text(if (english) "Retry installation" else "እንደገና ለመጫን ሞክር")
                        }
                    }
                    Text(
                        if (english) "Kal Studio follows the standard 66-book Protestant canon. The available AMH_1962 package is only the New Testament, not a complete Bible." else "Kal Studio መደበኛውን 66 መጻሕፍት ያለውን የፕሮቴስታንት ቀኖና ይከተላል። ያለው AMH_1962 ጥቅል አዲስ ኪዳንን ብቻ ይዟል፤ ሙሉ መጽሐፍ ቅዱስ አይደለም።",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Text(if (english) "SELECT EDITION" else "ትርጉም ምረጥ", style = MaterialTheme.typography.labelLarge)
            translations.forEach { edition ->
                Card(Modifier.fillMaxWidth().clickable { selectedTranslationId = edition.id }) {
                    Text(
                        "${if (selectedTranslationId == edition.id) "✓ " else ""}${edition.displayName} · ${edition.languageCode}",
                        Modifier.padding(12.dp),
                        color = if (selectedTranslationId == edition.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Text(if (english) "Standard Protestant canon · 66 books (39 OT, 27 NT)" else "መደበኛ የፕሮቴስታንት ቀኖና · 66 መጻሕፍት (39 ብሉይ፣ 27 አዲስ ኪዳን)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val selectedEdition = translations.firstOrNull { it.id == selectedTranslationId }
            if (selectedEdition != null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (english) "SOURCE & COPYRIGHT" else "ምንጭና የቅጂ መብት", style = MaterialTheme.typography.labelLarge)
                        Text(if (selectedEdition.rightsVerified) "Published permission: non-commercial use with the complete copyright notice." else "Rights for this imported package have not been verified.", style = MaterialTheme.typography.bodySmall, color = if (selectedEdition.rightsVerified) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error)
                        if (selectedEdition.publisher.isNotBlank()) Text("Publisher: ${selectedEdition.publisher}")
                        if (selectedEdition.printedEdition.isNotBlank()) Text("Printed edition: ${selectedEdition.printedEdition}")
                        if (selectedEdition.digitalRevision.isNotBlank()) Text("Digital revision: ${selectedEdition.digitalRevision}")
                        if (selectedEdition.corpusScope.isNotBlank()) Text("Corpus: ${selectedEdition.corpusScope}")
                        if (selectedEdition.sourceArchive.isNotBlank()) Text("Source archive: ${selectedEdition.sourceArchive}", style = MaterialTheme.typography.bodySmall)
                        if (selectedEdition.licenseUrl.isNotBlank()) Text("Rights statement: ${selectedEdition.licenseUrl}", style = MaterialTheme.typography.bodySmall)
                        if (selectedEdition.sourceArchiveSha256.isNotBlank()) Text("Source archive SHA-256: ${selectedEdition.sourceArchiveSha256}", style = MaterialTheme.typography.bodySmall)
                        if (selectedEdition.copyrightNotice.isNotBlank()) Text(selectedEdition.copyrightNotice, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (selectedTranslationId == "AMH_1962_NT") {
                Text(if (english) "This installed Amharic edition contains the New Testament only; the Old Testament is not yet included." else "ይህ የተጫነው የአማርኛ እትም አዲስ ኪዳንን ብቻ ይዟል፤ ብሉይ ኪዳን ገና አልተካተተም።", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            selectedTranslationId?.let { translationId ->
                BibleReaderPanel(
                    translationId = translationId,
                    english = english,
                    dao = dao,
                    studyDao = studyDao,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (english) "Search Scripture" else "መጽሐፍ ቅዱስ ፈልግ") },
                singleLine = true
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                results.forEach { verse ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${verse.bookName} ${verse.chapter}:${verse.verseNumber}" + if (verse.verseEndNumber > verse.verseNumber) "–${verse.verseEndNumber}" else "", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                            Text(verse.text)
                        }
                    }
                }
            }
        }
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.secondary)
    }
}