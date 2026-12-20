package com.qalstudio.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qalstudio.app.R
import com.qalstudio.app.data.local.BibleVerseEntity
import com.qalstudio.app.data.local.QalDatabase
import com.qalstudio.app.data.local.TrustedBibleSourceRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private data class HomeModule(
    val titleAm: String,
    val titleEn: String,
    val detailAm: String,
    val detailEn: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val destination: String
)

@Composable
fun HomeScreen(english: Boolean, modifier: Modifier = Modifier, onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    var dailyVerse by remember { mutableStateOf<BibleVerseEntity?>(null) }
    val drafts by remember { QalDatabase.get(context).sermonDao().observeDrafts() }
        .collectAsState(initial = emptyList())
    val readerPreferences = remember { context.getSharedPreferences("qal_bible_reader", 0) }
    val sermonPreferences = remember { context.getSharedPreferences("qal_sermon_workspace", 0) }
    var lastReadReference by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val book = readerPreferences.getString("last_read_book_name", "").orEmpty()
        val chapter = readerPreferences.getInt("last_read_chapter", 0)
        val verse = readerPreferences.getInt("last_read_verse", 0)
        lastReadReference = if (book.isNotBlank() && chapter > 0) {
            "$book $chapter" + if (verse > 0) ":$verse" else ""
        } else ""
    }
    LaunchedEffect(english) {
        dailyVerse = withContext(Dispatchers.IO) {
            val dao = QalDatabase.get(context).bibleDao()
            val preferredId = if (english) TrustedBibleSourceRegistry.ENG_WEBU_ID else TrustedBibleSourceRegistry.AMH_FULL_ID
            val selected = dao.getTranslation(preferredId)?.id ?: dao.observeAvailableTranslations().first().firstOrNull()?.id
            if (selected == null) null else {
                val count = dao.countVerses(selected)
                if (count == 0) null else dao.getVerseAtOffset(selected,
                    (java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR) - 1) % count)
            }
        }
    }
    val modules = listOf(
        HomeModule("መጽሐፍ ቅዱስ", "Bible reader", "አንብብ፣ ፈልግ፣ አጥና", "Read, search and study", Icons.Default.Book, "BIBLE"),
        HomeModule("ስብከት አዘጋጅ", "Sermon studio", "ጥልቅ የስብከት ዝግጅት", "Build an expository message", Icons.Default.NoteAlt, "SERMON"),
        HomeModule("ድምፅ ቅዳ", "Recordings", "ስብከትህን ቅረጽ", "Capture your message", Icons.Default.Mic, "RECORDING"),
        HomeModule("የድምፅ ቤተ መዛግብት", "Audio library", "ቅጂዎችህን አደራጅ", "Organize your recordings", Icons.Default.Headphones, "LIBRARY")
    )
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Image(painterResource(R.drawable.kal_studio_logo),
                        contentDescription = if (english) "Kal Studio logo" else "የቃል ስቱዲዮ አርማ",
                        modifier = Modifier.size(76.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(if (english) "Welcome to Kal Studio" else "ወደ ቃል ስቱዲዮ እንኳን በደህና መጡ",
                            style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.SemiBold)
                        Text(if (english) "A focused workspace for Scripture, study and sermon preparation."
                            else "ለቃሉ፣ ለጥናትና ለስብከት ዝግጅት የተዘጋጀ የሥራ ቦታ።",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f))
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(if (english) "YOUR STUDY WORKSPACE" else "የጥናት የሥራ ቦታህ",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    Text(if (english) "What would you like to work on?" else "ዛሬ ምን ላይ መሥራት ይፈልጋሉ?",
                        style = MaterialTheme.typography.titleMedium)
                }
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (english) "VERSE OF THE DAY" else "የዕለቱ ጥቅስ",
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.weight(1f))
                        Text(if (english) "WEBU" else "አማርኛ", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (dailyVerse == null) {
                        Text(if (english) "Your selected Bible edition is being prepared. The verse will appear here."
                            else "የተመረጠው የመጽሐፍ ቅዱስ ትርጉም ሲዘጋጅ ጥቅሱ እዚህ ይታያል።",
                            style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text(dailyVerse!!.text, style = MaterialTheme.typography.bodyLarge)
                        Text("${dailyVerse!!.bookName} ${dailyVerse!!.chapter}:${dailyVerse!!.verseNumber}",
                            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    OutlinedButton(onClick = { onNavigate("BIBLE") }) {
                        Text(if (english) "Open Bible reader" else "መጽሐፍ ቅዱስን ክፈት")
                    }
                }
            }
        }
        if (lastReadReference.isNotBlank()) {
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(if (english) "CONTINUE READING" else "ንባብዎን ይቀጥሉ",
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                        Text(lastReadReference, style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { onNavigate("BIBLE") }) {
                            Text(if (english) "Resume reading" else "ንባብን ቀጥል")
                        }
                    }
                }
            }
        }
        item {
            Text(if (english) "RECENT SERMONS" else "የቅርብ ጊዜ ስብከቶች",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        }
        if (drafts.isEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Text(if (english) "Your saved sermon drafts will appear here." else "የተቀመጡ የስብከት ረቂቆችዎ እዚህ ይታያሉ።",
                        Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(drafts.take(3)) { draft ->
                Card(onClick = {
                    sermonPreferences.edit().putString("open_draft_id", draft.id).apply()
                    onNavigate("SERMON")
                }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(draft.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(draft.passage.ifBlank { if (english) "Passage not set" else "ጥቅስ አልተመረጠም" },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (english) "STUDY MODULES" else "የጥናት ክፍሎች",
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                Text(if (english) "· 4 workspaces" else "· 4 የሥራ ክፍሎች",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(2) { rowIndex ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                modules.drop(rowIndex * 2).take(2).forEach { module ->
                    Card(onClick = { onNavigate(module.destination) }, modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Icon(module.icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(28.dp))
                            Text(if (english) module.titleEn else module.titleAm,
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(if (english) module.detailEn else module.detailAm,
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(if (english) "PREPARE WITH CONTEXT" else "በአውድ ያዘጋጁ",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    Text(if (english) "Start with the passage. Review its context, identify its message, then shape your teaching."
                        else "ከመጽሐፍ ቅዱስ ክፍሉ ይጀምሩ፤ አውዱን ይመርምሩ፣ ዋና መልእክቱን ይለዩ፣ ትምህርቱንም ያዘጋጁ።",
                        style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { onNavigate("SERMON") }) {
                        Text(if (english) "Open Sermon Studio" else "የስብከት ስቱዲዮን ክፈት")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}