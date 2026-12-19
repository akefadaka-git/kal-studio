package com.qalstudio.app.ui.screens

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.qalstudio.app.data.local.QalDatabase
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BibleScreenDeviceAcceptanceTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun startWithFreshLocalDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        QalDatabase.resetForTests()
        context.deleteDatabase("qal-studio.db")
    }

    @Test
    fun firstVisitAutomaticallyInstallsAndShowsBundledAmharicNewTestament() {
        composeRule.setContent {
            MaterialTheme {
                BibleScreen(english = false)
            }
        }

        // A first install parses and transactionally writes 7,369 verses on the API 35 emulator.
        // Allow for the emulator's cold-start and database I/O variance without weakening assertions.
        composeRule.waitUntil(timeoutMillis = 120_000) {
            runCatching {
                composeRule.onNodeWithText("አዲስ ኪዳን — 1954 ዓ.ም.", substring = true)
                    .assertExists()
            }.isSuccess
        }

        composeRule.onNodeWithText("አዲስ ኪዳን — 1954 ዓ.ም.", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("ቃሉን አንብብ")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Matthew")
            .assertExists()
    }
}
