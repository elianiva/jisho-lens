package com.elianiva.jisholens.ui.components

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import org.junit.Assert.assertEquals
import com.elianiva.jisholens.ui.theme.JishoLensTheme
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GlossaryContentTest {
    @get:Rule
    val compose = createComposeRule()

    /** Jitendex stores a lone sense group as a single object, not an array. */
    @Test
    fun `lists render when content is one element`() {
        val json = Json.parseToJsonElement(
            """
            {"tag":"ul","content":{"tag":"li","content":[
              {"tag":"span","content":"noun"},
              {"tag":"ol","content":{"tag":"li","content":{"tag":"ul","content":[
                {"tag":"li","content":"skin"},{"tag":"li","content":"hide"}
              ]}}}
            ]}}
            """.trimIndent(),
        )
        compose.setContent {
            JishoLensTheme(dynamicColor = false) {
                GlossaryContent(json, dictionaryId = 1L, loadMedia = { _, _ -> null }, onQuery = {})
            }
        }
        compose.onNodeWithText("noun").assertExists()
        compose.onNodeWithText("skin").assertExists()
        compose.onNodeWithText("hide").assertExists()
    }

    /** A link covers its own words only, and a tap on it asks for the word it points at. */
    @Test
    fun `link spans only its anchor and queries its target`() {
        val json = Json.parseToJsonElement(
            """["See ", {"tag":"a","href":"?query=%E6%96%87%E5%AD%97%E9%80%9A%E3%82%8A&wildcards=off","content":"the main entry"}, " here"]""",
        )
        val queries = mutableListOf<String>()
        compose.setContent {
            JishoLensTheme(dynamicColor = false) {
                GlossaryContent(json, dictionaryId = 1L, loadMedia = { _, _ -> null }, onQuery = { queries += it })
            }
        }
        val text = compose.onNodeWithText("main entry", substring = true).fetchSemanticsNode()
            .config[SemanticsProperties.Text].single()
        val link = text.getLinkAnnotations(0, text.length).single()
        assertEquals("the main entry", text.substring(link.start, link.end))
        (link.item as LinkAnnotation.Clickable).linkInteractionListener!!.onClick(link.item)
        assertEquals(listOf("文字通り"), queries)
    }

    private fun shown(json: String): AnnotatedString {
        compose.setContent {
            JishoLensTheme(dynamicColor = false) {
                GlossaryContent(Json.parseToJsonElement(json), dictionaryId = 1L, loadMedia = { _, _ -> null }, onQuery = {})
            }
        }
        return compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNode()
            .config[SemanticsProperties.Text].single()
    }

    @Test
    fun `a link that is all its parent holds can be tapped`() {
        val text = shown("""{"tag":"li","content":{"tag":"a","href":"?query=x","content":"word"}}""")
        assertEquals("word", text.text)
        assertEquals(1, text.getLinkAnnotations(0, text.length).size)
    }

    @Test
    fun `every pair of a ruby element keeps its reading`() {
        val text = shown("""{"tag":"ruby","content":["漢",{"tag":"rp","content":"("},{"tag":"rt","content":"かん"},"字",{"tag":"rt","content":"じ"}]}""")
        assertEquals("漢字", text.text)
        assertEquals(
            listOf("漢" to "かん", "字" to "じ"),
            text.getStringAnnotations("ruby", 0, text.length).map { text.substring(it.start, it.end) to it.item },
        )
    }

    @Test
    fun `a rare kanji in its own piece gets no space beside it`() {
        assertEquals("𠮟る", shown("""[{"tag":"span","content":"𠮟"},"る"]""").text)
    }
}
