package com.elianiva.jisholens.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.elianiva.jisholens.domain.EarlierMeeting
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.ScanWord
import com.elianiva.jisholens.domain.WordContext
import com.elianiva.jisholens.ui.components.AnkiStatus
import com.elianiva.jisholens.ui.components.LocalWordStudy
import com.elianiva.jisholens.ui.components.WordStudy
import com.elianiva.jisholens.ui.theme.JishoLensTheme
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ReaderContentTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `a card added from the reader carries the sentence of the tapped word`() {
        val added = ArrayList<WordContext?>()
        val study = object : WordStudy {
            override fun anki(entry: Entry) = AnkiStatus.Absent
            override suspend fun checkAnki(entry: Entry) = Unit
            override fun addToAnki(entry: Entry, context: WordContext?) { added += context }
            override fun isKnown(expression: String) = false
            override fun setKnown(expression: String, known: Boolean) = Unit
            override fun earlier(entry: Entry, context: WordContext?): EarlierMeeting? = null
        }
        val entry = Entry(
            termId = 1,
            dictionaryId = 1,
            dictionaryTitle = "Jitendex",
            expression = "食べる",
            reading = "たべる",
            ruby = emptyList(),
            tags = emptyList(),
            glossary = JsonArray(listOf(JsonPrimitive("to eat"))),
            senses = listOf("to eat"),
            frequency = null,
            score = 0.0,
            deinflection = null,
        )
        val state = ReaderUiState(
            fileName = "chapter-01.txt",
            lines = listOf("昨日は雨だった。", "店に入った。ラーメンを食べた。"),
            selectedLine = 1,
            candidates = listOf(ScanWord("食べた", 11, 14, listOf(entry))),
        )
        compose.setContent {
            JishoLensTheme(dynamicColor = false) {
                CompositionLocalProvider(LocalWordStudy provides study) {
                    ReaderContent(
                        state = state,
                        notes = emptyMap(),
                        loadMedia = { _, _ -> null },
                        lookUp = { emptyList() },
                        onOpenFile = {},
                        onTap = { _, _ -> },
                        onSelectCandidate = {},
                        onExpand = {},
                        onCollapse = {},
                        onClearSelection = {},
                        onCopy = {},
                        onSaveNote = { _, _ -> },
                    )
                }
            }
        }

        compose.onNodeWithContentDescription("Add 食べる to Anki").performClick()

        assertEquals(listOf(WordContext("ラーメンを食べた。", 5, 8)), added)
    }
}
