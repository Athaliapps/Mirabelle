package com.mirabelle.app

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mirabelle.shared.repository.ClientAuthStore
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidAuthUiTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun requireLocalDevelopmentBuild() {
        assertTrue(BuildConfig.ENVIRONMENT == "development")
        assertTrue(BuildConfig.API_ORIGIN == "http://10.0.2.2:8081")
        assertTrue(BuildConfig.APPLICATION_ID == "com.mirabelle.app.development")
        val runId = InstrumentationRegistry.getArguments().getString("mirabelleUiRunId").orEmpty()
        assertTrue(runId.matches(Regex("[0-9a-f]{32}")))
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun closeActivity() {
        if (::scenario.isInitialized) scenario.close()
    }

    private fun relaunchActivity() {
        scenario.close()
        ClientAuthStore.clear()
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @Test
    fun invalidLoginThenValidLoginRelaunchAndLogout() {
        waitForText("Sign in")
        waitForTag("auth-login")
        rule.onNodeWithTag("auth-username").performTextInput("ui-tester")
        rule.onNodeWithTag("auth-username").assertTextContains("ui-tester")
        rule.onNodeWithTag("auth-password").performTextInput("wrong-password")
        rule.waitForIdle()
        rule.onNodeWithTag("auth-login").performScrollTo().performClick()
        waitForText("Invalid credentials.")
        rule.onNodeWithTag("auth-password").performTextClearance()
        rule.onNodeWithTag("auth-password").performTextInput("Mirabelle-ui-test-42")
        rule.waitForIdle()
        rule.onNodeWithTag("auth-login").performScrollTo().performClick()
        waitForText("Recipes")
        relaunchActivity()
        waitForText("Recipes")
        rule.onNodeWithTag("nav-settings").performClick()
        waitForText("Import / Export")
        rule.onNodeWithTag("settings-logout").performScrollTo().performClick()
        waitForText("Sign in")
        relaunchActivity()
        waitForText("Sign in")
        rule.onNodeWithTag("nav-recipes").assertDoesNotExist()
        assertTrue(rule.onAllNodesWithText("Lemon Rice").fetchSemanticsNodes().isEmpty())
    }

    private fun waitForText(text: String) {
        rule.waitUntil(20_000) {
            rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForTag(tag: String) {
        rule.waitUntil(20_000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }
}
