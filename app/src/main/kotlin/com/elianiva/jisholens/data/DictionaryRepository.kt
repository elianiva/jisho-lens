package com.elianiva.jisholens.data

import com.elianiva.jisholens.dictionary.DictionaryLookup
import com.elianiva.jisholens.dictionary.DictionaryRecord
import com.elianiva.jisholens.dictionary.DictionaryStore
import com.elianiva.jisholens.dictionary.Furigana
import com.elianiva.jisholens.dictionary.FtsReindexer
import com.elianiva.jisholens.dictionary.GlossaryCompactor
import com.elianiva.jisholens.dictionary.ImportSummary
import com.elianiva.jisholens.dictionary.MetadataBackfill
import com.elianiva.jisholens.dictionary.ScanMatch
import com.elianiva.jisholens.dictionary.TermFrequency
import com.elianiva.jisholens.dictionary.TermResult
import com.elianiva.jisholens.dictionary.YomitanArchive
import com.elianiva.jisholens.dictionary.YomitanImporter
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.EntryTag
import com.elianiva.jisholens.domain.KanjiDetail
import com.elianiva.jisholens.domain.PitchAccent
import com.elianiva.jisholens.domain.ScanWord
import com.elianiva.jisholens.domain.toDetail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import java.io.File
import kotlin.coroutines.CoroutineContext

/**
 * Lookups and listings run on one reader thread over the reader connection, and imports
 * and settings changes on one writer thread over the writer connection, so a long import
 * never makes a tap wait. Every cache lives on the reader thread: a write clears them
 * there once it has committed.
 */
class DictionaryRepository(private val database: DictionaryDatabase) {
    private val readDispatcher: CoroutineContext = Dispatchers.IO.limitedParallelism(1)
    private val writeDispatcher: CoroutineContext = Dispatchers.IO.limitedParallelism(1)

    private val store: DictionaryStore by lazy { DictionaryStore(database.reader) }
    private val writeStore: DictionaryStore by lazy { DictionaryStore(database.sqlite) }
    private val lookup: DictionaryLookup by lazy { DictionaryLookup(database.reader) }

    /** Tag notes by dictionary and name, read once; every entry list needs them. */
    private var tagNotes: Map<Pair<Long, String>, String>? = null

    /**
     * Entries by term id, without their glossary or the conjugation that reached them. A tap
     * on a word seen before builds its entries from here instead of reading `term_meta` and
     * aligning furigana again.
     */
    private val entriesById = object : LinkedHashMap<Long, Entry>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Entry>?) = size > ENTRY_CACHE
    }

    /**
     * Brings a database imported by an older version up to date, one step per writer turn,
     * and lookups go on while it runs. Version 2 rewrote the glossary blocks; version 3
     * fills the part-of-speech and frequency columns.
     */
    suspend fun upgradeDatabase() {
        val compactor = onWriter { GlossaryCompactor(database.sqlite).takeIf { it.needed() } }
        if (compactor != null) {
            while (onWriter { compactor.step() }) onReader { changed() }
        }
        // A row the backfill has not reached is read the old way, so cached rows stay valid.
        val backfill = onWriter { MetadataBackfill(database.sqlite).takeIf { it.needed() } } ?: return
        while (onWriter { backfill.step() }) Unit
        onWriter { database.checkpoint() }
        onReader { changed() }
    }

    suspend fun dictionaries(): List<DictionaryRecord> = onDb { store.list() }

    suspend fun lookup(text: String): List<Entry> = onDb { entries(lookup.lookup(text.trim())) }

    suspend fun search(text: String): List<Entry> = onDb { entries(lookup.search(text.trim())) }

    /** The word a glossary link points at: its exact entries, or the best search hits. */
    suspend fun linked(text: String): List<Entry> = lookup(text).ifEmpty { search(text) }

    /** The first dictionary's row for [character]. The others fill the statistics it leaves out. */
    suspend fun kanji(character: String): KanjiDetail? = onDb {
        lookup.kanji(character.trim())
            .map { row -> row.toDetail { name -> tagNote(row.dictionaryId, name) } }
            .reduceOrNull { first, next -> first.copy(stats = first.stats.orElse(next.stats)) }
    }

    /** A short list of words whose expression contains [character], most common first. */
    suspend fun kanjiWords(character: String, limit: Int = 8): List<Entry> = onDb {
        if (limit <= 0) return@onDb emptyList()
        entries(lookup.termsContaining(character.trim(), limit = 40))
            .sortedWith(
                compareBy<Entry> { it.frequency == null }
                    .thenBy { it.frequency ?: Double.MAX_VALUE }
                    .thenBy { it.expression.length },
            )
            .take(limit)
    }

    /**
     * The [limit] most common words of rank [from] and up that are not in [skip], for a reader
     * to learn or to tick off. Empty without a frequency dictionary.
     */
    suspend fun commonWords(skip: Set<String>, from: Double, limit: Int): List<Entry> {
        val found = LinkedHashMap<String, Entry>()
        var offset = 0
        while (found.size < limit && offset < COMMON_DEPTH) {
            // One page per turn, so a tap elsewhere never waits behind the whole walk.
            val page = onDb { store.mostCommon(COMMON_PAGE, offset, from) }
            if (page.isEmpty()) break
            offset += page.size
            for (word in page) {
                if (found.size >= limit) break
                if (word in skip || word in found || word.length == 1 && word[0] in '぀'..'ヿ') continue
                val entry = onDb {
                    val term = lookup.lookup(word, limit = 4).firstOrNull { it.expression == word }
                    term?.takeUnless(::isGrammar)?.let { entries(listOf(it)).single() }
                }
                // Jitendex scores a rarely used spelling, such as 為る, below zero.
                if (entry != null && entry.score >= 0) found[word] = entry
            }
        }
        return found.values.toList()
    }

    /** Every word in [text]. Without [glossaries] it is about three times as fast, and the entries have none. */
    suspend fun scan(text: String, glossaries: Boolean = true): List<ScanWord> = onDb {
        val matches = lookup.scan(text, glossaries = glossaries)
        val entriesById = entries(matches.flatMap { it.results })
            .associateBy { it.termId }
        // The segmenter decides the words; the entries of each word are ranked
        // by frequency so the chip and its card lead with the common word.
        matches.map { match -> match.toScanWord(entriesById) }
            .map { word -> word.copy(entries = rankEntries(word.entries)) }
    }

    /**
     * The words that start at [offset] in [text], best first. A tap on a frozen screen
     * uses this instead of [scan] so the card can offer 日本 alongside the longer
     * 日本語 that [scan] would greedily keep.
     */
    suspend fun scanAt(text: String, offset: Int, limit: Int = 8): List<ScanWord> = onDb {
        val matches = lookup.scanAt(text, offset, limit = limit)
        val entriesById = entries(matches.flatMap { it.results })
            .associateBy { it.termId }
        matches.map { match -> match.toScanWord(entriesById) }.map { it.copy(entries = rankEntries(it.entries)) }
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        onWriter { writeStore.setEnabled(id, enabled) }
        onReader { changed() }
    }

    suspend fun move(id: Long, delta: Int): Boolean =
        onWriter { writeStore.move(id, delta) }.also { onReader { changed() } }

    suspend fun delete(id: Long) {
        onWriter { writeStore.delete(id) }
        onReader { changed() }
        // Lookups read through the reader connection meanwhile, so the rewrite does not block them.
        onWriter {
            database.sqlite.execute("VACUUM")
            database.checkpoint()
        }
    }

    suspend fun import(
        archiveFile: File,
        alias: String? = null,
        onProgress: (String) -> Unit = {},
        shouldContinue: () -> Boolean = { true },
    ): ImportSummary = onWriter {
        YomitanArchive.open(archiveFile).use { archive ->
            YomitanImporter(
                database = database.sqlite,
                onProgress = onProgress,
                shouldContinue = shouldContinue,
            ).import(archive, alias)
        }.also { database.checkpoint() }
    }.also { onReader { changed() } }

    /** Rebuilds the search index from the stored glossaries; nothing is downloaded. Returns the terms indexed. */
    suspend fun reindex(id: Long): Int = onWriter { FtsReindexer(database.sqlite).reindex(id) }

    suspend fun media(dictionaryId: Long, path: String): ByteArray? = onDb {
        store.media(dictionaryId, path)?.data
    }

    /** A read: lookups, listings, and every cache. */
    private suspend fun <T> onDb(block: () -> T): T = withContext(readDispatcher) { block() }

    private suspend fun <T> onReader(block: () -> T): T = onDb(block)

    private suspend fun <T> onWriter(block: () -> T): T = withContext(writeDispatcher) { block() }

    /** The dictionaries changed, so cached rows, lines, entries, and tags are stale. Reader thread only. */
    private fun changed() {
        lookup.invalidate()
        tagNotes = null
        entriesById.clear()
    }

    /** What [dictionaryId] says its tag [name] means. Two dictionaries can give one name two meanings. */
    private fun tagNote(dictionaryId: Long, name: String): String? {
        val notes = tagNotes ?: store.tags().associate { (it.dictionaryId to it.name) to it.notes }.also { tagNotes = it }
        return notes[dictionaryId to name]?.takeIf { it.isNotBlank() }
    }

    private fun entries(terms: List<TermResult>): List<Entry> {
        if (terms.isEmpty()) return emptyList()
        // Collected here first: a scan of a long text can hold more entries than the cache.
        val found = HashMap<Long, Entry>(terms.size * 2)
        val missing = ArrayList<TermResult>()
        for (term in terms) {
            if (term.termId in found) continue
            val cached = entriesById[term.termId]
            if (cached != null) found[term.termId] = cached else missing.add(term)
        }
        if (missing.isNotEmpty()) {
            val meta = termMeta(missing)
            for (term in missing) {
                if (term.termId in found) continue
                val entry = Entry(
                    termId = term.termId,
                    dictionaryId = term.dictionaryId,
                    dictionaryTitle = term.dictionaryTitle,
                    expression = term.expression,
                    reading = term.reading,
                    ruby = Furigana.align(term.expression, term.reading),
                    tags = splitTags(term).map { name ->
                        EntryTag(name = name, notes = tagNote(term.dictionaryId, name))
                    },
                    glossary = JsonArray(emptyList()),
                    frequency = meta.frequency(term.expression, term.reading),
                    score = term.score,
                    deinflection = null,
                    pitch = meta.pitches[term.expression].orEmpty(),
                )
                found[term.termId] = entry
                entriesById[term.termId] = entry
            }
        }
        return terms.map { term ->
            val entry = found.getValue(term.termId)
            val deinflection = term.deinflection ?: return@map entry.copy(glossary = term.glossary)
            entry.copy(
                glossary = term.glossary,
                deinflection = deinflection.originalText,
                deinflectionReasons = deinflection.reasons,
                deinflectionForms = deinflection.forms + deinflection.text,
            )
        }
    }

    private fun splitTags(term: TermResult): List<String> =
        (term.definitionTags.split(' ') + term.termTags.split(' '))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    private class TermMeta(
        /** Each expression's ranks in dictionary priority order. */
        val frequencies: Map<String, List<TermFrequency>>,
        val pitches: Map<String, List<PitchAccent>>,
    ) {
        /** The first rank that counts for [reading]: one for any reading, or one for this reading. */
        fun frequency(expression: String, reading: String): Double? =
            frequencies[expression]?.firstOrNull { it.reading == null || it.reading == reading }?.value
    }

    /** One pass over `term_meta` for every expression in [terms]. */
    private fun termMeta(terms: List<TermResult>): TermMeta {
        val expressions = terms.flatMap { listOf(it.expression, it.reading) }.toSet()
        val frequencies = HashMap<String, MutableList<TermFrequency>>()
        val pitches = HashMap<String, MutableList<PitchAccent>>()
        for (record in store.termMeta(expressions)) {
            when (record.mode) {
                "freq" -> record.frequency?.let {
                    frequencies.getOrPut(record.expression) { ArrayList(2) }.add(it)
                }
                "pitch" -> {
                    val accents = pitches.getOrPut(record.expression) { ArrayList(1) }
                    TermMetaParser.pitch(record.data).forEach { accent ->
                        if (accents.none { it.position == accent.position && it.reading == accent.reading }) {
                            accents.add(accent)
                        }
                    }
                }
            }
        }
        return TermMeta(frequencies, pitches)
    }

    private fun ScanMatch.toScanWord(entriesById: Map<Long, Entry>): ScanWord = ScanWord(
        surface = surface,
        start = start,
        end = end,
        entries = results.mapNotNull { entriesById[it.termId] },
        exact = exact,
        priority = priority,
    )
}

/** True for a particle or set phrase in kana, such as にも, which a reader learns as grammar. */
private fun isGrammar(term: TermResult): Boolean =
    term.expression.all { it in 'ぁ'..'ゖ' } && term.partsOfSpeech.any { it in GRAMMAR }

private val GRAMMAR = setOf("prt", "conj", "exp", "pn", "adj-pn", "cop", "aux", "aux-v", "aux-adj")

private const val COMMON_PAGE = 200

/** Far enough for any learner's known words, and a stop for a dictionary that matches no term. */
private const val COMMON_DEPTH = 20_000

/** About a dozen taps of entries. */
private const val ENTRY_CACHE = 1024
