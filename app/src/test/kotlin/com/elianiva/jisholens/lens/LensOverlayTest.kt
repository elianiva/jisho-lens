package com.elianiva.jisholens.lens

import android.graphics.Rect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.IntSize
import com.elianiva.jisholens.ui.theme.JishoLensTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class LensOverlayTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `a swipe over the frozen page is not a tap, and a tap reports its page position`() {
        var tapped: Pair<Float, Float>? = null
        compose.setContent {
            JishoLensTheme(dynamicColor = false) {
                LensOverlayContent(
                    state = LensUiState(
                        lines = listOf(LensLine("日本語を読む", Rect(100, 600, 900, 900))),
                        scanning = false,
                    ),
                    screenSize = IntSize(1000, 2000),
                    loadMedia = { _, _ -> null },
                    lookUp = { emptyList() },
                    onTap = { x, y -> tapped = x to y },
                    onSelectCandidate = {},
                    onToggleKnown = {},
                    onExpand = {},
                    onCollapse = {},
                    onClearSelection = {},
                    onCopy = {},
                    onMine = {},
                    onToggleStudy = {},
                    onClose = {},
                )
            }
        }
        compose.waitForIdle()

        compose.onRoot().performTouchInput {
            swipe(start = Offset(500f, 1500f), end = Offset(500f, 900f), durationMillis = 200)
        }
        compose.waitForIdle()
        assertNull(tapped)

        // The page is letterboxed into the window, so its center stays the window's center.
        compose.onRoot().performTouchInput { click(center) }
        compose.waitForIdle()
        assertNotNull(tapped)
        val (x, y) = tapped!!
        assertEquals(500f, x, 2f)
        assertEquals(1000f, y, 2f)
    }

    @Test
    fun `a drag that starts on text slides the selection along, and one that starts off text does nothing`() {
        var tapped = 0
        val scrubbed = ArrayList<Pair<Float, Float>>()
        var ended = 0
        var state by mutableStateOf(
            LensUiState(lines = listOf(LensLine("日本語を読む", Rect(100, 600, 900, 900))), scanning = false),
        )
        compose.setContent {
            JishoLensTheme(dynamicColor = false) {
                LensOverlayContent(
                    state = state,
                    screenSize = IntSize(1000, 2000),
                    loadMedia = { _, _ -> null },
                    lookUp = { emptyList() },
                    onTap = { _, _ -> tapped++ },
                    onSelectCandidate = {},
                    onToggleKnown = {},
                    onExpand = {},
                    onCollapse = {},
                    onClearSelection = {},
                    onCopy = {},
                    onMine = {},
                    onClose = {},
                    onScrub = { x, y ->
                        scrubbed.add(x to y)
                        // The first word found opens the card, which must not cut the slide short.
                        state = state.copy(selectedLine = 0)
                    },
                    onScrubEnd = { ended++ },
                )
            }
        }
        compose.waitForIdle()

        // Frames run between the moves, as on a phone, so the card opens in the middle of the slide.
        var page: (Float, Float) -> Offset = { x, y -> Offset(x, y) }
        compose.onRoot().performTouchInput {
            val scale = minOf(width / 1000f, height / 2000f)
            val origin = Offset((width - 1000 * scale) / 2, (height - 2000 * scale) / 2)
            page = { x, y -> origin + Offset(x * scale, y * scale) }
            down(page(150f, 750f))
        }
        for (x in 250..850 step 100) {
            compose.waitForIdle()
            compose.onRoot().performTouchInput { moveTo(page(x.toFloat(), 750f)) }
        }
        compose.waitForIdle()
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(0, tapped)
        assertEquals(1, ended)
        // The finger is reported in page pixels as it moves along the line.
        assertEquals(750f, scrubbed.first().second, 2f)
        assertEquals(850f, scrubbed.last().first, 2f)
        assertTrue(scrubbed.size > 2)

        scrubbed.clear()
        compose.onRoot().performTouchInput {
            swipe(start = Offset(width / 2f, height * 0.75f), end = Offset(width / 2f, height * 0.4f), durationMillis = 200)
        }
        compose.waitForIdle()
        assertTrue(scrubbed.isEmpty())
        assertEquals(1, ended)
        assertEquals(0, tapped)
    }

    @Test
    fun `TalkBack can activate a line, which looks up the word at its middle`() {
        var tapped: Pair<Float, Float>? = null
        compose.setContent {
            JishoLensTheme(dynamicColor = false) {
                LensOverlayContent(
                    state = LensUiState(
                        lines = listOf(LensLine("日本語を読む", Rect(100, 600, 900, 900))),
                        scanning = false,
                    ),
                    screenSize = IntSize(1000, 2000),
                    loadMedia = { _, _ -> null },
                    lookUp = { emptyList() },
                    onTap = { x, y -> tapped = x to y },
                    onSelectCandidate = {},
                    onToggleKnown = {},
                    onExpand = {},
                    onCollapse = {},
                    onClearSelection = {},
                    onCopy = {},
                    onMine = {},
                    onClose = {},
                )
            }
        }
        compose.onNodeWithContentDescription("日本語を読む").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(500f to 750f, tapped)
    }
}
