package com.qalstudio.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.qalstudio.app.ui.QalStudioApp
import com.qalstudio.app.ui.theme.QalTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QalTheme {
                QalStudioApp()
            }
        }
    }
}
