package com.elianiva.jisholens.lens

import android.graphics.Rect
import com.elianiva.jisholens.domain.ScanWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The selected word while the live camera reads page after page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LiveWordTest {
    /** A line of characters 40 wide and high. */
    private fun line(text: String, left: Int, top: Int) =
        LensLine(text, Rect(left, top, left + text.length * 40, top + 40), text.indices.map { Rect(left + it * 40, top, left + it * 40 + 40, top + 40) })

    private val selected = LensUiState(
        lines = listOf(line("水を飲む。水が冷たい。", 100, 200)),
        scanning = false,
        selectedLine = 0,
        candidates = listOf(ScanWord("水", 5, 6, emptyList())),
    )

    @Test
    fun `the word stays selected when its line is read differently, and its twin does not take its place`() {
        val moved = selected.wordBox!!.let { Rect(it).apply { offset(30, 500) } }
        // The line now starts one character earlier, and another line comes before it.
        val next = selected.follow(listOf(line("お知らせ", 100, 100), line("「水を飲む。水が冷たい。", 90, 700)), moved)
        assertEquals(1, next.selectedLine)
        assertEquals(6, next.word?.start)
        assertEquals("水が冷たい。", next.context?.text)
    }

    @Test
    fun `the card keeps its word and its sentence after the camera turns away, and the mark returns with the text`() {
        val away = selected.follow(emptyList(), null)
        assertNull(away.wordBox)
        assertEquals("水", away.word?.surface)
        assertEquals("水が冷たい。", away.context?.text)
        val back = away.follow(selected.lines, selected.wordBox)
        assertEquals(selected.wordBox, back.wordBox)
    }
}
