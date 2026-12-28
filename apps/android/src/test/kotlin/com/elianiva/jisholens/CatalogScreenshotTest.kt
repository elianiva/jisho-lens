package com.elianiva.jisholens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion
import com.elianiva.jisholens.ui.screens.OnboardingContent
import com.elianiva.jisholens.ui.theme.JishoLensTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The end of the catalogue, which the onboarding preview does not scroll to. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CatalogScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
    fun onboardingCatalogueTail() {
        compose.setContent {
            JishoLensTheme(dynamicColor = false) {
                CompositionLocalProvider(LocalDecorativeMotion provides false) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                        OnboardingContent(onImport = {}, onSkip = {})
                    }
                }
            }
        }
        compose.onNodeWithText("Wikipedia (Japanese)").performScrollTo()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/app/8-catalogue-tail.png")
    }
}
