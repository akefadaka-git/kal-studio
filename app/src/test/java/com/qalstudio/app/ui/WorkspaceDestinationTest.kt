package com.qalstudio.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WorkspaceDestinationTest {
    @Test
    fun exposesAllFiveStableWorkspaceDestinations() {
        assertEquals(
            listOf("HOME", "BIBLE", "SERMON", "RECORDING", "LIBRARY"),
            WorkspaceDestination.entries.map { it.name }
        )
    }

    @Test
    fun providesAmharicAndEnglishLabelsForEveryWorkspace() {
        WorkspaceDestination.entries.forEach { destination ->
            assertNotEquals(destination.amharic, destination.english)
            assertEquals(destination.english, destination.label(english = true))
            assertEquals(destination.amharic, destination.label(english = false))
        }
    }

    @Test
    fun restoresKnownDestinationsAndFallsBackToHomeForUnknownState() {
        assertEquals(WorkspaceDestination.SERMON, WorkspaceDestination.fromStoredName("SERMON"))
        assertEquals(WorkspaceDestination.HOME, WorkspaceDestination.fromStoredName("UNKNOWN"))
    }
}
