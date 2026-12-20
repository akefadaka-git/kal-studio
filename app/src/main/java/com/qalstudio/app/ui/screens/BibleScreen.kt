package com.qalstudio.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qalstudio.app.data.local.BibleBookSummary
import com.qalstudio.app.data.local.BibleBootstrap
import com.qalstudio.app.data.local.BibleBootstrapResult
import com.qalstudio.app.data.local.BiblePackageImporter
import com.qalstudio.app.data.local.BibleVerseEntity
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

@Composable
fun BibleScreen(english: Boolean, modifier: Modifier = Modifier) {
 val context = LocalContext.current
 val dao = remember { QalDatabase.get(context).bibleDao() }
 val translations by dao.observeAvailableTranslations().collectAsState(initial = emptyList())
 val bootstrap by BibleBootstrap.state.collectAsState()
 val scope = rememberCoroutineScope()
 var translationId by remember { mutableStateOf<String?>(null) }
 var books by remember { mutableStateOf<List<BibleBookSummary>>(emptyList()) }
 var chapters by remember { mutableStateOf<List<Int>>(emptyList()) }
 var verses by remember { mutableStateOf<List<BibleVerseEntity>>(emptyList()) }
 var results by remember { mutableStateOf<List<BibleVerseEntity>>(emptyList()) }
 var bookCode by remember { mutableStateOf<String?>(null) }
 var chapter by remember { mutableIntStateOf(1) }
 var verseTarget by remember { mutableStateOf<Int?>(null) }
 var pendingVerse by remember { mutableStateOf<Int?>(null) }
 var navigator by remember { mutableStateOf(false) }
 var searchOpen by remember { mutableStateOf(false) }
 var query by remember { mutableStateOf("") }
 var overflowOpen by remember { mutableStateOf(false) }
 var editionOpen by remember { mutableStateOf(false) }
 var chapterOpen by remember { mutableStateOf(false) }
 var verseOpen by remember { mutableStateOf(false) }
 var status by remember { mutableStateOf("") }
 val listState = rememberLazyListState()

 val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
  if (uri != null) scope.launch {
   status = if (english) "Installing translation…" else "ትርጉሙ በመጫን ላይ ነው…"
   val result = runCatching {
    withContext(Dispatchers.IO) {
     context.contentResolver.openInputStream(uri)?.use { BiblePackageImporter.install(it, dao) }
      ?: error("Unable to open Bible package")
    }
   }
   status = result.fold(
    { n -> if (english) "Installed " + n + " verse records." else n.toString() + " ጥቅሶች ተጭነዋል።" },
    { e -> if (english) "Import failed: " + e.message else "መጫን አልተሳካም፦ " + e.message }
   )
  }
 }
 LaunchedEffect(translations) {
  if (translationId == null || translations.none { it.id == translationId })
   translationId = translations.firstOrNull { it.id == TrustedBibleSourceRegistry.AMH_FULL_ID }?.id
    ?: translations.firstOrNull()?.id
 }
 LaunchedEffect(translationId) {
  val id = translationId
  books = if (id == null) emptyList() else withContext(Dispatchers.IO) { dao.getBookSummaries(id) }
  if (books.none { it.bookCode == bookCode }) bookCode = books.firstOrNull()?.bookCode
 }
 LaunchedEffect(translationId, bookCode) {
  val id = translationId; val code = bookCode
  chapters = if (id == null || code == null) emptyList() else withContext(Dispatchers.IO) {
   dao.getChaptersForBook(id, code).map { it.chapter }
  }
  if (chapter !in chapters) chapter = chapters.firstOrNull() ?: 1
  verseTarget = null
 }
 LaunchedEffect(translationId, bookCode, chapter) {
  val id = translationId; val code = bookCode
  verses = if (id == null || code == null) emptyList() else withContext(Dispatchers.IO) {
   dao.getChapterVerses(id, code, chapter)
  }
  verseTarget = pendingVerse?.takeIf { target -> verses.any { it.verseNumber == target } }
  pendingVerse = null
 }
 LaunchedEffect(query, translationId) {
  val id = translationId; val term = query.trim()
  if (id != null && term.isNotEmpty()) {
   delay(250)
   val match = "\"" + term.replace("\"", "").replace("*", "") + "\""
   results = runCatching { withContext(Dispatchers.IO) { dao.searchVerses(match, id) } }.getOrDefault(emptyList())
  } else results = emptyList()
 }
 LaunchedEffect(verseTarget, verses) {
  val target = verseTarget ?: return@LaunchedEffect
  val i = verses.indexOfFirst { it.verseNumber == target }
  if (i >= 0) listState.animateScrollToItem(i + 1)
 }

 val selectedBook = books.firstOrNull { it.bookCode == bookCode }
 val bookIndex = books.indexOfFirst { it.bookCode == bookCode }
 val chapterIndex = chapters.indexOf(chapter)

 fun chooseBook(book: BibleBookSummary) {
  bookCode = book.bookCode; chapter = 1; verseTarget = null
  query = ""; searchOpen = false; navigator = false
 }
 fun previous() {
  if (chapterIndex > 0) chapter = chapters[chapterIndex - 1]
  else if (bookIndex > 0) { bookCode = books[bookIndex - 1].bookCode; chapter = books[bookIndex - 1].chapterCount }
  verseTarget = null
 }
 fun next() {
  if (chapterIndex >= 0 && chapterIndex < chapters.lastIndex) chapter = chapters[chapterIndex + 1]
  else if (bookIndex >= 0 && bookIndex < books.lastIndex) { bookCode = books[bookIndex + 1].bookCode; chapter = 1 }
  verseTarget = null
 }
 LaunchedEffect(bookCode, chapters) {
 }

 Column(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
  if (bootstrap is BibleBootstrapResult.Installing)
   Text(if (english) "Installing complete Amharic Bible…" else "ሙሉ መጽሐፍ ቅዱስ በመጫን ላይ…")
  if (bootstrap is BibleBootstrapResult.Failed) Card(Modifier.fillMaxWidth()) {
   Column(Modifier.padding(12.dp)) {
    Text((bootstrap as BibleBootstrapResult.Failed).message, color = MaterialTheme.colorScheme.error)
    Button(onClick = { scope.launch(Dispatchers.IO) { BibleBootstrap.install(context) } }) {
     Text(if (english) "Retry installation" else "እንደገና ሞክር")
    }
   }
  }
  if (translations.isEmpty()) {
   Text(if (english) "No Bible edition installed." else "የተጫነ ትርጉም የለም።")
   OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/json")) }) {
    Text(if (english) "Import Bible package" else "የመጽሐፍ ቅዱስ ጥቅል አስገባ")
   }
  } else if (navigator) {
   Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    Column(Modifier.weight(1f).padding(start = 8.dp)) {
     Text(if (english) "Bible navigation" else "የመጽሐፍ ቅዱስ አሰሳ", style = MaterialTheme.typography.headlineSmall)
     Text(if (english) "Select a book to open its chapters and verses" else "ምዕራፎችንና ጥቅሶችን ለመክፈት መጽሐፍ ይምረጡ", style = MaterialTheme.typography.bodySmall)
    }
    TextButton(onClick = { navigator = false }) { Text(if (english) "Reader" else "አንባቢ") }
   }
   LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    item {
     Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(if (english) "OLD TESTAMENT" else "ብሉይ ኪዳን", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
      Text(books.count { it.bookOrder <= 39 }.toString() + "/39")
     }
    }
    items(books.filter { it.bookOrder <= 39 }, key = { it.bookCode }) { book ->
     Card(Modifier.fillMaxWidth().clickable { chooseBook(book) }) {
      Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
       Column(Modifier.weight(1f)) {
        Text(bookTitle(book, english), style = MaterialTheme.typography.titleMedium)
        Text(
         if (english) book.chapterCount.toString() + " chapters · " + book.verseCount + " verses"
         else book.chapterCount.toString() + " ምዕራፎች · " + book.verseCount + " ጥቅሶች",
         style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
       }
       Icon(Icons.Default.ArrowForward, contentDescription = if (english) "Open book" else "መጽሐፍ ክፈት")
      }
     }
    }
    item {
     Spacer(Modifier.height(8.dp))
     Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(if (english) "NEW TESTAMENT" else "አዲስ ኪዳን", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
      Text(books.count { it.bookOrder > 39 }.toString() + "/27")
     }
    }
    items(books.filter { it.bookOrder > 39 }, key = { it.bookCode }) { book ->
     Card(Modifier.fillMaxWidth().clickable { chooseBook(book) }) {
      Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
       Column(Modifier.weight(1f)) {
        Text(bookTitle(book, english), style = MaterialTheme.typography.titleMedium)
        Text(
         if (english) book.chapterCount.toString() + " chapters · " + book.verseCount + " verses"
         else book.chapterCount.toString() + " ምዕራፎች · " + book.verseCount + " ጥቅሶች",
         style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
       }
       Icon(Icons.Default.ArrowForward, contentDescription = if (english) "Open book" else "መጽሐፍ ክፈት")
      }
     }
    }
   }
  } else {
   Row(verticalAlignment = Alignment.CenterVertically) {
    TextButton(onClick = { navigator = true }) {
     Icon(Icons.Default.MenuBook, contentDescription = null)
     Text(if (english) "Books" else "መጻሕፍት")
    }
    Spacer(Modifier.weight(1f))
    Box {
     OutlinedButton(onClick = { editionOpen = true }) {
      Text(if (english) "Edition" else "ትርጉም")
     }
     DropdownMenu(expanded = editionOpen, onDismissRequest = { editionOpen = false }) {
      translations.forEach { edition ->
       DropdownMenuItem(text = { Text(edition.displayName) }, onClick = {
        translationId = edition.id; editionOpen = false
       })
      }
     }
    }
    Box {
     IconButton(onClick = { overflowOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = if (english) "More options" else "ተጨማሪ") }
     DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
      DropdownMenuItem(text = { Text(if (english) "Browse books" else "መጻሕፍትን አስስ") }, onClick = { overflowOpen = false; navigator = true })
      DropdownMenuItem(text = { Text(if (english) "Import Bible edition" else "ትርጉም አስገባ") }, onClick = {
       overflowOpen = false; importLauncher.launch(arrayOf("application/json", "text/json"))
      })
      DropdownMenuItem(text = { Text(if (english) "Close search" else "ፍለጋን ዝጋ") }, onClick = {
       overflowOpen = false; query = ""; searchOpen = false
      })
     }
    }
    IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" }) {
     Icon(if (searchOpen) Icons.Default.Close else Icons.Default.Search, contentDescription = if (english) "Search" else "ፈልግ")
    }
   }
   if (searchOpen) OutlinedTextField(
    value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
    singleLine = true, label = { Text(if (english) "Search Scripture" else "መጽሐፍ ቅዱስ ፈልግ") },
    trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, contentDescription = "Clear") } }
   )
   if (query.isNotBlank()) {
    Text(if (english) "SEARCH RESULTS" else "የፍለጋ ውጤቶች", style = MaterialTheme.typography.labelLarge)
    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
     items(results, key = { "search-" + it.id }) { result ->
      Card(Modifier.fillMaxWidth().clickable {
       if (bookCode == result.bookCode && chapter == result.chapter) {
        verseTarget = result.verseNumber
       } else {
        pendingVerse = result.verseNumber; bookCode = result.bookCode; chapter = result.chapter
       }
       query = ""; searchOpen = false
      }) {
       Column(Modifier.padding(12.dp)) {
        val title = books.firstOrNull { it.bookCode == result.bookCode }?.let { bookTitle(it, english) } ?: result.bookName
        Text(title + " " + result.chapter + ":" + result.verseNumber, style = MaterialTheme.typography.labelLarge)
        Text(result.text)
       }
      }
     }
    }
   } else {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
     Column(Modifier.weight(1f)) {
      Text(selectedBook?.let { bookTitle(it, english) } ?: "", style = MaterialTheme.typography.headlineSmall)
      Text(if (english) "Chapter " + chapter else "ምዕራፍ " + chapter, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
     }
     Box {
      OutlinedButton(onClick = { chapterOpen = true }) { Text((if (english) "Ch. " else "ምዕ. ") + chapter + " ▾") }
      DropdownMenu(expanded = chapterOpen, onDismissRequest = { chapterOpen = false }) {
       chapters.forEach { value ->
        DropdownMenuItem(text = { Text(value.toString()) }, onClick = { chapter = value; chapterOpen = false })
       }
      }
     }
     Box {
      OutlinedButton(onClick = { verseOpen = true }) { Text((if (english) "Verse" else "ጥቅስ") + " ▾") }
      DropdownMenu(expanded = verseOpen, onDismissRequest = { verseOpen = false }) {
       verses.forEach { v ->
        DropdownMenuItem(text = { Text(v.verseNumber.toString()) }, onClick = { verseTarget = v.verseNumber; verseOpen = false })
       }
      }
     }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
     IconButton(onClick = { previous() }, enabled = bookIndex > 0 || chapterIndex > 0) {
      Icon(Icons.Default.ArrowBack, contentDescription = if (english) "Previous chapter or book" else "ቀዳሚው ምዕራፍ ወይም መጽሐፍ")
     }
     Text((bookIndex + 1).toString() + " / " + books.size, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
     IconButton(onClick = { next() }, enabled = bookIndex >= 0 && (chapterIndex < chapters.lastIndex || bookIndex < books.lastIndex)) {
      Icon(Icons.Default.ArrowForward, contentDescription = if (english) "Next chapter or book" else "ቀጣዩ ምዕራፍ ወይም መጽሐፍ")
     }
    }
    HorizontalDivider()
    LazyColumn(Modifier.weight(1f), state = listState, verticalArrangement = Arrangement.spacedBy(2.dp)) {
     item {
      Text((selectedBook?.let { bookTitle(it, english) } ?: "") + " " + chapter,
       style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
       modifier = Modifier.padding(vertical = 8.dp))
     }
     items(verses, key = { "verse-" + it.id }) { v ->
      Row(Modifier.fillMaxWidth().clickable { verseTarget = v.verseNumber }.padding(vertical = 9.dp, horizontal = 4.dp), verticalAlignment = Alignment.Top) {
       val ref = if (v.verseEndNumber != null) v.verseNumber.toString() + "-" + v.verseEndNumber else v.verseNumber.toString()
       Text(ref, modifier = Modifier.padding(end = 12.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
       Text(v.text, style = MaterialTheme.typography.bodyLarge,
        color = if (verseTarget == v.verseNumber) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
     }
    }
   }
  }
  if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
 }
}
