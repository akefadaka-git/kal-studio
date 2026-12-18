package com.qalstudio.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

private data class QuickAction(val titleAm: String, val titleEn: String, val subtitleAm: String, val subtitleEn: String, val icon: ImageVector, val destination: String)

@Composable
fun HomeScreen(
    english: Boolean,
    modifier: Modifier = Modifier,
    onNavigate: (String) -> Unit
) {
    val actions = listOf(
        QuickAction("መጽሐፍ ቅዱስ", "Bible", "አንብብ እና አጥና", "Read and study", Icons.Default.Book, "BIBLE"),
        QuickAction("ስብከት አዘጋጅ", "Prepare sermon", "ሐሳብህን አደራጅ", "Build your message", Icons.Default.NoteAlt, "SERMON"),
        QuickAction("ስብከት ቅዳ", "Record sermon", "ድምፅህን አስቀምጥ", "Capture your message", Icons.Default.Mic, "RECORDING"),
        QuickAction("የድምፅ ማዳመጫ", "Audio library", "ቅጂዎችህን አግኝ", "Find your recordings", Icons.Default.Headphones, "LIBRARY")
    )

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        Text(
            if (english) "Welcome to Kal Studio" else "ወደ ቃል ስቱዲዮ እንኳን በደህና መጡ",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            if (english) "A thoughtful space for Scripture, study and the message you prepare." else "ለቃሉ፣ ለጥናትና ለምታዘጋጀው መልእክት የተዘጋጀ የሥራ ቦታ።",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text(if (english) "YOUR STUDY SPACE" else "የጥናት ቦታህ", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge)
                }
                Text(
                    if (english) "Start with a passage. Build a message with clarity." else "በመጽሐፍ ቅዱስ ክፍል ጀምር፤ መልእክትህን በግልጽነት አዘጋጅ።",
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    if (english) "Your work stays on this device in the first release." else "በመጀመሪያው ስሪት ሥራህ በዚህ መሣሪያ ላይ ይቀመጣል።",
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodySmall
                )
                Button(onClick = { onNavigate("SERMON") }) {
                    Text(if (english) "Create a sermon" else "ስብከት ጀምር")
                }
            }
        }

        Text(if (english) "QUICK ACCESS" else "ፈጣን መዳረሻ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(actions) { action ->
                Card(
                    onClick = { onNavigate(action.destination) },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(action.icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text(if (english) action.titleEn else action.titleAm, style = MaterialTheme.typography.titleMedium)
                        Text(if (english) action.subtitleEn else action.subtitleAm, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
