package com.qalstudio.app.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import java.io.FileNotFoundException
import java.io.InputStream

internal fun isBibleBootstrapComplete(preferenceMarker: Boolean, databaseHasEdition: Boolean): Boolean =
    preferenceMarker && databaseHasEdition

sealed interface BibleBootstrapResult {
    data object Idle : BibleBootstrapResult
    data object AlreadyInstalled : BibleBootstrapResult
    data object Installing : BibleBootstrapResult
    data class Installed(val verseCount: Int) : BibleBootstrapResult
    data class Failed(val message: String) : BibleBootstrapResult
}

/**
 * Installs the bundled edition once, recording completion only after the importer succeeds.
 * A failed attempt leaves the store untouched so the same installer can be retried.
 */
class BibleBootstrapInstaller(
    private val isInstalled: () -> Boolean,
    private val markInstalled: () -> Unit,
    private val openPackage: () -> InputStream,
    private val installPackage: (InputStream) -> Int
) {
    fun installIfNeeded(): BibleBootstrapResult {
        if (isInstalled()) return BibleBootstrapResult.AlreadyInstalled
        return try {
            val count = openPackage().use(installPackage)
            markInstalled()
            BibleBootstrapResult.Installed(count)
        } catch (_: FileNotFoundException) {
            BibleBootstrapResult.Failed("Bundled complete Amharic 66-book Bible package is missing from this build.")
        } catch (error: Exception) {
            BibleBootstrapResult.Failed(error.message?.takeIf { it.isNotBlank() }
                ?: "The bundled Bible package could not be installed. Please retry.")
        }
    }
}

/** Application-wide bootstrap state shared by the launcher and Bible screen. */
object BibleBootstrap {
    private val mutableState = MutableStateFlow<BibleBootstrapResult>(BibleBootstrapResult.Idle)
    val state = mutableState.asStateFlow()

    fun install(context: Context) {
        mutableState.value = BibleBootstrapResult.Installing
        val preferences = context.getSharedPreferences("qal_bible_bootstrap", Context.MODE_PRIVATE)
        val installer = BibleBootstrapInstaller(
            isInstalled = {
                val preferenceMarker = preferences.getBoolean("amh_full_66_installed", false)
                val databaseHasEdition = runBlocking {
                    QalDatabase.get(context).bibleDao().getTranslation(TrustedBibleSourceRegistry.AMH_FULL_ID) != null
                }
                isBibleBootstrapComplete(preferenceMarker, databaseHasEdition)
            },
            markInstalled = {
                check(preferences.edit().putBoolean("amh_full_66_installed", true).commit()) {
                    "Bible installation succeeded, but completion could not be saved."
                }
            },
            openPackage = { context.assets.open("bibles/amh_full_66.json") },
            installPackage = { stream ->
                BiblePackageImporter.install(stream, QalDatabase.get(context).bibleDao())
            }
        )
        val amharicResult = installer.installIfNeeded()
        if (amharicResult is BibleBootstrapResult.Failed) {
            mutableState.value = amharicResult
            return
        }
        val dao = QalDatabase.get(context).bibleDao()
        val englishInstalled = runBlocking { dao.getTranslation(TrustedBibleSourceRegistry.ENG_WEBU_ID) != null }
        if (!englishInstalled) {
            try {
                context.assets.open("bibles/eng_webu_66.json").use { stream ->
                    BiblePackageImporter.install(stream, dao)
                }
            } catch (error: Exception) {
                mutableState.value = BibleBootstrapResult.Failed(
                    "Amharic Bible is ready, but the English WEBU edition could not be installed: " +
                        (error.message ?: "unknown installation error")
                )
                return
            }
        }
        mutableState.value = amharicResult
    }
}
