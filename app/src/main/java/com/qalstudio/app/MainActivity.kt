package com.qalstudio.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import com.qalstudio.app.audio.RecordingService
import com.qalstudio.app.data.local.BiblePackageImporter
import com.qalstudio.app.data.local.QalDatabase
import com.qalstudio.app.ui.QalStudioApp
import com.qalstudio.app.ui.screens.SermonDraftWriter
import com.qalstudio.app.ui.theme.QalTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.FileNotFoundException

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SermonDraftWriter.initialize(applicationContext)
        RecordingService.recoverPending(applicationContext)
        setContent {
            QalTheme {
                QalStudioApp()
            }
        }
        installBundledAmh1962IfAvailable()
    }

    private fun installBundledAmh1962IfAvailable() {
        lifecycleScope.launch(Dispatchers.IO) {
            val preferences = getSharedPreferences("qal_bible_bootstrap", MODE_PRIVATE)
            if (preferences.getBoolean("amh_1962_nt_installed", false)) return@launch
            try {
                assets.open("bibles/amh_1962_nt.json").use { packageStream ->
                    BiblePackageImporter.install(packageStream, QalDatabase.get(this@MainActivity).bibleDao())
                }
                preferences.edit().putBoolean("amh_1962_nt_installed", true).apply()
            } catch (_: FileNotFoundException) {
                // Local development builds may omit the generated corpus asset.
            } catch (error: Exception) {
                android.util.Log.e("QAL_BIBLE", "AMH_1962_NT first-install failed; it can be retried.", error)
            }
        }
    }
}
