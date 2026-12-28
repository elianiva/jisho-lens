package com.elianiva.jisholens.data

import com.elianiva.jisholens.core.Dictionaries
import com.elianiva.jisholens.core.DictionaryRecord
import com.elianiva.jisholens.core.ImportSummary
import com.elianiva.jisholens.core.Match
import com.elianiva.jisholens.core.Term
import com.elianiva.jisholens.core.TermMeta as CoreTermMeta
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

    /** Tag notes by dictionary and name, read once; every entry list needs them. */
    private var tagNotes: Map<Pair<Long, String>, String>? = null

    /**
     * Entries by term id, without their glossary or the conjugation that reached them. A tap
     * on a word seen before builds its entries from here instead of reading its metadata again.
     */
    private val entriesById = object : LinkedHashMap<Long, Entry>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Entry>?) = size > ENTRY_CACHE
    }

    suspend fun dictionaries(): List<DictionaryRecord> = onReader { it.list() }

    suspend fun lookup(text: String): List<Entry> = onReader { entries(it.lookup(text)) }

    suspend fun search(text: String): List<Entry> = onReader { entries(it.search(text)) }

    /** The word a glossary link points at: its exact entries, or the best search hits. */
    suspend fun linked(text: String): List<Entry> = lookup(text).ifEmpty { search(text) }

    /** The first dictionary's row for [character]. The others fill the statistics it leaves out. */
    suspend fun kanji(character: String): KanjiDetail? = onReader { db ->
        db.kanji(character)
            .map { row -> row.toDetail { name -> tagNote(row.dictionaryId, name) } }
            .reduceOrNull { first, next -> first.copy(stats = first.stats.orElse(next.stats)) }
    }

    /** A short list of words whose expression contains [character], most common first. */
    suspend fun kanjiWords(character: String): List<Entry> = onReader { db ->
        entries(db.containing(character, limit = 40))
            .sortedWith(compareBy<Entry, Double?>(nullsLast()) { it.frequency }.thenBy { it.expression.length })
            .take(8)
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
            val page = onReader { it.mostCommon(COMMON_PAGE, offset, from) }
            if (page.isEmpty()) break
            offset += page.size
            for (word in page) {
                if (found.size >= limit) break
                if (word in skip || word in found || word.length == 1 && word[0] in '぀'..'ヿ') continue
                val entry = onReader { db ->
                    val term = db.lookup(word, limit = 4).firstOrNull { it.expression == word }
                    term?.takeUnless(::isGrammar)?.let { entries(listOf(it)).single() }
                }
                // Jitendex scores a rarely used spelling, such as 為る, below zero.
                if (entry != null && entry.score >= 0) found[word] = entry
            }
        }
        return found.values.toList()
    }

    /** Every word in [text]. Without [glossaries] it is about three times as fast, and the entries have none. */
    suspend fun scan(text: String, glossaries: Boolean = true): List<ScanWord> = onReader { db ->
        scanWords(db.scan(text, glossaries))
    }

    /**
     * The words that start at [offset] in [text], best first. A tap on a frozen screen
     * uses this instead of [scan] so the card can offer 日本 alongside the longer
     * 日本語 that [scan] would greedily keep.
     */
    suspend fun scanAt(text: String, offset: Int): List<ScanWord> = onReader { db ->
        scanWords(db.scanAt(text, offset))
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        onWriter { it.setEnabled(id, enabled) }
        onReader { changed() }
    }

    suspend fun move(id: Long, delta: Int): Boolean =
        onWriter { it.move(id, delta) }.also { onReader { changed() } }

    suspend fun delete(id: Long) {
        onWriter { it.delete(id) }
        onReader { changed() }
        // Lookups read through the reader connection meanwhile, so the rewrite does not block them.
        onWriter {
            it.compact()
            it.checkpoint()
        }
    }

    suspend fun import(
        archiveFile: File,
        onProgress: (String) -> Unit = {},
        shouldContinue: () -> Boolean = { true },
    ): ImportSummary = onWriter { db ->
        db.import(archiveFile, onProgress, shouldContinue).also { db.checkpoint() }
    }.also { onReader { changed() } }

    suspend fun media(dictionaryId: Long, path: String): ByteArray? = onReader {
        it.media(dictionaryId, path)
    }

    /** Lookups, listings, and every cache. */
    private suspend fun <T> onReader(block: (Dictionaries) -> T): T = withContext(readDispatcher) { block(database.reader) }

    private suspend fun <T> onWriter(block: (Dictionaries) -> T): T = withContext(writeDispatcher) { block(database.writer) }

    /** The dictionaries changed, so cached rows, lines, entries, and tags are stale. Reader thread only. */
    private fun changed() {
        database.reader.invalidate()
        tagNotes = null
        entriesById.clear()
    }

    /** What [dictionaryId] says its tag [name] means. Two dictionaries can give one name two meanings. */
    private fun tagNote(dictionaryId: Long, name: String): String? {
        val notes = tagNotes ?: database.reader.tags().associate { (it.dictionaryId to it.name) to it.notes }.also { tagNotes = it }
        return notes[dictionaryId to name]?.takeIf { it.isNotBlank() }
    }

    private fun entries(terms: List<Term>): List<Entry> {
        if (terms.isEmpty()) return emptyList()
        // Collected here first: a scan of a long text can hold more entries than the cache.
        val found = HashMap<Long, Entry>(terms.size * 2)
        val missing = ArrayList<Term>()
        for (term in terms) {
            if (term.id in found) continue
            val cached = entriesById[term.id]
            if (cached != null) found[term.id] = cached else missing.add(term)
        }
        if (missing.isNotEmpty()) {
            val meta = termMeta(missing)
            for (term in missing) {
                if (term.id in found) continue
                val entry = Entry(
                    termId = term.id,
                    dictionaryId = term.dictionaryId,
                    dictionaryTitle = term.dictionary,
                    expression = term.expression,
                    reading = term.reading,
                    ruby = term.ruby,
                    tags = term.tags.map { name -> EntryTag(name = name, notes = tagNote(term.dictionaryId, name)) },
                    glossary = JsonArray(emptyList()),
                    frequency = meta.frequency(term.expression, term.reading),
                    score = term.score,
                    deinflection = null,
                    pitch = meta.pitches[term.expression].orEmpty(),
                )
                found[term.id] = entry
                entriesById[term.id] = entry
            }
        }
        return terms.map { term ->
            found.getValue(term.id).copy(
                glossary = term.glossary,
                senses = term.senses,
                partsOfSpeech = term.partsOfSpeech,
                surfaceRuby = term.surfaceRuby,
                deinflection = term.deinflection,
                deinflectionReasons = term.reasons,
                deinflectionForms = term.forms,
            )
        }
    }

    private class TermMeta(
        /** Each expression's ranks in dictionary priority order. */
        val frequencies: Map<String, List<CoreTermMeta>>,
        val pitches: Map<String, List<PitchAccent>>,
    ) {
        /** The first rank that counts for [reading]: one for any reading, or one for this reading. */
        fun frequency(expression: String, reading: String): Double? =
            frequencies[expression]?.firstOrNull { it.reading == null || it.reading == reading }?.frequency
    }

    /** The metadata of every expression in [terms], in one call. */
    private fun termMeta(terms: List<Term>): TermMeta {
        val expressions = terms.mapTo(HashSet()) { it.expression }
        val frequencies = HashMap<String, MutableList<CoreTermMeta>>()
        val pitches = HashMap<String, MutableList<PitchAccent>>()
        for (record in database.reader.termMeta(expressions)) {
            when (record.mode) {
                "freq" -> if (record.frequency != null) {
                    frequencies.getOrPut(record.expression) { ArrayList(2) }.add(record)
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

    /**
     * The segmenter decides the words and their order. The entries of each word are ranked by
     * frequency, so the chip and its card lead with the common word.
     */
    private fun scanWords(matches: List<Match>): List<ScanWord> {
        val entries = entries(matches.flatMap { it.terms }).iterator()
        return matches.map { match ->
            ScanWord(match.surface, match.start, match.end, rankEntries(match.terms.map { entries.next() }))
        }
    }
}

/** True for a particle or set phrase in kana, such as にも, which a reader learns as grammar. */
private fun isGrammar(term: Term): Boolean =
    term.expression.all { it in 'ぁ'..'ゖ' } && term.partsOfSpeech.any { it in GRAMMAR }

private val GRAMMAR = setOf("prt", "conj", "exp", "pn", "adj-pn", "cop", "aux", "aux-v", "aux-adj")

private const val COMMON_PAGE = 200

/** Far enough for any learner's known words, and a stop for a dictionary that matches no term. */
private const val COMMON_DEPTH = 20_000

/** About a dozen taps of entries. */
private const val ENTRY_CACHE = 1024
