package com.elianiva.jisholens.domain

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId

/** The text a word was met in, and where the word sits in it. */
@Serializable
data class WordContext(val text: String, val start: Int, val end: Int)

/**
 * What the app remembers about one word the reader looked up: where it was met, how often, and
 * when to ask for it again. [reading] and [gloss] are blank for words saved by older versions.
 */
@Serializable
data class WordMemory(
    val expression: String,
    val reading: String = "",
    val gloss: String = "",
    val frequency: Double? = null,
    /** The last few places the word was met, newest first. */
    val contexts: List<WordContext> = emptyList(),
    /** When it was looked up, newest first. */
    val times: List<Long>,
    /** How many times in a row the reader recalled it. */
    val step: Int = 0,
    /** When to ask for it next. */
    val due: Long,
    /** When it was last asked, or 0. */
    val recalledAt: Long = 0,
    /** In Anki, which schedules it from here on. */
    val mined: Boolean = false,
) {
    val key: String get() = wordKey(expression, reading)
}

/** Tells 辛い read からい from 辛い read つらい. */
fun wordKey(expression: String, reading: String): String = "$expression\t$reading"

/** Where a word was met before the sentence on screen, and how many times it was looked up in all. */
data class EarlierMeeting(val lookups: Int, val context: WordContext?)

const val MAX_WORDS = 1_000
const val RECALLS_PER_DAY = 10

private const val MINUTE = 60_000L
private const val DAY = 24 * 60 * MINUTE

/** Looking at a word again within this time is one lookup: a second tap, or a rescan. */
private const val SAME_LOOKUP = 10 * MINUTE
private const val MAX_CONTEXTS = 4
private const val MAX_TIMES = 30

/**
 * The days until a word is asked again, by how many times in a row it was recalled. Spacing is
 * what keeps a word, and longer gaps keep it longer (Kim and Webb, 2022). A word that passes
 * the last gap counts as known.
 */
private val GAPS = listOf(1L, 3L, 7L, 16L, 35L)

/**
 * Notes that [entry] was looked up at [now]. The word moves to the front, and since the reader
 * had to look it up again, its recall starts over.
 */
fun List<WordMemory>.lookedUp(entry: Entry, context: WordContext?, now: Long): List<WordMemory> {
    val expression = entry.expression.trim()
    if (expression.isEmpty()) return this
    val key = wordKey(expression, entry.reading)
    val old = firstOrNull { it.key == key } ?: firstOrNull { it.key == wordKey(expression, "") }
    val repeat = old != null && now - old.times.first() < SAME_LOOKUP
    val place = context?.takeIf { it.text.isNotBlank() }
    val memory = WordMemory(
        expression = expression,
        reading = entry.reading,
        gloss = glossLines(entry.glossary).firstOrNull().orEmpty().take(MAX_GLOSS),
        frequency = entry.frequency,
        contexts = (listOfNotNull(place) + old?.contexts.orEmpty()).distinctBy { it.text }.take(MAX_CONTEXTS),
        times = (listOf(now) + old?.times.orEmpty().drop(if (repeat) 1 else 0)).take(MAX_TIMES),
        step = if (repeat) old.step else 0,
        due = if (repeat) old.due else now + GAPS.first() * DAY,
        recalledAt = old?.recalledAt ?: 0,
        mined = old?.mined ?: false,
    )
    return (listOf(memory) + filter { it !== old }).take(MAX_WORDS)
}

private const val MAX_GLOSS = 120

/** The word after the reader tried to recall it. */
fun WordMemory.recalled(remembered: Boolean, now: Long): WordMemory {
    val next = if (remembered) step + 1 else 0
    return copy(step = next, due = now + GAPS[next.coerceAtMost(GAPS.lastIndex)] * DAY, recalledAt = now)
}

/** True once the word was recalled across every gap. */
val WordMemory.isLearned: Boolean get() = step >= GAPS.size

/**
 * The words to ask for now, the most common first, since they pay back soonest. Words in Anki
 * are left to Anki. A day holds at most [RECALLS_PER_DAY], so a long reading session does not
 * turn into a pile of reviews.
 */
fun recallQueue(memories: List<WordMemory>, known: Set<String>, now: Long, zone: ZoneId): List<WordMemory> {
    val today = day(now, zone)
    val left = RECALLS_PER_DAY - memories.count { it.recalledAt > 0 && day(it.recalledAt, zone) == today }
    if (left <= 0) return emptyList()
    return memories
        .filter { day(it.due, zone) <= today && it.worthLearning(known) && it.gloss.isNotEmpty() }
        .sortedWith(compareBy(nullsLast()) { it.frequency })
        .take(left)
}

/** Words looked up more than once that are neither known nor in Anki, the most looked up first. */
fun recurringWords(memories: List<WordMemory>, known: Set<String>): List<WordMemory> =
    memories
        .filter { it.times.size > 1 && it.worthLearning(known) && it.gloss.isNotEmpty() }
        .sortedWith(compareByDescending<WordMemory> { it.times.size }.thenBy(nullsLast()) { it.frequency })
        .take(MAX_RECURRING)

private const val MAX_RECURRING = 4

/** Not known, not in Anki, and not a lone kana, which is nearly always a particle. */
private fun WordMemory.worthLearning(known: Set<String>): Boolean =
    !mined && expression !in known && !(expression.length == 1 && expression[0] in '぀'..'ヿ')

/**
 * The frequency rank where the reader's own lookups begin: a quarter of them are more common.
 * Words below it are mostly known already. 0 until there are enough lookups to tell.
 */
fun lookupLevel(memories: List<WordMemory>): Double {
    val ranks = memories.mapNotNull { it.frequency }.sorted()
    return if (ranks.size < 8) 0.0 else ranks[ranks.size / 4]
}

private const val DAYS_COUNTED = 7

/** How many words were looked up on each of the last [DAYS_COUNTED] days, today last. */
fun lookupsPerDay(memories: List<WordMemory>, now: Long, zone: ZoneId): List<Int> {
    val today = day(now, zone)
    val counts = IntArray(DAYS_COUNTED)
    for (memory in memories) {
        for (time in memory.times) {
            val back = today - day(time, zone)
            if (back in 0 until DAYS_COUNTED) counts[DAYS_COUNTED - 1 - back.toInt()]++
        }
    }
    return counts.asList()
}

private fun day(at: Long, zone: ZoneId): Long = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toEpochDay()

/** What to remind the reader of when they look a word up again, or null the first time. */
fun WordMemory.earlierMeeting(current: String?, now: Long): EarlierMeeting? {
    // The lookup on screen may be saved already, so it is not an earlier one.
    val earlier = times.filter { now - it >= SAME_LOOKUP }
    if (earlier.isEmpty()) return null
    return EarlierMeeting(
        lookups = earlier.size + 1,
        context = contexts.firstOrNull { it.text != current },
    )
}
