package com.elianiva.jisholens

import android.app.role.RoleManager
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.elianiva.jisholens.data.ImportState
import com.elianiva.jisholens.dictionary.DictionaryRecord
import com.elianiva.jisholens.dictionary.ImportSummary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** From the first dictionary to the lens being on, in the real app. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class LensSetupFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<JishoLensApp>()

    private fun waitFor(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun tap(text: String) {
        waitFor(text)
        compose.onNodeWithText(text).performClick()
    }

    @Test
    fun `onboarding waits for the whole starter set, then leads to the lens setup`() {
        val container = app.container
        runBlocking {
            container.settings.setOnboardingComplete(false)
            container.dictionaries.first { it != null }
        }
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            waitFor("Read Japanese\non any screen")
            container.importController.update(ImportState.Importing("KANJIDIC (2 of 4)", "Reading"))
            container.dictionaries.value = listOf(
                DictionaryRecord(1, "Jitendex", "1", 3, true, true, 0, null, 0L, true, true, mapOf("terms" to 1)),
            )
            compose.waitForIdle()
            compose.onNodeWithText("Read Japanese\non any screen").assertExists()

            container.importController.update(ImportState.Done(ImportSummary(1, "Jitendex", emptyMap(), 0), count = 4))
            tap("食べた")
            tap("Use it in any app")
            tap("Open settings")
            activity.moveToState(Lifecycle.State.STARTED).moveToState(Lifecycle.State.RESUMED)
            waitFor("Jisho Lens is\nnot chosen yet")

            shadowOf(app.getSystemService(RoleManager::class.java)).addHeldRole(RoleManager.ROLE_ASSISTANT)
            tap("Open settings")
            activity.moveToState(Lifecycle.State.STARTED).moveToState(Lifecycle.State.RESUMED)
            waitFor("Swipe up\nfrom a corner")
            tap("Skip")
            waitFor("Ready")

            // The tabs still return to the home screen, so Back from it leaves the app.
            tap("Settings")
            waitFor("Digital assistant")
            activity.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitFor("Ready")
            activity.onActivity { assertFalse(it.onBackPressedDispatcher.hasEnabledCallbacks()) }
        }
    }

    @Test
    fun `the home screen warns while another app is the assistant`() {
        val container = app.container
        runBlocking {
            container.settings.setOnboardingComplete(true)
            container.dictionaries.first { it != null }
        }
        container.dictionaries.value = listOf(
            DictionaryRecord(1, "Jitendex", "1", 3, true, true, 0, null, 0L, true, true, mapOf("terms" to 1)),
        )
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("The lens is off")
            tap("Try it")
            waitFor("Tap 食べた")
            tap("Skip")
            waitFor("The lens is off")
        }
    }
}
