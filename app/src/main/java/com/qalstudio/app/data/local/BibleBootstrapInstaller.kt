package com.qalstudio.app.data.local

import java.io.FileNotFoundException
import java.io.InputStream

sealed interface BibleBootstrapResult {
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
            BibleBootstrapResult.Failed("Bundled Amharic Bible package is missing from this build.")
        } catch (error: Exception) {
            BibleBootstrapResult.Failed(error.message?.takeIf { it.isNotBlank() }
                ?: "The bundled Bible package could not be installed. Please retry.")
        }
    }
}
