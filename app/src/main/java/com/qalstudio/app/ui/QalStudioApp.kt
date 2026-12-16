package com.qalstudio.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.qalstudio.app.ui.screens.BibleScreen
import com.qalstudio.app.ui.screens.HomeScreen
import com.qalstudio.app.ui.screens.LibraryScreen
import com.qalstudio.app.ui.screens.RecordingScreen
import com.qalstudio.app.ui.screens.SermonScreen
import com.qalstudio.app.ui.theme.QalTheme

private enum class Destination(val amharic: String, val english: String) {
    HOME("መነሻ", "Home"),
    BIBLE("መጽሐፍ", "Bible"),
    SERMON("ስብከት", "Sermon"),
    RECORDING("ቅጂ", "Record"),
    LIBRARY("ቤተ መጻሕፍት", "Library")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QalStudioApp() {
    var selected by rememberSaveable { mutableStateOf(Destination.HOME.name) }
    var english by rememberSaveable { mutableStateOf(false) }
    var dark by rememberSaveable { mutableStateOf(false) }

    QalTheme(darkTheme = dark) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            androidx.compose.foundation.layout.Column {
                                Text("ቃል ስቱዲዮ", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    if (english) "BIBLE & SERMON STUDIO" else "መጽሐፍ ቅዱስ · ስብከት · ጥናት",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = { english = !english }) {
                                Text(if (english) "አማ" else "EN", style = MaterialTheme.typography.labelLarge)
                            }
                            IconButton(onClick = { dark = !dark }) {
                                Icon(
                                    imageVector = if (dark) Icons.Default.WbSunny else Icons.Default.DarkMode,
                                    contentDescription = if (english) "Toggle theme" else "ገጽታ ቀይር"
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    NavigationBar {
                        Destination.entries.forEach { destination ->
                            val label = if (english) destination.english else destination.amharic
                            val icon = when (destination) {
                                Destination.HOME -> Icons.Default.Home
                                Destination.BIBLE -> Icons.Default.MenuBook
                                Destination.SERMON -> Icons.Default.AutoStories
                                Destination.RECORDING -> Icons.Default.Mic
                                Destination.LIBRARY -> Icons.Default.LibraryBooks
                            }
                            NavigationBarItem(
                                selected = selected == destination.name,
                                onClick = { selected = destination.name },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) }
                            )
                        }
                    }
                }
            ) { padding ->
                when (Destination.valueOf(selected)) {
                    Destination.HOME -> HomeScreen(english, Modifier.padding(padding), onNavigate = { selected = it })
                    Destination.BIBLE -> BibleScreen(english, Modifier.padding(padding))
                    Destination.SERMON -> SermonScreen(english, Modifier.padding(padding))
                    Destination.RECORDING -> RecordingScreen(english, Modifier.padding(padding))
                    Destination.LIBRARY -> LibraryScreen(english, Modifier.padding(padding))
                }
            }
        }
    }
}
