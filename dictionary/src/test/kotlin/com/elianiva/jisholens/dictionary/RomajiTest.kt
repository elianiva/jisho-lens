package com.elianiva.jisholens.dictionary

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class RomajiTest {
    @Test
    fun `reads hepburn and keyboard spellings`() {
        val words = mapOf(
            "aimai" to "あいまい",
            "Taberu" to "たべる",
            "shashin" to "しゃしん",
            "syasin" to "しゃしん",
            "chotto" to "ちょっと",
            "matchi" to "まっち",
            "zasshi" to "ざっし",
            "ra-men" to "らーめん",
            "tōkyō" to "とうきょう",
            "fairu" to "ふぁいる",
            "jishou" to "じしょう",
            "shimbun" to "しんぶん",
        )
        assertEquals(words, words.mapValues { (romaji, _) -> Romaji.toHiragana(romaji) })
    }

    @Test
    fun `tells the syllabic n from the start of na`() {
        val words = mapOf(
            "kana" to "かな",
            "kanna" to "かんな",
            "kan'i" to "かんい",
            "kani" to "かに",
            "kinyuu" to "きにゅう",
            "kin'yuu" to "きんゆう",
            "sannin" to "さんにん",
            "honn" to "ほん",
            "shinbun" to "しんぶん",
        )
        assertEquals(words, words.mapValues { (romaji, _) -> Romaji.toHiragana(romaji) })
    }

    @Test
    fun `offers each kana that a spelling can stand for`() {
        assertEquals(listOf("おうきい", "おおきい"), Romaji.readings("ōkii"))
        assertEquals(listOf("つずく", "つづく"), Romaji.readings("tsuzuku"))
        assertEquals(listOf("あいまい"), Romaji.readings("aimai"))
        assertEquals(emptyList<String>(), Romaji.readings("hello"))
    }

    @Test
    fun `leaves english alone`() {
        listOf("hello", "eat", "dog", "to eat", "influence", "食べる", "", "-").forEach { assertNull(Romaji.toHiragana(it), it) }
    }
}
