package com.elianiva.jisholens.dictionary

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** One term row with the glossary decoded from its compressed block. */
data class TermResult(
    val termId: Long,
    val dictionaryId: Long,
    val dictionaryTitle: String,
    val expression: String,
    val reading: String,
    val definitionTags: String,
    val termTags: String,
    val rules: String,
    val score: Double,
    val sequence: Long?,
    val glossary: JsonArray,
    /** How the query was deinflected to this entry, or null for an exact match. */
    val deinflection: Deinflection? = null,
) {
    val glossaryText: String get() = Glossary.text(glossary)

    /**
     * Every part-of-speech tag this entry carries.
     *
     * The `rules` and `definitionTags` columns hold them for JMdict, but
     * Jitendex keeps the tags in the glossary's structured content instead, so
     * a suru noun such as 開催 had no verb class and never matched 開催される.
     * Reading the codes from the glossary fixes imported Jitendex databases
     * without a re-import.
     */
    val partsOfSpeech: Set<String> by lazy(LazyThreadSafetyMode.NONE) {
        partsOfSpeech(rules, definitionTags) { Glossary.partOfSpeechTags(glossary.toString()) }
    }
}

/**
 * The part-of-speech tags of a term. A verb or i-adjective carries its class in the
 * `rules` or `definitionTags` column. Only a suru noun or a na-adjective, which Jitendex
 * tags in its structured content, needs [glossaryTags], the costly part on a real
 * Jitendex glossary.
 */
internal fun partsOfSpeech(rules: String, definitionTags: String, glossaryTags: () -> Collection<String>): Set<String> {
    val columns = buildSet {
        rules.split(' ').filterTo(this) { it.isNotEmpty() }
        definitionTags.split(' ').filterTo(this) { it.isNotEmpty() }
    }
    if (columns.any(DeinflectionTags::isPartOfSpeechTag)) return columns
    return columns + glossaryTags()
}

/**
 * The `glossaryPartsOfSpeech` column of a term: the glossary's codes, space separated,
 * or empty when the columns already name a class and lookups never read the glossary.
 */
internal fun glossaryPartsOfSpeech(rules: String, definitionTags: String, glossaryTags: () -> Set<String>): String {
    val named = rules.split(' ').any(DeinflectionTags::isPartOfSpeechTag) ||
        definitionTags.split(' ').any(DeinflectionTags::isPartOfSpeechTag)
    return if (named) "" else glossaryTags().joinToString(" ")
}

/** A word found by [DictionaryLookup.scan] or [DictionaryLookup.scanAt], with its range in the text. */
data class ScanMatch(
    val surface: String,
    val start: Int,
    val end: Int,
    val results: List<TermResult>,
    /** True when the surface itself is a headword, not a conjugated form. */
    val exact: Boolean = false,
    /**
     * Position in the tap candidate list, where 0 is the best answer. The app
     * resolves frequency metadata, and sorts by this first so a frequency rank
     * cannot push a fragment above the word that was tapped.
     */
    val priority: Int = 0,
)

/** One kanji row. */
data class KanjiResult(
    val kanjiId: Long,
    val dictionaryId: Long,
    val dictionaryTitle: String,
    val character: String,
    val onyomi: String,
    val kunyomi: String,
    val tags: String,
    val meanings: JsonArray,
    val stats: JsonObject,
) {
    val meaningsText: String get() = Glossary.text(meanings)
}
