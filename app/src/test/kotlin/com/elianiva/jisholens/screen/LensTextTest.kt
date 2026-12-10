package com.elianiva.jisholens.screen

import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LensTextTest {
    /** A line whose characters have uneven widths, as OCR symbol boxes do. */
    private fun unevenLine(): LensLine {
        val text = "ラーメンを食べた。"
        val widths = listOf(50, 20, 50, 50, 40, 90, 40, 40, 20)
        var left = 100
        val characters = widths.map { width -> Rect(left, 200, left + width, 280).also { left += width } }
        return LensLine(text, Rect(100, 200, left, 280), characters)
    }

    @Test
    fun `a tap lands on the character box under the finger, not an even share`() {
        val line = unevenLine()
        val food = line.text.indexOf('食')
        // 食 spans 310 to 400. An even split of the 400 px line would put x = 395 on べ.
        assertEquals(food, line.characterAt(395f, 240f))
        val word = line.wordRect(food, food + 3)
        assertEquals(310, word.left)
        assertEquals(480, word.right)
    }

    @Test
    fun `a line without character boxes maps a tap across its width`() {
        val line = LensLine("あ".repeat(10), Rect(0, 0, 400, 40))
        assertEquals(0, line.characterAt(1f, 20f))
        assertEquals(9, line.characterAt(399f, 20f))
        val word = line.wordRect(2, 4)
        assertEquals(80, word.left)
        assertEquals(160, word.right)
    }

    @Test
    fun `a tap between lines still picks the nearest line and a far tap picks none`() {
        val lines = listOf(
            LensLine("日本語を読む", Rect(0, 100, 500, 160)),
            LensLine("楽しいですね", Rect(0, 300, 500, 360)),
        )
        assertEquals(0, lensLineAt(lines, 100f, 150f))
        assertEquals(0, lensLineAt(lines, 100f, 190f))
        assertEquals(1, lensLineAt(lines, 100f, 350f))
        assertEquals(-1, lensLineAt(lines, 100f, 800f))
    }

    @Test
    fun `a tap on a space moves to the nearest word character`() {
        val line = LensLine("食べた ラーメン", Rect(0, 0, 140, 20))
        val space = line.text.indexOf(' ')
        assertNotEquals(space, line.nearestWordOffset(space))
        assertTrue(!line.text[line.nearestWordOffset(space)].isWhitespace())
    }

    @Test
    fun `a line is the same line after others are added above it`() {
        val before = LensLine("日本語", Rect(40, 700, 300, 760))
        val after = LensLine("日本語", Rect(42, 702, 301, 758))
        val other = LensLine("日本語", Rect(40, 1200, 300, 1260))
        assertTrue(before.sameAs(after))
        assertTrue(!before.sameAs(other))
    }
}
