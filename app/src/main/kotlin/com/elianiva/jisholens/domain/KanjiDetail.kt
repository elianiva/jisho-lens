package com.elianiva.jisholens.domain

import com.elianiva.jisholens.dictionary.KanjiResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** The five statistics the detail screen shows. Any of them may be absent. */
data class KanjiStats(
    val grade: Int? = null,
    val jlpt: Int? = null,
    val frequency: Int? = null,
    val strokes: Int? = null,
    val radical: String? = null,
) {
    val isEmpty: Boolean
        get() = this == KanjiStats()

    /** These statistics, with [other] filling the ones this dictionary leaves out. */
    fun orElse(other: KanjiStats) = KanjiStats(
        grade = grade ?: other.grade,
        jlpt = jlpt ?: other.jlpt,
        frequency = frequency ?: other.frequency,
        strokes = strokes ?: other.strokes,
        radical = radical ?: other.radical,
    )
}

/**
 * Reads the `stats` object of a Yomitan kanji bank row. KANJIDIC names its statistics in
 * English. Wiktionary has two in Japanese: 総画, such as `11画`, and 部首, such as `魚 + 8 画`,
 * the radical and the strokes beside it.
 */
fun parseKanjiStats(stats: JsonObject): KanjiStats {
    fun text(key: String): String? = (stats[key] as? JsonPrimitive)?.contentOrNull
    fun number(key: String): Int? = text(key)?.toIntOrNull()

    return KanjiStats(
        grade = number("grade"),
        jlpt = number("jlpt"),
        frequency = number("freq") ?: number("frequency"),
        strokes = number("strokes") ?: text("総画")?.removeSuffix("画")?.trim()?.toIntOrNull(),
        radical = (text("radical") ?: text("部首"))?.substringBefore('+')?.trim()?.takeIf { it.isNotEmpty() },
    )
}

/** A kanji row with the fields the detail screen reads, parsed once from the dictionary. */
data class KanjiDetail(
    val character: String,
    val onyomi: List<String>,
    val kunyomi: List<String>,
    val meanings: JsonArray,
    val tags: List<EntryTag>,
    val dictionaryTitle: String,
    val stats: KanjiStats,
)

fun KanjiResult.toDetail(tagNotes: (String) -> String?): KanjiDetail = KanjiDetail(
    character = character,
    onyomi = words(onyomi),
    kunyomi = words(kunyomi),
    meanings = meanings,
    tags = words(tags).map { name -> EntryTag(name = name, notes = tagNotes(name)) },
    dictionaryTitle = dictionaryTitle,
    stats = parseKanjiStats(stats),
)

/** Yomitan keeps readings and tags space-separated; some banks use commas. */
private fun words(value: String): List<String> =
    value.split(' ', ',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
