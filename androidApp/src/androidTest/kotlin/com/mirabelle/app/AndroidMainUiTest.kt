package com.mirabelle.app

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidMainUiTest {
    @get:Rule(order = 0) val rule = createComposeRule()
    @get:Rule(order = 1)
    val failureCapture =
        object : TestWatcher() {
            override fun failed(e: Throwable, description: Description) {
                runCatching { saveFailureScreenshot(description.methodName.orEmpty()) }
            }

            override fun finished(description: Description) {
                if (::scenario.isInitialized) scenario.close()
            }
        }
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

    @Test
    fun mainTabsShowSeededItems() {
        waitForText("Lemon Rice")
        rule.onNodeWithTag("nav-wines").performClick()
        waitForText("Ruby Hill")
        rule.onNodeWithTag("nav-drinks").performClick()
        waitForText("Juniper Gin")
        rule.onNodeWithTag("nav-cocktails").performClick()
        waitForText("Lime Fizz")
        rule.onNodeWithTag("nav-dinners").performClick()
        waitForText("Sunday Supper")
        rule.onNodeWithTag("nav-shopping").performClick()
        waitForText("Shopping list")
        rule.onNodeWithTag("nav-settings").performClick()
        waitForText("Import / Export")
        rule.onNodeWithTag("nav-recipes").performClick()
        waitForText("Lemon Rice")
    }

    @Test
    fun wineAndDrinkCanBeCreatedAndReopened() {
        waitForText("Lemon Rice")
        rule.onNodeWithTag("nav-wines").performClick()
        waitForText("Ruby Hill")
        rule.onNodeWithText("New wine").performClick()
        waitForText("New Wine")
        rule.onNodeWithTag("wine-name").performTextInput("Android UI Red")
        rule.onNodeWithTag("wine-producer").performScrollTo().performTextInput("Test Winery")
        rule.onNodeWithTag("wine-country").performScrollTo().performTextInput("France")
        rule.onNodeWithTag("wine-save").performClick()
        openListItem("Android UI Red")
        waitForText("Test Winery")
        waitForText("Country")
        waitForText("Edit")
        rule.onNodeWithText("Edit").performClick()
        waitForText("Edit Wine")
        waitForTag("wine-name")
        rule.onNodeWithTag("wine-name").performTextClearance()
        rule.onNodeWithTag("wine-name").performTextInput("Android UI Red Edited")
        rule.onNodeWithTag("wine-save").performClick()
        waitForText("Android UI Red Edited")
        waitForText("Country")
        rule.onNodeWithTag("nav-drinks").performClick()
        waitForText("Juniper Gin")
        rule.onNodeWithText("New drink").performClick()
        waitForText("New Drink")
        rule.onNodeWithTag("drink-name").performTextInput("Android UI Tonic")
        rule.onNodeWithTag("drink-save").performClick()
        openListItem("Android UI Tonic")
        waitForText("ABV")
        waitForText("Edit")
        rule.onNodeWithText("Edit").performClick()
        waitForText("Edit Drink")
        waitForTag("drink-name")
        rule.onNodeWithTag("drink-name").performTextClearance()
        rule.onNodeWithTag("drink-name").performTextInput("Android UI Tonic Edited")
        rule.onNodeWithTag("drink-save").performClick()
        waitForText("Android UI Tonic Edited")
        waitForText("ABV")
    }

    @Test
    fun cocktailAndDinnerCanBeCreatedAndReopened() {
        waitForText("Lemon Rice")
        rule.onNodeWithTag("nav-cocktails").performClick()
        waitForText("Lime Fizz")
        rule.onNodeWithText("New cocktail").performClick()
        waitForText("New Cocktail")
        rule.onNodeWithTag("cocktail-name").performTextInput("Android UI Spritz")
        rule.onNodeWithTag("cocktail-ingredient-0").performScrollTo().performTextInput("lime")
        rule.onNodeWithTag("cocktail-quantity-0").performScrollTo().performTextInput("30")
        rule.onNodeWithTag("cocktail-unit-0").performScrollTo().performTextInput("ml")
        rule.onNodeWithTag("cocktail-step-0").performScrollTo().performTextInput("Mix and serve.")
        rule.onNodeWithTag("cocktail-save").performClick()
        openListItem("Android UI Spritz")
        waitForText("Mix and serve.")
        waitForText("30 ml")
        rule.onNodeWithText("Edit").performClick()
        waitForText("Edit Cocktail")
        waitForTag("cocktail-name")
        rule.onNodeWithTag("cocktail-name").performTextClearance()
        rule.onNodeWithTag("cocktail-name").performTextInput("Android UI Spritz Edited")
        rule.onNodeWithTag("cocktail-save").performClick()
        waitForText("Android UI Spritz Edited")
        waitForText("30 ml")
        rule.onNodeWithTag("nav-dinners").performClick()
        waitForText("Sunday Supper")
        rule.onNodeWithText("New dinner").performClick()
        waitForText("New Dinner")
        waitForText("Add recipe")
        rule.onNodeWithText("Add recipe").performScrollTo().performClick()
        waitForText("Choose a recipe")
        rule.onNodeWithText("Lemon Rice").performClick()
        waitForText("Add wine")
        waitForTag("dinner-name")
        rule.onNodeWithTag("dinner-name").performTextInput("Android UI Dinner")
        rule.onNodeWithTag("dinner-save").performClick()
        openListItem("Android UI Dinner")
        waitForText("Lemon Rice")
        waitForText("Cook")
    }

    @Test
    fun seededDetailsShowTheirContent() {
        waitForText("Lemon Rice")
        rule.onNodeWithTag("nav-wines").performClick()
        waitForText("Ruby Hill")
        rule.onNodeWithText("Ruby Hill").performClick()
        waitForText("Bordeaux")
        rule.onNodeWithTag("nav-cocktails").performClick()
        waitForText("Lime Fizz")
        rule.onNodeWithText("Lime Fizz").performClick()
        waitForText("Ingredients")
        rule.onNodeWithTag("nav-dinners").performClick()
        waitForText("Sunday Supper")
        rule.onNodeWithText("Sunday Supper").performClick()
        waitForText("Lemon Rice")
    }

    @Test
    fun recipeValidationAndEditPersist() {
        waitForText("Lemon Rice")
        rule.onNodeWithTag("recipe-add").performClick()
        waitForText("New Recipe")
        rule.onNodeWithTag("recipe-save").performClick()
        waitForText("Name is required")
        rule.onNodeWithTag("recipe-name").performTextInput("Android UI Rice")
        rule.onNodeWithTag("recipe-time").performTextInput("12")
        rule.onNodeWithTag("recipe-servings").performTextInput("2")
        rule.onNodeWithTag("recipe-ingredient-0").performScrollTo().performTextInput("rice")
        rule.onNodeWithTag("recipe-quantity-0").performScrollTo().performTextInput("100")
        rule.onNodeWithTag("recipe-unit-0").performScrollTo().performTextInput("g")
        rule.onNodeWithTag("recipe-step-0").performScrollTo().performTextInput("Rinse rice.")
        rule.onNodeWithTag("recipe-save").performClick()
        waitForTag("recipe-search")
        enterRecipeSearch("Android UI Rice")
        openListItem("Android UI Rice")
        waitForTag("recipe-edit")
        rule.onNodeWithTag("recipe-edit").performClick()
        waitForText("Edit Recipe")
        waitForTag("recipe-name")
        rule.onNodeWithTag("recipe-name").performTextClearance()
        rule.onNodeWithTag("recipe-name").performTextInput("Android UI Rice Edited")
        rule.onNodeWithTag("recipe-save").performClick()
        waitForTag("recipe-shopping")
        waitForText("Android UI Rice Edited")
        rule.onNodeWithTag("recipe-shopping").performClick()
        waitForText("Added to shopping list")
        rule.onNodeWithTag("nav-shopping").performClick()
        waitForText("0 of")
        scrollToListItem("Rice")
        rule.waitForIdle()
        rule
            .onNode(hasText("Rice") and hasClickAction())
            .performSemanticsAction(SemanticsActions.OnClick)
        waitForText("1 of")
        scenario.recreate()
        waitForText("1 of")
        rule.onNodeWithTag("nav-recipes").performClick()
        waitForTag("recipe-search")
        enterRecipeSearch("Android UI Rice Edited")
        openListItem("Android UI Rice Edited")
        waitForTag("recipe-edit")
        rule.onNodeWithTag("recipe-edit").performClick()
        waitForText("Edit Recipe")
        rule.onNodeWithText("Delete").performClick()
        waitForText("Delete Recipe")
        rule.onAllNodesWithText("Delete").onLast().performClick()
        waitForTag("recipe-search")
        enterRecipeSearch("Android UI Rice Edited")
        waitForText("No results for \"Android UI Rice Edited\"")
    }

    @Test
    fun cookingAndSettingsOpen() {
        waitForText("Lemon Rice")
        rule.onNodeWithText("Lemon Rice").performClick()
        waitForTag("recipe-cook")
        rule.onNodeWithTag("recipe-cook").performClick()
        waitForText("Rinse the rice.")
        rule.onNodeWithTag("cooking-next").performClick()
        waitForText("Cook the rice.")
        rule.onNodeWithTag("nav-settings").performClick()
        waitForText("Import / Export")
        rule.onNodeWithText("Import measurement units").performScrollTo().performClick()
        waitForTag("unit-input")
        rule.onNodeWithTag("unit-input").performTextInput("uiunit")
        rule.onNodeWithText("Add").performClick()
        waitForText("Added uiunit")
        rule.onNodeWithTag("unit-delete-uiunit").performScrollTo().performClick()
        waitForText("Deleted uiunit")
    }

    @Test
    fun recipePortionsScaleIngredients() {
        waitForText("Lemon Rice")
        rule.onNodeWithText("Lemon Rice").performClick()
        waitForText("100 g")
        rule.onNodeWithContentDescription("Increase servings").performClick()
        waitForText("150 g")
        rule.onNodeWithContentDescription("Decrease servings").performClick()
        waitForText("100 g")
    }

    @Test
    fun dinnerCookingResumesAtSavedStep() {
        waitForText("Lemon Rice")
        rule.onNodeWithTag("nav-dinners").performClick()
        waitForText("Sunday Supper")
        rule.onNodeWithText("Sunday Supper").performClick()
        waitForText("Cook")
        rule.onNodeWithText("Cook").performClick()
        waitForText("Rinse the rice.")
        rule.onNodeWithTag("cooking-next").performClick()
        waitForText("Cook the rice.")
        rule.onNodeWithContentDescription("Go back").performClick()
        waitForText("Cook")
        rule.onNodeWithText("Cook").performClick()
        waitForText("Cook the rice.")
    }

    @Test
    fun imagePickerCancelKeepsRecipeDraft() {
        waitForText("Lemon Rice")
        rule.onNodeWithTag("recipe-add").performClick()
        waitForText("New Recipe")
        waitForTag("recipe-name")
        rule.onNodeWithTag("recipe-name").performTextInput("Android image draft")
        rule.onNodeWithTag("recipe-name").assertTextContains("Android image draft")
        rule.onNodeWithTag("recipe-choose-image").performClick()
        cancelExternalPicker()
        rule.waitForIdle()
        waitForTag("recipe-name")
        rule.onNodeWithTag("recipe-name").assertTextContains("Android image draft")
    }

    @Test
    fun cancelRecipeDraftLeavesListUnchanged() {
        waitForText("Lemon Rice")
        rule.onNodeWithTag("recipe-add").performClick()
        rule.onNodeWithTag("recipe-name").performTextInput("Discarded Android draft")
        rule.onNodeWithContentDescription("Cancel").performClick()
        waitForText("Lemon Rice")
        assertTrue(
            rule.onAllNodesWithText("Discarded Android draft").fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun languageChoiceSurvivesRelaunch() {
        waitForText("Lemon Rice")
        rule.onNodeWithTag("nav-settings").performClick()
        rule.onNodeWithText("Français").performScrollTo().performClick()
        waitForText("Recettes")
        scenario.recreate()
        waitForText("Recettes")
        rule.onNodeWithTag("nav-settings").performClick()
        rule.onNodeWithText("English").performScrollTo().performClick()
        waitForText("Recipes")
    }

    @Test
    fun pickerCancelReturnsToSettings() {
        waitForText("Lemon Rice")
        rule.onNodeWithTag("nav-settings").performClick()
        waitForText("Import archive")
        rule.onNodeWithTag("settings-import").performScrollTo().performClick()
        cancelExternalPicker()
        rule.waitForIdle()
        waitForText("Import / Export")
    }

    private fun cancelExternalPicker() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation

        fun pickerIsOpen(): Boolean {
            if (scenario.state == Lifecycle.State.RESUMED) return false
            var appHasFocus = true
            scenario.onActivity { appHasFocus = it.hasWindowFocus() }
            return !appHasFocus
        }

        rule.waitUntil(20_000) { pickerIsOpen() }
        var backActions = 0
        var nextBack = 0L
        rule.waitUntil(20_000) {
            if (scenario.state == Lifecycle.State.RESUMED) return@waitUntil true
            val now = SystemClock.elapsedRealtime()
            if (backActions < 3 && now >= nextBack && pickerIsOpen()) {
                assertTrue(automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
                backActions++
                nextBack = now + 3_000
            }
            false
        }
        assertTrue("The picker closed before Back was sent", backActions > 0)
    }

    private fun waitForText(text: String) {
        rule.waitUntil(20_000) {
            rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForTag(tag: String) {
        rule.waitUntil(20_000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun openListItem(name: String) {
        scrollToListItem(name)
        rule.onAllNodesWithText(name).onLast().performClick()
    }

    private fun scrollToListItem(name: String) {
        rule.waitUntil(20_000) {
            runCatching {
                    rule
                        .onNode(hasScrollToIndexAction())
                        .performScrollToNode(hasText(name, substring = true))
                    rule.onAllNodesWithText(name).fetchSemanticsNodes().isNotEmpty()
                }
                .getOrDefault(false)
        }
    }

    private fun enterRecipeSearch(text: String) {
        val field = rule.onNode(hasAnyAncestor(hasTestTag("recipe-search")) and hasSetTextAction())
        field.performTextClearance()
        field.performTextInput(text)
    }

    private fun saveFailureScreenshot(methodName: String) {
        if (!::scenario.isInitialized) return
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val arguments = InstrumentationRegistry.getArguments()
        val runId = arguments.getString("mirabelleUiRunId").orEmpty()
        val outputRoot =
            arguments.getString("additionalTestOutputDir")?.takeIf { it.isNotBlank() }?.let(::File)
                ?: instrumentation.targetContext.getExternalFilesDir("ui-failures")
                ?: return
        val directory = File(outputRoot, "mirabelle-ui/$runId")
        directory.mkdirs()
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        try {
            val safeName = methodName.replace(Regex("[^A-Za-z0-9_-]"), "_")
            File(directory, "$safeName.png").outputStream().use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
        } finally {
            bitmap.recycle()
        }
    }
}
