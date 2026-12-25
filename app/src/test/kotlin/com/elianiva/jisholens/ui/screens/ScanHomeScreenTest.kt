package com.elianiva.jisholens.ui.screens

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.elianiva.jisholens.JishoLensApp
import com.elianiva.jisholens.dictionary.DictionaryRecord
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion
import com.elianiva.jisholens.ui.theme.JishoLensTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import java.io.FileNotFoundException

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScanHomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    /** Answers every launch at once with a photo, as if the reader had picked it. */
    private class Picker(private val photo: Uri) : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                @Suppress("UNCHECKED_CAST")
                dispatchResult(requestCode, photo as O)
            }
        }
    }

    @Test
    fun `a gallery photo that cannot be read says so and stays on the home screen`() {
        val app = ApplicationProvider.getApplicationContext<JishoLensApp>()
        runBlocking { app.container.dictionaries.first { it != null } }
        app.container.dictionaries.value = listOf(
            DictionaryRecord(1, "Jitendex", "1", 3, true, 0, null, 0L, mapOf("terms" to 1)),
        )
        // A cloud photo while the phone is offline.
        val photo = Uri.parse("content://photos/1")
        shadowOf(app.contentResolver).registerInputStreamSupplier(photo) { throw FileNotFoundException("offline") }
        val scanned = ArrayList<String>()
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides Picker(photo)) {
                JishoLensTheme(dynamicColor = false) {
                    ScanHomeScreen(app.container, onScan = scanned::add, onOpenDictionaries = {}, onSetUpLens = {}, onOpenWord = {})
                }
            }
        }

        compose.onNodeWithText("Gallery").performClick()

        compose.waitUntil(5_000) { ShadowToast.shownToastCount() > 0 }
        assertEquals("Can't open this photo", ShadowToast.getTextOfLatestToast())
        assertTrue(scanned.isEmpty())
    }

    @Test
    @Config(sdk = [35], qualifiers = "fa-w411dp-h891dp-xxhdpi")
    fun `the counts show their own digits where the phone writes Persian ones`() {
        compose.setContent {
            JishoLensTheme(dynamicColor = false) {
                CompositionLocalProvider(LocalDecorativeMotion provides false) {
                    ScanHomeContent(
                        hasDictionary = true,
                        onOpenDictionaries = {},
                        onCamera = {},
                        onGallery = {},
                        known = setOf("a", "b", "c", "d"),
                    )
                }
            }
        }
        // The reel for 4 holds the 4 and the 5 that waits below it.
        compose.onNodeWithContentDescription("4").assertExists()
        compose.onNodeWithText("4", useUnmergedTree = true).assertExists()
    }
}
