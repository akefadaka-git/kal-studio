package com.qalstudio.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import com.qalstudio.app.data.local.BibleBootstrap
import com.qalstudio.app.ui.QalStudioApp
import com.qalstudio.app.ui.theme.QalTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QalTheme {
                QalStudioApp()
            }
        }
        lifecycleScope.launch(Dispatchers.IO) {
            BibleBootstrap.install(this@MainActivity)
        }
    }
}
