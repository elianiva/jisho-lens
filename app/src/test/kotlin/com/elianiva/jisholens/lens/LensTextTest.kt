package com.elianiva.jisholens.lens

import android.graphics.Rect
import com.elianiva.jisholens.domain.sentenceAround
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

    /** A row of [text] with even character boxes, [size] pixels per character. */
    private fun row(text: String, left: Int, top: Int, size: Int = 40): LensLine {
        val characters = text.indices.map { Rect(left + it * size, top, left + (it + 1) * size, top + size) }
        return LensLine(text, Rect(left, top, left + text.length * size, top + size), characters)
    }

    /** A column of [text] read top to bottom. */
    private fun column(text: String, left: Int, top: Int, size: Int = 40): LensLine {
        val characters = text.indices.map { Rect(left, top + it * size, left + size, top + (it + 1) * size) }
        return LensLine(text, Rect(left, top, left + size, top + text.length * size), characters)
    }

    @Test
    fun `a sentence that wraps reads as one line, past the furigana between its rows`() {
        val first = row("今日は友達とラーメンを食べに行っ", 40, 100)
        val furigana = row("ともだち", 240, 148, size = 14)
        val second = row("た。美味しかった", 40, 166)
        val merged = mergeWrappedLines(listOf(second, furigana, first))

        // The furigana is dropped: the lens draws its own, and it would catch taps aimed at the word.
        assertEquals(listOf("今日は友達とラーメンを食べに行った。美味しかった"), merged.map { it.text })
        val sentence = merged.single()
        // A tap on where the furigana was finds the text, not nothing.
        assertEquals(0, lensLineAt(merged, 250f, 155f))
        // A tap on the second row lands on its own character, after the first row's.
        val ta = sentence.characterAt(60f, 186f)
        assertEquals('た', sentence.text[ta])
        assertEquals(first.text.length, ta)
        assertEquals(0, lensLineAt(merged, 60f, 186f))
        // The word cut by the wrap is boxed on the row where it starts.
        val go = sentence.text.indexOf("行った")
        assertEquals(first.rect.bottom, sentence.wordRect(go, go + 3).bottom)
    }

    @Test
    fun `a last row of one character joins, though its box is taller than its text`() {
        // Boxes that PP-OCR returned for 20 sp text on a 720 px wide screen.
        val text = "その声は曖昧で、どこから来るの"
        val first = LensLine(text, Rect(46, 659, 646, 703), text.indices.map { Rect(46 + it * 40, 659, 86 + it * 40, 703) })
        val box = Rect(37, 740, 98, 796)
        val merged = mergeWrappedLines(listOf(first, LensLine("か", box, listOf(box))))
        assertEquals(listOf("その声は曖昧で、どこから来るのか"), merged.map { it.text })
    }

    @Test
    fun `a heading does not join the smaller text under it, and a short row does not join a longer one`() {
        val heading = row("設定", 40, 100, size = 60)
        val body = row("ネットワークとインターネット", 40, 170)
        val title = row("通知", 40, 300)
        val subtitle = row("履歴、会話、アラーム", 40, 345)
        // A settings title over its slightly smaller, shorter summary.
        val setting = row("ネットワークとインターネット", 40, 500, size = 48)
        val summary = row("モバイル、アクセスポイント", 40, 552, size = 39)
        assertEquals(6, mergeWrappedLines(listOf(heading, body, title, subtitle, setting, summary)).size)
    }

    @Test
    fun `a column that OCR split in two is one column again`() {
        val head = column("吾輩", 500, 100)
        val rest = column("はここで始めて人間というものを見た。", 500, 185)
        val merged = mergeWrappedLines(listOf(rest, head))
        assertEquals(listOf("吾輩はここで始めて人間というものを見た。"), merged.map { it.text })
        assertEquals(1, merged.single().rows.size)
    }

    @Test
    fun `vertical columns wrap right to left`() {
        val right = column("吾輩は猫である。名前", 500, 100)
        val left = column("はまだ無い。", 440, 100)
        val merged = mergeWrappedLines(listOf(left, right))
        assertEquals(listOf("吾輩は猫である。名前はまだ無い。"), merged.map { it.text })
        assertTrue(merged.single().vertical)
    }

    @Test
    fun `the sentence around a word stops at the sentence ends and keeps its closing quote`() {
        val line = LensLine("雨だった。彼は「もう帰る」と言った。また明日。", Rect(0, 0, 100, 10))
        val word = line.text.indexOf("帰る")
        assertEquals("彼は「もう帰る」と言った。", sentenceAround(line.text, word, word + 2).text)
        assertEquals("また明日。", sentenceAround(line.text, line.text.indexOf("明日"), line.text.indexOf("明日") + 2).text)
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
