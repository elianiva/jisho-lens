package com.elianiva.jisholens.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One word the reader looked up, and when. */
data class Lookup(val expression: String, val at: Long)

const val MAX_LOOKUPS = 500

/**
 * Adds [expression] to the front of [history], newest first, and keeps the last [MAX_LOOKUPS].
 * Looking at the same word again right away only moves its time, so a rescan or a second
 * tap on one word counts once.
 */
fun List<Lookup>.adding(expression: String, now: Long): List<Lookup> {
    val word = expression.trim().replace('\n', ' ').replace('\t', ' ')
    if (word.isEmpty()) return this
    val rest = if (firstOrNull()?.expression == word) drop(1) else this
    return (listOf(Lookup(word, now)) + rest).take(MAX_LOOKUPS)
}

/** One `millis<TAB>word` per line, newest first. Malformed lines are skipped. */
fun encodeLookups(history: List<Lookup>): String =
    history.joinToString("\n") { "${it.at}\t${it.expression}" }

fun decodeLookups(text: String): List<Lookup> =
    text.lineSequence().mapNotNull { line ->
        val tab = line.indexOf('\t')
        if (tab <= 0) return@mapNotNull null
        val at = line.substring(0, tab).toLongOrNull() ?: return@mapNotNull null
        Lookup(line.substring(tab + 1), at).takeIf { it.expression.isNotBlank() }
    }.toList()

/** Lookups made today, and whether each of the last [days] days, oldest first, had any. */
data class LookupStats(val today: Int, val activeDays: List<Boolean>)

fun lookupStats(history: List<Lookup>, now: Long, zone: ZoneId, days: Int = 5): LookupStats {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val dates = history.map { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }
    val active = dates.toSet()
    return LookupStats(
        today = dates.count { it == today },
        activeDays = (days - 1 downTo 0).map { back -> today.minusDays(back.toLong()) in active },
    )
}

/** Today's date as the home screen's calendar shows it, such as `DEC` and `10`. */
fun calendarLabel(date: LocalDate): Pair<String, String> =
    date.month.name.take(3) to date.dayOfMonth.toString()
