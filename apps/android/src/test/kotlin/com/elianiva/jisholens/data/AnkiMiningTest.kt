package com.elianiva.jisholens.data

import android.app.Activity
import android.content.Intent
import com.elianiva.jisholens.core.RubySegment
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.PitchAccent
import com.elianiva.jisholens.domain.WordContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowResolveInfo

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AnkiMiningTest {
    private val entry = Entry(
        termId = 1,
        dictionaryId = 1,
        dictionaryTitle = "Jitendex",
        expression = "食べる",
        reading = "たべる",
        ruby = listOf(RubySegment("食", "た"), RubySegment("べ"), RubySegment("る")),
        tags = emptyList(),
        glossary = Json.parseToJsonElement("""["to eat; to consume"]""") as JsonArray,
        frequency = 412.0,
        score = 10.0,
        deinflection = "食べた",
        pitch = listOf(PitchAccent("たべる", 2)),
        senses = listOf("to eat", "to consume"),
    )

    @Test
    fun `the note carries the word in its sentence, with every value escaped for Anki`() {
        val note = buildAnkiNote(entry, WordContext("<A&B>を食べた。", 6, 9), note = "a < b\nsecond")
        assertEquals("食[た]べる", note.furigana)
        assertEquals("<ol><li>to eat</li><li>to consume</li></ol>", note.meaning)
        assertEquals("&lt;A&amp;B&gt;を<b>食べた</b>。", note.sentence)
        assertEquals("a &lt; b<br>second", note.note)
        assertEquals("412", note.frequency)
        assertEquals(
            """<span class="nakadaka"><span>た</span><span class="h d">べ</span><span>る</span></span>""",
            note.pitch,
        )
    }

    @Test
    fun `values follow the note type's own field order, and a renamed first field still gets the word`() {
        val note = buildAnkiNote(entry)
        assertEquals(listOf("たべる", "", "食べる"), note.fields(listOf("Reading", "Audio", "Word")))
        assertEquals(listOf("食べる", "たべる"), note.fields(listOf("Front", "Reading")))
    }

    @Test
    fun `the checksum is Anki's`() {
        // printf 食べる | sha1sum | cut -c1-8, read as a number
        assertEquals(567984260L, AnkiDroid.checksum("食べる"))
    }

    @Test
    fun `without AnkiDroid the card goes to the share sheet`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.openAnkiEditor(entry, null)
        val started = shadowOf(activity).nextStartedActivity
        assertNull(started.`package`)
        assertEquals(Intent.ACTION_CHOOSER, started.action)
    }

    @Test
    fun `without permission the card opens in AnkiDroid's note editor`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val editor = "org.openintents.action.CREATE_FLASHCARD"
        shadowOf(activity.packageManager).addResolveInfoForIntent(
            Intent(editor).setPackage(ANKI_PACKAGE),
            ShadowResolveInfo.newResolveInfo("AnkiDroid", ANKI_PACKAGE, "NoteEditor"),
        )
        activity.openAnkiEditor(entry, WordContext("ラーメンを食べた。", 5, 8))
        val started = shadowOf(activity).nextStartedActivity
        assertEquals(editor, started.action)
        assertEquals(ANKI_PACKAGE, started.`package`)
        assertEquals("食べる（たべる）", started.getStringExtra("SOURCE_TEXT"))
        assertEquals(true, started.getStringExtra("TARGET_TEXT").orEmpty().contains("ラーメンを食べた。"))
    }
}
