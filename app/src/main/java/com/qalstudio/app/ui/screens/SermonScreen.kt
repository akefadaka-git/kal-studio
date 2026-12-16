package com.qalstudio.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.qalstudio.app.data.local.QalDatabase
import com.qalstudio.app.data.local.SermonDraftEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun SermonScreen(english: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dao = remember { QalDatabase.get(context).sermonDao() }
    val drafts by dao.observeDrafts().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var draftId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var passage by remember { mutableStateOf("") }
    var outline by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }

    fun saveDraft() {
        if (title.isBlank()) {
            status = if (english) "Add a title first." else "እባክህ ርዕስ አስገባ።"
            return
        }
        val now = System.currentTimeMillis()
        val id = draftId ?: UUID.randomUUID().toString()
        draftId = id
        scope.launch {
            dao.save(
                SermonDraftEntity(
                    id, title.trim(), passage.trim(), outline,
                    drafts.firstOrNull { it.id == id }?.createdAt ?: now, now
                )
            )
            status = if (english) "Saved on this device." else "በዚህ መሣሪያ ላይ ተቀምጧል።"
        }
    }

    LaunchedEffect(title, passage, outline, draftId) {
        if (title.isNotBlank()) {
            delay(900)
            saveDraft()
        }
    }

    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row {
            Icon(Icons.Default.AutoStories, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(10.dp))
            Text(if (english) "Sermon studio" else "የስብከት ስቱዲዮ", style = MaterialTheme.typography.headlineSmall)
        }
        Text(if (english) "Drafts save automatically on this device." else "ረቂቆች በዚህ መሣሪያ ላይ በራስ-ሰር ይቀመጣሉ።", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text(if (english) "Sermon title" else "የስብከት ርዕስ") }, singleLine = true)
        OutlinedTextField(passage, { passage = it }, Modifier.fillMaxWidth(), label = { Text(if (english) "Main Bible passage" else "ዋና የመጽሐፍ ቅዱስ ክፍል") }, singleLine = true)
        OutlinedTextField(outline, { outline = it }, Modifier.fillMaxWidth(), label = { Text(if (english) "Notes and outline" else "ማስታወሻና የስብከት አወቃቀር") }, minLines = 4)
        Row {
            Button(onClick = { saveDraft() }) { Text(if (english) "Save now" else "አሁን አስቀምጥ") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                draftId = null
                title = ""
                passage = ""
                outline = ""
                status = ""
            }) { Text(if (english) "New" else "አዲስ") }
        }
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.secondary)
        Text(if (english) "SAVED DRAFTS" else "የተቀመጡ ረቂቆች", style = MaterialTheme.typography.labelLarge)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(drafts, key = { it.id }) { draft ->
                Card(
                    Modifier.fillMaxWidth().clickable {
                        draftId = draft.id
                        title = draft.title
                        passage = draft.passage
                        outline = draft.outline
                        status = ""
                    }
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(draft.title, style = MaterialTheme.typography.titleMedium)
                        Text(draft.passage, color = MaterialTheme.colorScheme.secondary)
                        Text(draft.outline, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}