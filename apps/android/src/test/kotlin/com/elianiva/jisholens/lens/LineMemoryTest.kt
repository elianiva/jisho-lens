package com.elianiva.jisholens.lens

import android.graphics.Rect
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LineMemoryTest {
    private val size = IntSize(800, 1600)
    private val top = Rect(100, 200, 500, 240)
    private val middle = Rect(100, 780, 500, 820)
    private val still = Homography.Identity

    private fun line(text: String, rect: Rect) = LensLine(
        text,
        Rect(rect),
        text.indices.map { Rect(rect.left + it * rect.width() / text.length, rect.top, rect.left + (it + 1) * rect.width() / text.length, rect.bottom) },
    )

    private fun moved(rect: Rect, x: Int, y: Int) = Rect(rect).apply { offset(x, y) }

    @Test
    fun `new lines are read from the middle out, and a line that reads the same twice is done`() {
        val memory = LineMemory()
        assertEquals(listOf(1, 0), memory.turn(listOf(top, middle), null, size).order)
        memory.read(0, line("駅の出口", top))
        memory.read(1, line("右に曲がる", middle))

        val second = memory.turn(listOf(top, middle), still, size)
        assertFalse(second.fresh)
        assertEquals(setOf(0, 1), second.order.toSet())
        memory.read(0, line("駅の出口", top))
        memory.read(1, line("右に曲がる道", middle))

        // The second line read differently, so it alone is read a third time.
        assertEquals(listOf(1), memory.turn(listOf(top, middle), still, size).order)
        assertEquals(listOf("駅の出口", "右に曲がる道"), memory.lines.map { it.text })
    }

    @Test
    fun `lines keep their text and their characters when the camera moves`() {
        val memory = LineMemory()
        memory.turn(listOf(top), null, size)
        memory.read(0, line("駅の出口", top))
        val shifted = moved(top, 60, 300)
        memory.turn(listOf(shifted), Homography.scaled(1.0, 60.0, 300.0), size)
        val carried = memory.lines.single()
        assertEquals("駅の出口", carried.text)
        assertEquals(shifted, carried.rect)
        assertEquals(moved(Rect(200, 200, 300, 240), 60, 300), carried.characters[1])
    }

    @Test
    fun `a line without Japanese does not keep the camera reading`() {
        val memory = LineMemory()
        memory.turn(listOf(top), null, size)
        memory.read(0, null)
        assertFalse(memory.turn(listOf(top), still, size).fresh)
        memory.read(0, null)
        assertTrue(memory.settled)
        assertTrue(memory.lines.isEmpty())
    }

    @Test
    fun `a settled line is read again once it is much closer`() {
        val memory = LineMemory()
        memory.turn(listOf(top), null, size)
        memory.read(0, line("駅の出口", top))
        memory.turn(listOf(top), still, size)
        memory.read(0, line("駅の出口", top))
        assertTrue(memory.turn(listOf(top), still, size).order.isEmpty())
        val close = Rect(200, 400, 1000, 480)
        assertEquals(listOf(0), memory.turn(listOf(close), Homography.scaled(2.0, 0.0, 0.0), IntSize(1600, 1600)).order)
    }

    @Test
    fun `a line that one blurred frame misses stays, and goes when the next misses it too`() {
        val memory = LineMemory()
        memory.turn(listOf(top, middle), null, size)
        memory.read(0, line("駅の出口", top))
        memory.read(1, line("右に曲がる", middle))
        memory.turn(listOf(middle), still, size)
        assertEquals(2, memory.lines.size)
        memory.turn(listOf(middle), still, size)
        assertEquals(listOf("右に曲がる"), memory.lines.map { it.text })
    }

    @Test
    fun `another page starts empty`() {
        val memory = LineMemory()
        memory.turn(listOf(top), null, size)
        memory.read(0, line("駅の出口", top))
        assertTrue(memory.turn(listOf(top), null, size).fresh)
        assertTrue(memory.lines.isEmpty())
    }
}
