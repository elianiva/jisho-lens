package com.elianiva.jisholens.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GrammarTest {
    @Test
    fun `a godan verb moves through the row of its last kana`() {
        val okoru = grammarOf(setOf("v5r", "vi"), "おこる")
        assertEquals("らりるれろ".toList(), okoru.endings)
        assertEquals('る', okoru.ending)
        assertEquals(listOf('が'), okoru.particles)
        assertEquals("かきくけこ".toList(), grammarOf(setOf("v5k", "vt"), "かく").endings)
    }

    @Test
    fun `an ichidan verb ending in る keeps only る`() {
        val taberu = grammarOf(setOf("v1", "vt"), "たべる")
        assertEquals(listOf('る'), taberu.endings)
        assertEquals(listOf('を'), taberu.particles)
    }

    @Test
    fun `a suru noun shows the forms it takes`() {
        val gousei = grammarOf(setOf("n", "vs", "vt", "adj-no"), "ごうせい")
        assertTrue(gousei.noun)
        assertTrue(gousei.endings.isEmpty())
        assertEquals(listOf("する", "の"), gousei.forms)
        assertEquals(listOf('を'), gousei.particles)
    }
}
