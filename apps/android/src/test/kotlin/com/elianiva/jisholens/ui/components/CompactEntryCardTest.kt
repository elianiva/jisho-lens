package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.ui.theme.JishoLensTheme
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi")
class CompactEntryCardTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `a long reading moves under the headword instead of hiding it`() {
        val entry = Entry(
            termId = 1,
            dictionaryId = 1,
            dictionaryTitle = "JMdict",
            expression = "国際連合安全保障理事会",
            reading = "こくさいれんごうあんぜんほしょうりじかい",
            ruby = emptyList(),
            tags = emptyList(),
            glossary = JsonArray(listOf(JsonPrimitive("United Nations Security Council"))),
            senses = listOf("United Nations Security Council"),
            frequency = null,
            score = 0.0,
            deinflection = null,
        )
        compose.setContent {
            JishoLensTheme(dynamicColor = false) {
                CompactEntryCard(entry = entry, onExpand = {}, modifier = Modifier.width(330.dp), actions = {})
            }
        }

        val headword = compose.onNodeWithText(entry.expression, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val reading = compose.onNodeWithText(entry.reading, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("headword is ${headword.right - headword.left} wide", headword.right - headword.left > 150.dp)
        assertTrue("reading starts above the headword's bottom", reading.top >= headword.bottom - 1.dp)
    }
}
