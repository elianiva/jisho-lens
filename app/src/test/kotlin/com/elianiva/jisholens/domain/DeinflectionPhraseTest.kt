package com.elianiva.jisholens.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeinflectionPhraseTest {
    @Test
    fun `causative passive past reads as was made to eat`() {
        val phrase = deinflectionPhrase(
            reasons = listOf("past", "(unstressed infinitive)", "passive/potential", "causative"),
            gloss = "to eat; food",
        )
        assertEquals(listOf("causative", "passive or potential", "past"), phrase?.steps)
        assertEquals("was made to eat", phrase?.meaning)
    }

    @Test
    fun `a plain passive past is was eaten`() {
        val phrase = deinflectionPhrase(listOf("past", "passive"), "to eat")
        assertEquals(listOf("passive", "past"), phrase?.steps)
        assertEquals("was eaten", phrase?.meaning)
    }

    @Test
    fun `a causative without tense keeps the present`() {
        assertEquals("make (someone) eat", deinflectionPhrase(listOf("causative"), "to eat")?.meaning)
    }

    @Test
    fun `a past is one English verb`() {
        assertEquals("ate", deinflectionPhrase(listOf("past"), "to eat")?.meaning)
    }

    @Test
    fun `a negative past is did not eat`() {
        assertEquals("did not eat", deinflectionPhrase(listOf("past", "negative"), "to eat")?.meaning)
    }

    @Test
    fun `the words after an irregular verb stay`() {
        assertEquals("be eaten up", deinflectionPhrase(listOf("passive"), "to eat up")?.meaning)
        assertEquals("is making a blunder", deinflectionPhrase(listOf("teiru"), "to make a blunder")?.meaning)
    }

    @Test
    fun `polite is part of the chain but not the phrase`() {
        val phrase = deinflectionPhrase(listOf("past", "polite"), "to eat")
        assertEquals(listOf("polite", "past"), phrase?.steps)
        assertEquals("ate", phrase?.meaning)
    }

    @Test
    fun `the first sense loses to and its alternatives`() {
        val phrase = deinflectionPhrase(
            listOf("past", "passive", "causative"),
            "to live on (e.g. a salary), to live off, to subsist on",
        )
        assertEquals("was made to live on", phrase?.meaning)
    }

    @Test
    fun `structural steps alone have no chain`() {
        assertNull(deinflectionPhrase(listOf("(stem)", "('a' stem)"), "to eat"))
        assertNull(deinflectionPhrase(emptyList(), "to eat"))
    }

    @Test
    fun `an unknown reason stays visible`() {
        val phrase = deinflectionPhrase(listOf("slang"), "to eat")
        assertEquals(listOf("slang"), phrase?.steps)
        assertEquals("eat", phrase?.meaning)
    }

    @Test
    fun `the ladder adds one ending per named rule`() {
        val ladder = deinflectionLadder(
            reasons = listOf("past", "(ka stem)", "negative", "(mizenkei)", "passive/potential"),
            forms = listOf("見られなかった", "見られなか", "見られない", "見られな", "見られる", "見る"),
            gloss = "to see, to look; to examine",
        )
        assertEquals(
            listOf(
                LadderStep("見る", "", null, "see"),
                LadderStep("見られる", "られる", "passive or potential", "be seen"),
                LadderStep("見られない", "ない", "negative", "not be seen"),
                LadderStep("見られなかった", "かった", "past", "was not seen"),
            ),
            ladder,
        )
    }

    @Test
    fun `forms that do not line up give no ladder`() {
        assertEquals(emptyList<LadderStep>(), deinflectionLadder(listOf("past"), listOf("食べた"), "to eat"))
    }

    @Test
    fun `a missing gloss still gives the chain`() {
        val phrase = deinflectionPhrase(listOf("past"), null)
        assertEquals(listOf("past"), phrase?.steps)
        assertNull(phrase?.meaning)
    }
}
