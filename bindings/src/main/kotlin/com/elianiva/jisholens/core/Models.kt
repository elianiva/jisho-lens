package com.elianiva.jisholens.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** An imported dictionary. [counts] has a key per kind of row, such as `terms` or `termMeta`. */
@Serializable
data class DictionaryRecord(
    val id: Long,
    val title: String,
    val revision: String = "",
    val enabled: Boolean = true,
    val alias: String? = null,
    val counts: Map<String, Int> = emptyMap(),
    /** The kinds of term metadata it holds, among `freq`, `pitch`, and `ipa`. */
    val modes: Set<String> = emptySet(),
)

@Serializable
data class ImportSummary(val title: String, val counts: Map<String, Int> = emptyMap(), val durationMillis: Long = 0)

/** A run of a headword, with the reading above it when it has one. */
@Serializable
data class RubySegment(val text: String, val reading: String? = null)

@Serializable
data class Term(
    val id: Long,
    val dictionaryId: Long,
    val dictionary: String,
    val expression: String,
    val reading: String,
    val ruby: List<RubySegment>,
    /** The ruby of the text that a scan matched, which can hold a conjugated form. */
    val surfaceRuby: List<RubySegment> = emptyList(),
    val tags: List<String>,
    val score: Double,
    /** The codes of its word classes, such as `v1` or `adj-na`. */
    val partsOfSpeech: List<String>,
    /** One line of plain text per sense. Empty with [glossary]. */
    val senses: List<String>,
    /** Yomitan's structured content, or empty when the scan asked for none. */
    val glossary: JsonArray,
    /** The conjugated text that led here, or null for an exact match. */
    val deinflection: String? = null,
    /** The rules that lead from [deinflection] to the expression. */
    val reasons: List<String> = emptyList(),
    /** Every form on that way, from the conjugated text to the dictionary form. */
    val forms: List<String> = emptyList(),
)

/** A word in a text, with its range in UTF-16 units. */
@Serializable
data class Match(val surface: String, val start: Int, val end: Int, val terms: List<Term>)

@Serializable
data class Kanji(
    val dictionaryId: Long,
    val dictionary: String,
    val character: String,
    val onyomi: String,
    val kunyomi: String,
    val tags: String,
    val meanings: String,
    val stats: JsonObject,
)

@Serializable
data class Tag(val dictionaryId: Long, val name: String, val notes: String)

/** A row of term metadata. A `freq` row has a rank and, at times, the one reading it counts for. */
@Serializable
data class TermMeta(
    val expression: String,
    val mode: String,
    /** The JSON of a `pitch` row. */
    val data: String = "",
    val frequency: Double? = null,
    val reading: String? = null,
)

@Serializable
internal data class Request(
    val op: String,
    val id: Long = 0,
    val delta: Int = 0,
    val enabled: Boolean = false,
    val text: String = "",
    val texts: List<String> = emptyList(),
    val path: String = "",
    val limit: Int = 0,
    val offset: Int = 0,
    val chars: Int = 0,
    val from: Double = 0.0,
    val glossary: Boolean = true,
)

@Serializable
internal data class LineAnswer(val text: String, val vertical: Boolean, val characters: List<List<Int>>)

@Serializable
internal data class PageAnswer(val tilt: Float, val boxes: List<List<Int>>)
