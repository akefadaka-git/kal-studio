package com.qalstudio.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.qalstudio.app.R
import com.qalstudio.app.ui.screens.BibleScreen
import com.qalstudio.app.ui.screens.HomeScreen
import com.qalstudio.app.ui.screens.LibraryScreen
import com.qalstudio.app.ui.screens.RecordingScreen
import com.qalstudio.app.ui.screens.SermonScreen
import com.qalstudio.app.ui.theme.QalTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QalStudioApp() {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("qal_app_preferences", 0) }
    var selected by rememberSaveable { mutableStateOf(WorkspaceDestination.HOME.name) }
    var english by rememberSaveable { mutableStateOf(preferences.getBoolean("english", false)) }
    var dark by rememberSaveable { mutableStateOf(preferences.getBoolean("dark", false)) }

    LaunchedEffect(english, dark) {
        preferences.edit().putBoolean("english", english).putBoolean("dark", dark).apply()
    }
    val bibleWorkspace = selected == WorkspaceDestination.BIBLE.name

    QalTheme(darkTheme = dark) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    if (!bibleWorkspace) {
                        TopAppBar(
                            title = {
                                androidx.compose.foundation.layout.Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.kal_studio_logo),
                                        contentDescription = if (english) "Kal Studio logo" else "የቃል ስቱዲዮ አርማ",
                                        modifier = Modifier.size(42.dp)
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text("ቃል ስቱዲዮ", style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            if (english) "SCRIPTURE · STUDY · SERMON" else "ቃሉ · ጥናት · ስብከት",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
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
                    }
                },
                bottomBar = {
                    if (!bibleWorkspace) {
                        NavigationBar {
                            WorkspaceDestination.entries.forEach { destination ->
                                val label = destination.label(english)
                                val icon = when (destination) {
                                    WorkspaceDestination.HOME -> Icons.Default.Home
                                    WorkspaceDestination.BIBLE -> Icons.Default.MenuBook
                                    WorkspaceDestination.SERMON -> Icons.Default.AutoStories
                                    WorkspaceDestination.RECORDING -> Icons.Default.Mic
                                    WorkspaceDestination.LIBRARY -> Icons.Default.LibraryBooks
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
                }
            ) { padding ->
                when (WorkspaceDestination.fromStoredName(selected)) {
                    WorkspaceDestination.HOME -> HomeScreen(english, Modifier.padding(padding), onNavigate = { selected = it })
                    WorkspaceDestination.BIBLE -> BibleScreen(
                        english = english,
                        modifier = Modifier.padding(padding),
                        onExit = { selected = WorkspaceDestination.HOME.name },
                        onToggleLanguage = { english = !english },
                        onToggleTheme = { dark = !dark }
                    )
                    WorkspaceDestination.SERMON -> SermonScreen(english, Modifier.padding(padding))
                    WorkspaceDestination.RECORDING -> RecordingScreen(english, Modifier.padding(padding))
                    WorkspaceDestination.LIBRARY -> LibraryScreen(english, Modifier.padding(padding))
                }
            }
        }
    }
}