package com.elianiva.jisholens.domain

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class WordMemoryTest {
    private val tokyo = ZoneId.of("Asia/Tokyo")
    private fun at(day: Int, hour: Int, minute: Int = 0, month: Int = 12) =
        ZonedDateTime.of(2026, month, day, hour, minute, 0, 0, tokyo).toInstant().toEpochMilli()

    private fun entry(word: String, reading: String = "", frequency: Double? = null) = Entry(
        termId = 1,
        dictionaryId = 1,
        dictionaryTitle = "Jitendex",
        expression = word,
        reading = reading,
        ruby = emptyList(),
        tags = emptyList(),
        glossary = JsonArray(listOf(JsonPrimitive("gloss of $word"))),
        senses = listOf("gloss of $word"),
        frequency = frequency,
        score = 0.0,
        deinflection = null,
    )

    @Test
    fun `a second look within ten minutes is the same lookup, and a later one counts again`() {
        val first = emptyList<WordMemory>().lookedUp(entry("猫"), null, at(1, 9))
        assertEquals(1, first.lookedUp(entry("猫"), null, at(1, 9, 9)).single().times.size)
        assertEquals(2, first.lookedUp(entry("猫"), null, at(1, 9, 10)).single().times.size)
    }

    @Test
    fun `two readings of one spelling are two words`() {
        val words = emptyList<WordMemory>()
            .lookedUp(entry("辛い", "からい"), null, at(1, 9))
            .lookedUp(entry("辛い", "つらい"), null, at(1, 10))
        assertEquals(listOf("つらい", "からい"), words.map { it.reading })
    }

    @Test
    fun `a word from an older version gains its reading and keeps its count`() {
        val old = WordMemory(expression = "猫", times = listOf(at(1, 9)), due = Long.MAX_VALUE)
        val word = listOf(old).lookedUp(entry("猫", "ねこ"), null, at(3, 9)).single()
        assertEquals("ねこ", word.reading)
        assertEquals(2, word.times.size)
        assertEquals(at(4, 9), word.due)
    }

    @Test
    fun `each recall waits longer, forgetting starts over, and the last gap makes a word learned`() {
        var word = emptyList<WordMemory>().lookedUp(entry("猫"), null, at(1, 9, month = 1)).single()
        val gaps = ArrayList<Long>()
        while (!word.isLearned) {
            val asked = word.due
            word = word.recalled(remembered = true, now = asked)
            gaps.add((word.due - asked) / 86_400_000)
        }
        assertEquals(listOf(3L, 7L, 16L, 35L), gaps.dropLast(1))
        assertEquals(5, gaps.size)

        val forgotten = word.recalled(remembered = false, now = at(1, 9))
        assertFalse(forgotten.isLearned)
        assertEquals(at(2, 9), forgotten.due)
    }

    @Test
    fun `looking a word up again after recalling it starts its recall over`() {
        val recalled = emptyList<WordMemory>().lookedUp(entry("猫"), null, at(1, 9)).single().recalled(true, at(2, 9))
        val again = listOf(recalled).lookedUp(entry("猫"), null, at(3, 9)).single()
        assertEquals(0, again.step)
        assertEquals(at(4, 9), again.due)
    }

    @Test
    fun `a word is asked for from the start of its day, the common ones first`() {
        val words = emptyList<WordMemory>()
            .lookedUp(entry("稀", frequency = 9000.0), null, at(1, 22))
            .lookedUp(entry("普通", frequency = 90.0), null, at(1, 23))
            .lookedUp(entry("無順"), null, at(1, 23))
        assertTrue(recallQueue(words, emptySet(), at(1, 23, 59), tokyo).isEmpty())
        // 00:05 in Tokyo on the 2nd is still the 1st in UTC.
        assertEquals(listOf("普通", "稀", "無順"), recallQueue(words, emptySet(), at(2, 0, 5), tokyo).map { it.expression })
    }

    @Test
    fun `known words, mined words, and lone kana are not asked for`() {
        val words = listOf("既知", "暗記", "の", "猫").fold(emptyList<WordMemory>()) { list, word -> list.lookedUp(entry(word), null, at(1, 9)) }
            .map { if (it.expression == "暗記") it.copy(mined = true) else it }
        assertEquals(listOf("猫"), recallQueue(words, setOf("既知"), at(3, 9), tokyo).map { it.expression })
    }

    @Test
    fun `answers given today count against the day's limit`() {
        val words = (1..15).fold(emptyList<WordMemory>()) { list, n -> list.lookedUp(entry("語$n"), null, at(1, 9)) }
        val today = at(3, 9)
        assertEquals(RECALLS_PER_DAY, recallQueue(words, emptySet(), today, tokyo).size)
        val answered = words.mapIndexed { index, word -> if (index < 7) word.recalled(true, today) else word }
        assertEquals(RECALLS_PER_DAY - 7, recallQueue(answered, emptySet(), today, tokyo).size)
        assertEquals(8, recallQueue(answered, emptySet(), at(4, 9), tokyo).size)
    }

    @Test
    fun `the week counts lookups by local day, today last`() {
        val words = emptyList<WordMemory>()
            .lookedUp(entry("前"), null, at(3, 23, 59))
            .lookedUp(entry("初"), null, at(4, 0, 1))
            .lookedUp(entry("猫"), null, at(9, 12))
            .lookedUp(entry("猫"), null, at(10, 0, 30))
            .lookedUp(entry("犬"), null, at(10, 8))
        assertEquals(listOf(1, 0, 0, 0, 0, 1, 2), lookupsPerDay(words, at(10, 9), tokyo))
    }

    @Test
    fun `the reminder shows another sentence than the one on screen, and none the first time`() {
        val here = WordContext("猫がいる。", 0, 1)
        val before = WordContext("黒い猫だ。", 2, 3)
        val first = emptyList<WordMemory>().lookedUp(entry("猫"), before, at(1, 9))
        assertNull(first.single().earlierMeeting(before.text, at(1, 9, 1)))
        val second = first.lookedUp(entry("猫"), here, at(2, 9)).single().earlierMeeting(here.text, at(2, 9))
        assertNotNull(second)
        assertEquals(before, second!!.context)
        assertEquals(2, second.lookups)
    }

    @Test
    fun `the lookup level needs enough ranked lookups`() {
        fun words(count: Int) = (1..count).map {
            WordMemory(expression = "語$it", frequency = it * 100.0, times = listOf(1), due = 0)
        }
        assertEquals(0.0, lookupLevel(words(7)), 0.0)
        assertEquals(300.0, lookupLevel(words(8)), 0.0)
    }

    @Test
    fun `a sentence stops at its own marks and keeps its closing quote`() {
        val text = "今日は寒い。「猫が好き？」と聞いた。"
        val at = text.indexOf("猫")
        val sentence = sentenceAround(text, at, at + 1)
        assertEquals("「猫が好き？」", sentence.text)
        assertEquals("猫", sentence.text.substring(sentence.start, sentence.end))
    }
}
