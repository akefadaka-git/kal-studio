package com.qalstudio.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun BibleScreen(english: Boolean, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(Icons.Default.Book, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
        Text(if (english) "Bible library" else "የመጽሐፍ ቅዱስ ቤተ መጻሕፍት", style = MaterialTheme.typography.headlineSmall)
        Text(if (english) "Search by book, chapter, verse or phrase." else "በመጽሐፍ፣ በምዕራፍ፣ በቁጥር ወይም በቃል ፈልግ።", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier, label = { Text(if (english) "Search Scripture" else "መጽሐፍ ቅዱስ ፈልግ") }, singleLine = true)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Text(
                if (english) "Bible editions will appear here after licensed translation files are added. No unlicensed text is bundled in this starter build." else "ፈቃድ ያላቸው የመጽሐፍ ቅዱስ ትርጉሞች ከተጨመሩ በኋላ እዚህ ይታያሉ። በዚህ የመጀመሪያ ግንባታ ያልተፈቀደ ጽሑፍ አልተካተተም።",
                Modifier.padding(18.dp)
            )
        }
    }
}

@Composable
fun SermonScreen(english: Boolean, modifier: Modifier = Modifier) {
    var title by remember { mutableStateOf("") }
    var passage by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var created by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(Icons.Default.AutoStories, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
        Text(if (english) "Sermon studio" else "የስብከት ስቱዲዮ", style = MaterialTheme.typography.headlineSmall)
        Text(if (english) "Shape your message around Scripture." else "መልእክትህን በቃሉ ላይ መሠረት አድርገህ አዘጋጅ።", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(value = title, onValueChange = { title = it; created = false }, label = { Text(if (english) "Sermon title" else "የስብከት ርዕስ") }, singleLine = true)
        OutlinedTextField(value = passage, onValueChange = { passage = it; created = false }, label = { Text(if (english) "Main Bible passage" else "ዋና የመጽሐፍ ቅዱስ ክፍል") }, singleLine = true)
        OutlinedTextField(value = notes, onValueChange = { notes = it; created = false }, label = { Text(if (english) "Notes and outline" else "ማስታወሻና የስብከት አወቃቀር") }, minLines = 5)
        Button(onClick = { created = title.isNotBlank() }) {
            Text(if (english) "Preview draft" else "ረቂቅ አሳይ")
        }
        if (created) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(passage, color = MaterialTheme.colorScheme.secondary)
                    Text(notes)
                    Text(if (english) "Preview only — persistent local saving is being built next." else "የቅድመ እይታ ብቻ ነው፤ በመሣሪያ ላይ ቋሚ ማስቀመጥ በሚቀጥለው ደረጃ ይገነባል።", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun RecordingScreen(english: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.Start) {
        Icon(Icons.Default.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
        Text(if (english) "Recording studio" else "የድምፅ ቅጂ ስቱዲዮ", style = MaterialTheme.typography.headlineSmall)
        Text(if (english) "A dependable recorder is a core feature. The recording engine, foreground service and recovery flow are scheduled for the dedicated audio implementation phase." else "አስተማማኝ የድምፅ ቅጂ ዋና ባህሪ ነው። የቅጂ ሞተር፣ የጀርባ አገልግሎትና የመመለሻ ሂደት በተለየ የድምፅ ግንባታ ደረጃ ይካተታሉ።", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Text(if (english) "Recording is not enabled in this foundation build. This avoids presenting a non-functional record button as a working recorder." else "በዚህ የመሠረት ግንባታ ቅጂ አልተነቃም። የማይሠራ ቁልፍ እንደ እውነተኛ ቅጂ እንዳይታይ ተደርጓል።", Modifier.padding(18.dp))
        }
    }
}

@Composable
fun LibraryScreen(english: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(Icons.Default.LibraryBooks, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
        Text(if (english) "Your library" else "የእኔ ቤተ መጻሕፍት", style = MaterialTheme.typography.headlineSmall)
        Text(if (english) "Sermons, recordings, study notes and ministry resources will be organized here." else "ስብከቶች፣ ቅጂዎች፣ የጥናት ማስታወሻዎችና የአገልግሎት ምንጮች እዚህ ይደራጃሉ።", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Text(if (english) "Your library is ready for local database integration." else "ቤተ መጻሕፍትህ ከአካባቢያዊ ዳታቤዝ ጋር ለመዋሃድ ዝግጁ ነው።", Modifier.padding(18.dp))
        }
    }
}
