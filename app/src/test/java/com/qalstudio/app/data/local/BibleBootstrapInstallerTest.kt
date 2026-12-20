package com.qalstudio.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

class BibleBootstrapInstallerTest {
    @Test
    fun completionRequiresBothPreferenceMarkerAndDatabaseEdition() {
        assertFalse(isBibleBootstrapComplete(preferenceMarker = true, databaseHasEdition = false))
        assertFalse(isBibleBootstrapComplete(preferenceMarker = false, databaseHasEdition = true))
        assertTrue(isBibleBootstrapComplete(preferenceMarker = true, databaseHasEdition = true))
    }
    @Test
    fun firstLaunchInstallsAndMarksCompleteOnlyAfterSuccess() {
        var installed = false
        var markCount = 0
        val installer = BibleBootstrapInstaller(
            isInstalled = { installed },
            markInstalled = { installed = true; markCount++ },
            openPackage = { ByteArrayInputStream(byteArrayOf(1, 2, 3)) },
            installPackage = { 7369 }
        )

        assertEquals(BibleBootstrapResult.Installed(7369), installer.installIfNeeded())
        assertTrue(installed)
        assertEquals(1, markCount)
    }

    @Test
    fun failedFirstLaunchDoesNotMarkCompleteAndCanBeRetried() {
        var installed = false
        var attempts = 0
        val installer = BibleBootstrapInstaller(
            isInstalled = { installed },
            markInstalled = { installed = true },
            openPackage = { ByteArrayInputStream(byteArrayOf(1)) },
            installPackage = {
                attempts++
                if (attempts == 1) throw IOException("database unavailable")
                7369
            }
        )

        assertEquals(BibleBootstrapResult.Failed("database unavailable"), installer.installIfNeeded())
        assertFalse(installed)
        assertEquals(BibleBootstrapResult.Installed(7369), installer.installIfNeeded())
        assertTrue(installed)
        assertEquals(2, attempts)
    }

    @Test
    fun alreadyInstalledSkipsPackageOpenAndImport() {
        var opened = false
        var marked = false
        val installer = BibleBootstrapInstaller(
            isInstalled = { true },
            markInstalled = { marked = true },
            openPackage = { opened = true; ByteArrayInputStream(byteArrayOf(1)) },
            installPackage = { error("must not import twice") }
        )

        assertEquals(BibleBootstrapResult.AlreadyInstalled, installer.installIfNeeded())
        assertFalse(opened)
        assertFalse(marked)
    }
}
