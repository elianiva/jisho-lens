package com.elianiva.jisholens.dictionary

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Keeps both IN lists of a chunk below SQLite's bound-variable limit. */
private const val QUERY_CHUNK = 400

/** Subsidiary verbs that carry their own meaning, so a tap on one looks it up instead of the verb before it. */
private val STANDALONE_HELPERS = setOf("くださる", "下さる", "しまう", "あげる", "くれる", "もらう", "いただく", "やる", "さしあげる")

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
        val columns = buildSet {
            rules.split(' ').filterTo(this) { it.isNotEmpty() }
            definitionTags.split(' ').filterTo(this) { it.isNotEmpty() }
        }
        // A verb or i-adjective carries its class in the columns. Only a suru
        // noun or a na-adjective needs the glossary walk, which is the costly
        // part on a real Jitendex glossary.
        if (columns.any(DeinflectionTags::isPartOfSpeechTag)) {
            columns
        } else {
            columns + Glossary.partOfSpeechTags(glossary)
        }
    }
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

/**
 * A term row without its glossary. Resolving a line reads hundreds of these, and
 * only the entries a caller gets back are worth inflating and parsing.
 */
private class TermRow(
    val id: Long,
    val dictionaryId: Long,
    val dictionaryTitle: String,
    val priority: Long,
    val expression: String,
    val reading: String,
    val definitionTags: String,
    val termTags: String,
    val rules: String,
    val score: Double,
    val sequence: Long?,
    val glossary: GlossaryLocation,
) {
    /** Filled on first use by [DictionaryLookup.partsOfSpeech]; rows live in a cache, so once per row. */
    var partsOfSpeech: Set<String>? = null
}

/** A row that answers a span, and the conjugation that reached it, if any. */
private class Hit(val row: TermRow, val deinflection: Deinflection? = null)

/** A word of a segmented line, before its glossaries are read. */
private class PlannedMatch(
    val span: ScanSpan,
    val hits: List<Hit>,
    val exact: Boolean,
    val priority: Int = 0,
)

/** A tap candidate, with the tokenizer evidence that decides where it ranks. */
private class TapCandidate(
    val span: ScanSpan,
    val hits: List<Hit>,
    val exact: Boolean,
    val aligned: Boolean,
    val readingMatch: Boolean,
) {
    val length: Int get() = span.end - span.start
}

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

/**
 * Reads the dictionary. [lookup] answers "what is this word", and [search]
 * answers "which entries contain this text", using the FTS4 tables.
 *
 * Both accept conjugated input. An exact match comes first; when the input is
 * not a dictionary entry, [Deinflector] finds the dictionary forms that the
 * conjugation rules can reach.
 *
 * Lookups work on glossary-free term rows and read glossaries only for the entries
 * they return. Rows are cached by the expression or reading that found them, and
 * segmented lines and taps are cached by their text, so sliding a finger along a line
 * or reading the next line of a page mostly answers from memory. Call [invalidate]
 * after anything changes which entries a query returns, such as an import, a
 * removal, or a change to a dictionary's order or enabled state.
 *
 * Not thread-safe: callers serialize access, as the app's single database thread does.
 */
class DictionaryLookup(private val database: SqliteDatabase) {
    private val deinflector = Deinflector.default
    private val tokenizer = JapaneseTokenizer.shared
    private val segmenter = ScanSegmenter()
    private val glossaries = GlossaryReader(database)

    private val rowsByValue = lruMap<String, List<TermRow>>(ROW_CACHE_VALUES)
    private val formsBySurface = lruMap<String, List<Deinflection>>(FORM_CACHE_SURFACES)
    private val tokensByText = lruMap<String, List<JapaneseToken>>(LINE_CACHE)
    private val plansByLine = lruMap<String, List<PlannedMatch>>(LINE_CACHE)
    private val tapsByLine = lruMap<String, List<PlannedMatch>>(TAP_CACHE)

    /** Drops every cached row, line, and block, so the next query reads the database again. */
    fun invalidate() {
        rowsByValue.clear()
        plansByLine.clear()
        tapsByLine.clear()
        glossaries.clear()
    }

    fun lookup(text: String, limit: Int = 32): List<TermResult> {
        val value = text.trim()
        if (value.isEmpty() || limit <= 0) return emptyList()
        val exact = exactRows(value).take(limit).map(::Hit)
        if (exact.size >= limit) return results(exact)
        val forms = forms(value)
        if (forms.isEmpty()) return exact.takeIf { it.isNotEmpty() }?.let(::results) ?: lookupParts(value, limit)
        val candidates = lookupDeinflected(forms, limit)
        if (exact.isEmpty()) return candidates.takeIf { it.isNotEmpty() }?.let(::results) ?: lookupParts(value, limit)
        val seen = exact.mapTo(HashSet(exact.size)) { it.row.id }
        return results((exact + candidates.filter { seen.add(it.row.id) }).take(limit))
    }

    /**
     * Answers a text that is longer than any headword, such as a selected
     * 渋谷区 or a copied phrase, with the entries of the words inside it. The
     * scan already segments the text, so a reader can at least reach 渋谷.
     */
    private fun lookupParts(value: String, limit: Int): List<TermResult> {
        val seen = HashSet<Long>()
        val hits = ArrayList<Hit>()
        for (match in plan(value, maxLength = 12, limitPerWord = limit)) {
            for (hit in match.hits) {
                if (hits.size >= limit) return results(hits)
                if (seen.add(hit.row.id)) hits.add(hit)
            }
        }
        return results(hits)
    }

    /**
     * Finds the words in [text] that a reader would tap.
     *
     * The line is tokenized with Kuromoji, and the tokens are joined back into
     * dictionary words: a conjugation chain such as 食べ + させ + られ + た
     * becomes one word, and adjacent nouns become a compound such as 東京都 or
     * 予算案 only when the dictionary has that compound with the same reading.
     * Every word is then looked up exactly and through the deinflector in one
     * batch, and a word that the dictionary cannot resolve is left out so it
     * cannot hide its neighbours.
     *
     * [maxLength] bounds the character-prefix candidates of [scanAt]. The
     * tokenizer decides whole words here, so a long name is not cut short.
     */
    fun scan(text: String, maxLength: Int = 12, limitPerWord: Int = 6): List<ScanMatch> =
        matches(plan(text, maxLength, limitPerWord))

    private fun plan(text: String, maxLength: Int, limitPerWord: Int): List<PlannedMatch> {
        if (text.isEmpty() || limitPerWord <= 0) return emptyList()
        val key = "$maxLength|$limitPerWord|$text"
        plansByLine[key]?.let { return it }
        val tokens = tokens(text)
        if (tokens.isEmpty()) return emptyList()
        val chainSpans = segmenter.chainSpans(text, tokens)
        val lexicon = Lexicon(
            exactSurfaces = segmenter.exactSpans(text, tokens).map { it.surface },
            deinflectSurfaces = chainSpans.map { it.surface },
            seeds = seeds(chainSpans),
            limitPerWord = limitPerWord,
        )
        val planned = ArrayList<PlannedMatch>()
        for (group in segmenter.groups(text, tokens, lexicon)) {
            val hits = lexicon.hits(group.span.surface, group.span.reading, limitPerWord)
            if (hits.isEmpty()) continue
            planned.add(PlannedMatch(group.span, hits, exact = lexicon.isExact(group.span.surface)))
        }
        plansByLine[key] = planned
        return planned
    }

    /**
     * Collects the words that could answer a tap at [offset], best first.
     *
     * A tap is ambiguous: in 東京都 the reader may mean 東京都, 東京, or 京都, and
     * in 開けた the conjugated word is a better answer than the noun 開け that
     * happens to be a shorter headword. The candidates are therefore not the
     * longest prefixes alone. They are:
     *
     *  * the segmented word under the tap, and any conjugation chain that
     *    contains it;
     *  * compound headwords that contain the tap;
     *  * every dictionary-sized prefix that starts at the tapped character, so
     *    a surface longer than any headword still offers its parts.
     *
     * They are ordered by how well they match the tap: the word [scan] segments
     * around the tap leads wherever the tap landed in it (算 in 予算案 answers
     * 予算案), then spans from that word's start, then spans from the tapped
     * character (tap 天気 in いい天気), a tokenizer-aligned word beats a bare prefix (開けた before 開け), a reading
     * that matches the tokenizer beats a homograph (今日 before 今日は), and a
     * longer span wins the remaining ties. [priority] carries that order to the
     * caller; the entries inside a candidate lead with the dictionary form that
     * covers the tapped surface.
     */
    fun scanAt(text: String, offset: Int, maxLength: Int = 12, limit: Int = 8): List<ScanMatch> {
        if (offset !in text.indices || maxLength <= 0 || limit <= 0) return emptyList()
        if (!FtsText.isJapanese(text.codePointAt(offset))) return emptyList()
        val key = "$maxLength|$limit|$offset|$text"
        val planned = tapsByLine[key] ?: planTap(text, offset, maxLength, limit).also { tapsByLine[key] = it }
        return matches(planned)
    }

    private fun planTap(text: String, offset: Int, maxLength: Int, limit: Int): List<PlannedMatch> {
        val tokens = tokens(text)
        if (tokens.isEmpty()) return emptyList()
        val spans = segmenter.tapSpans(text, tokens, offset, maxLength)
        if (spans.isEmpty()) return emptyList()
        val chains = spans.filter { it.chain }.map { it.span }
        val prefixes = spans.filterNot { it.aligned || it.chain }.map { it.span }
        // The line's own segmentation decides which word leads. Its spans join this
        // batch, so the whole tap costs one query on a line not read before.
        val lineChains = segmenter.chainSpans(text, tokens)
        val lineKey = "$maxLength|$limit|$text"
        val lineSurfaces = if (lineKey in plansByLine) emptyList() else segmenter.exactSpans(text, tokens).map { it.surface }
        val lexicon = Lexicon(
            exactSurfaces = spans.map { it.span.surface },
            deinflectSurfaces = chains.map { it.surface } + prefixes.map { it.surface },
            seeds = seeds(chains),
            limitPerWord = limit,
            prefetch = lineSurfaces + lineChains.flatMap { span -> forms(span.surface).map { it.text } } +
                lineChains.mapNotNull { it.baseForm },
        )

        val candidates = ArrayList<TapCandidate>(spans.size)
        for (candidate in spans) {
            val span = candidate.span
            val hits = lexicon.hits(span.surface, span.reading, limit)
            if (hits.isEmpty()) continue
            val wanted = span.reading?.let(Kana::toHiragana)
            candidates.add(
                TapCandidate(
                    span = span,
                    hits = hits,
                    exact = lexicon.isExact(span.surface),
                    aligned = candidate.aligned,
                    readingMatch = wanted != null && wanted in lexicon.readings(span.surface),
                ),
            )
        }

        // A finger rarely lands on a word's first character, so the word the line segments
        // into around the tap leads, wherever in it the tap landed.
        // A giving or request verb tapped on its own, such as ください in まとめてください, is
        // the word the reader means, so the chain it ends does not take the tap. Aspect
        // helpers such as いる in 見ています stay part of the verb before them.
        val tapped = tokens.firstOrNull { offset >= it.start && offset < it.end }
        val subsidiary = tapped != null && tapped.partOfSpeech(1) == "非自立" && tapped.baseForm in STANDALONE_HELPERS
        val word = plan(text, maxLength, limit)
            .firstOrNull { offset >= it.span.start && offset < it.span.end }
            ?.takeUnless { subsidiary && it.span.start < tapped!!.start }
        if (word != null && candidates.none { it.span.start == word.span.start && it.span.end == word.span.end }) {
            candidates.add(
                TapCandidate(
                    span = word.span.copy(reading = null),
                    hits = word.hits,
                    exact = word.exact,
                    aligned = true,
                    readingMatch = false,
                ),
            )
        }
        val anchor = word?.span?.start ?: if (subsidiary) tapped!!.start else offset
        val ranked = candidates.sortedWith(
            compareBy<TapCandidate> {
                when {
                    word != null && it.span.start == word.span.start && it.span.end == word.span.end -> 0
                    it.span.start == anchor -> 1
                    it.span.start == offset -> 2
                    else -> 3
                }
            }
                .thenBy { if (it.aligned) 0 else 1 }
                .thenByDescending { it.length }
                .thenByDescending { it.readingMatch }
                .thenByDescending { it.exact }
                .thenByDescending { it.hits.firstOrNull()?.row?.score ?: 0.0 },
        )
        return compressStems(ranked)
            .take(limit)
            .mapIndexed { index, candidate ->
                PlannedMatch(candidate.span, candidate.hits, candidate.exact, priority = index)
            }
    }

    /** Drops alternatives that only repeat entries an earlier, better candidate already offers. */
    private fun compressStems(candidates: List<TapCandidate>): List<TapCandidate> {
        val offered = HashSet<Long>()
        val kept = ArrayList<TapCandidate>(candidates.size)
        for (candidate in candidates) {
            val ids = candidate.hits.mapTo(HashSet(candidate.hits.size)) { it.row.id }
            val addsSomething = candidate.exact || !offered.containsAll(ids)
            if (!addsSomething) continue
            offered.addAll(ids)
            kept.add(candidate)
        }
        return kept
    }

    /** Reads the glossaries of every planned word in one pass over the blocks. */
    private fun matches(planned: List<PlannedMatch>): List<ScanMatch> {
        if (planned.isEmpty()) return emptyList()
        val results = results(planned.flatMap { it.hits })
        var next = 0
        return planned.map { match ->
            val count = match.hits.size
            ScanMatch(
                surface = match.span.surface,
                start = match.span.start,
                end = match.span.end,
                results = results.subList(next, next + count).toList(),
                exact = match.exact,
                priority = match.priority,
            ).also { next += count }
        }
    }

    fun search(query: String, limit: Int = 50): List<TermResult> {
        val value = query.trim()
        if (value.isEmpty() || limit <= 0) return emptyList()
        val match = FtsText.buildQuery(value) ?: return emptyList()
        val latin = value.none { FtsText.isJapanese(it.code) }
        val exact = if (latin) {
            rankByGloss(value, results(ftsRows(match, minOf(limit * 3, 150)).map(::Hit))).take(limit)
        } else {
            results(ftsRows(match, limit).map(::Hit))
        }
        if (exact.size >= limit) return exact
        val forms = forms(value)
        if (forms.isEmpty()) return exact

        val seen = exact.mapTo(HashSet(exact.size)) { it.termId }
        val extra = ArrayList<Hit>()
        val formsByText = LinkedHashMap<String, MutableList<Deinflection>>()
        for (form in forms) {
            formsByText.getOrPut(form.text) { ArrayList() }.add(form)
        }
        for ((formText, textForms) in formsByText) {
            if (exact.size + extra.size >= limit) break
            val formQuery = FtsText.buildQuery(formText) ?: continue
            for (row in ftsRows(formQuery, limit)) {
                if (row.id in seen) continue
                val form = textForms.firstOrNull { matchesForm(row, it) } ?: continue
                seen.add(row.id)
                extra.add(Hit(row, form))
                if (exact.size + extra.size >= limit) break
            }
        }
        return exact + results(extra)
    }

    /**
     * FTS finds every entry that mentions the words, in dictionary order, so a word whose
     * ninth sense mentions "apple" can precede 林檎. Inside each dictionary an entry whose
     * sense is the query ("apple (fruit)") goes before one that starts with it, and that
     * before one that only contains it. A dictionary's priority still decides the order
     * between dictionaries, and ties keep the score order the query already gave.
     */
    private fun rankByGloss(query: String, results: List<TermResult>): List<TermResult> {
        val wanted = query.trim().lowercase()
        val word = Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(wanted) + "(?![\\p{L}\\p{N}])")
        fun rank(result: TermResult): Int {
            val senses = ArrayList<String>()
            senseItems(result.glossary, senses)
            var best = Int.MAX_VALUE
            for ((index, sense) in senses.withIndex()) {
                val text = sense.lowercase().trim()
                val bare = text.substringBefore(" (").trim().removePrefix("to ")
                val tier = when {
                    text == wanted || bare == wanted -> 0
                    text.startsWith(wanted) -> 1
                    word.containsMatchIn(text) -> 2
                    else -> continue
                }
                best = minOf(best, tier * 1000 + index)
            }
            return best
        }
        return results
            .groupByTo(LinkedHashMap()) { it.dictionaryId }
            .values
            .flatMap { group -> group.sortedBy(::rank) }
    }

    /** The sense strings of a glossary: plain strings, or the items of Jitendex's `glossary` lists. */
    private fun senseItems(glossary: JsonElement, out: MutableList<String>) {
        when (glossary) {
            is JsonArray -> glossary.forEach { senseItems(it, out) }
            is JsonPrimitive -> if (glossary.isString) out.add(glossary.content)
            is JsonObject -> collectGlossaryLists(glossary, out)
            else -> Unit
        }
    }

    private fun collectGlossaryLists(element: JsonElement, out: MutableList<String>) {
        when (element) {
            is JsonArray -> element.forEach { collectGlossaryLists(it, out) }
            is JsonObject -> {
                val marker = ((element["data"] as? JsonObject)?.get("content") as? JsonPrimitive)?.contentOrNull
                val content = element["content"]
                when {
                    marker == "glossary" -> when (content) {
                        is JsonArray -> content.forEach { out.add(Glossary.text(it)) }
                        null -> Unit
                        else -> out.add(Glossary.text(content))
                    }
                    marker == "extra-info" || marker == "attribution" -> Unit
                    content != null -> collectGlossaryLists(content, out)
                }
            }
            else -> Unit
        }
    }

    /** The entries whose expression or reading is [value] in any kana script, best first. */
    private fun exactRows(value: String): List<TermRow> {
        val rows = rows(variants(value))
        return union(rows, variants(value))
    }

    /** Deinflected entries of a single input, longest dictionary form first. */
    private fun lookupDeinflected(forms: List<Deinflection>, limit: Int): List<Hit> {
        val values = LinkedHashSet<String>()
        for (form in forms) values.addAll(variants(form.text))
        val hits = ArrayList<Hit>()
        val folded = forms.map { Kana.toHiragana(it.text) }
        for (row in union(rows(values), values)) {
            // A form spelled as the headword goes before one that only shares its reading.
            val form = formFor(row, forms, folded, Kana.toHiragana(row.expression))
                ?: formFor(row, forms, folded, Kana.toHiragana(row.reading))
                ?: continue
            hits.add(Hit(row, form))
        }
        hits.sortWith(
            compareByDescending<Hit> { it.deinflection?.text?.length ?: 0 }
                .thenByDescending { it.row.score }
                .thenBy { it.row.expression.length }
                .thenBy { it.row.expression },
        )
        return hits.take(limit)
    }

    /** The first of [forms], whose kana-folded texts are [folded], that spells [text] and fits [row]. */
    private fun formFor(row: TermRow, forms: List<Deinflection>, folded: List<String>, text: String): Deinflection? {
        for (index in forms.indices) {
            if (folded[index] == text && matchesForm(row, forms[index])) return forms[index]
        }
        return null
    }

    /** The dictionary form each chain reaches, keyed by the chain's surface. */
    private fun seeds(spans: Collection<ScanSpan>): Map<String, String> = buildMap {
        for (span in spans) {
            val base = span.baseForm ?: continue
            if (base != span.surface) put(span.surface, base)
        }
    }

    /**
     * Every span of a line resolved from one query: the token-aligned spans exactly, the
     * conjugation chains through the deinflector, and the base forms the tokenizer
     * reported. It tells the segmenter which spans are words and which are only fragments.
     */
    private inner class Lexicon(
        exactSurfaces: Collection<String>,
        deinflectSurfaces: Collection<String>,
        seeds: Map<String, String>,
        limitPerWord: Int,
        prefetch: Collection<String> = emptyList(),
    ) : ScanLexicon {
        private val exact = HashMap<String, List<TermRow>>()
        private val deinflected = HashMap<String, List<Hit>>()
        private val seeded = HashMap<String, List<Hit>>()

        init {
            val formsBySurface = LinkedHashMap<String, List<Deinflection>>()
            for (surface in deinflectSurfaces) {
                if (surface.isEmpty() || surface in formsBySurface) continue
                val forms = forms(surface)
                if (forms.isNotEmpty()) formsBySurface[surface] = forms
            }
            val values = LinkedHashSet<String>()
            for (surface in exactSurfaces) values.addAll(variants(surface))
            for (base in seeds.values) values.addAll(variants(base))
            for (forms in formsBySurface.values) for (form in forms) values.addAll(variants(form.text))
            for (value in prefetch) values.addAll(variants(value))
            val rows = rows(values)

            for (surface in exactSurfaces) {
                if (surface in exact) continue
                val found = union(rows, variants(surface))
                if (found.isNotEmpty()) exact[surface] = found
            }
            for ((surface, base) in seeds) {
                val found = union(rows, variants(base))
                if (found.isNotEmpty()) seeded[surface] = found.map(::Hit)
            }
            for ((surface, forms) in formsBySurface) {
                val formValues = LinkedHashSet<String>()
                for (form in forms) formValues.addAll(variants(form.text))
                val hits = ArrayList<Hit>(2)
                val folded = forms.map { Kana.toHiragana(it.text) }
                for (row in union(rows, formValues)) {
                    val expression = Kana.toHiragana(row.expression)
                    val reading = Kana.toHiragana(row.reading)
                    val form = forms.indices.firstOrNull { index ->
                        (folded[index] == expression || folded[index] == reading) && matchesForm(row, forms[index])
                    }?.let(forms::get) ?: continue
                    hits.add(Hit(row, form))
                    if (hits.size >= limitPerWord) break
                }
                if (hits.isNotEmpty()) deinflected[surface] = hits
            }
        }

        override fun resolves(surface: String): Boolean =
            surface in exact || surface in deinflected || surface in seeded

        private val readingsBySurface = HashMap<String, Set<String>>()

        // The segmenter asks for the same surfaces many times while it groups a line.
        override fun readings(surface: String): Set<String> = readingsBySurface.getOrPut(surface) {
            exact[surface].orEmpty().mapTo(HashSet()) { Kana.toHiragana(it.reading) }
        }

        fun isExact(surface: String): Boolean = surface in exact

        /**
         * The entries for a word. A lemma that covers the whole surface comes
         * first (分かりやすい before わかる, 開ける before 開け), then the entries
         * of the surface itself. Entries whose reading the tokenizer agrees on
         * lead among the exact ones.
         */
        fun hits(surface: String, reading: String?, limit: Int): List<Hit> {
            val wanted = reading?.let(Kana::toHiragana)
            val lemmas = ArrayList<Pair<Hit, Int>>()
            // Deinflected entries carry the rule chain, so they lead a tie with
            // the seed entry that reaches the same base form.
            deinflected[surface].orEmpty().forEach { hit ->
                lemmas.add(hit to (hit.deinflection?.text?.length ?: 0))
            }
            seeded[surface].orEmpty().forEach { lemmas.add(it to it.row.expression.length) }
            lemmas.sortWith(
                compareByDescending<Pair<Hit, Int>> { it.second }
                    .thenByDescending { it.first.row.score },
            )
            val exactRows = if (wanted == null) {
                exact[surface].orEmpty()
            } else {
                exact[surface].orEmpty().sortedByDescending { Kana.toHiragana(it.reading) == wanted }
            }
            val hits = ArrayList<Hit>(limit)
            val seen = HashSet<Long>(limit)
            for ((hit, _) in lemmas) {
                if (hits.size >= limit) return hits
                if (seen.add(hit.row.id)) hits.add(hit)
            }
            for (row in exactRows) {
                if (hits.size >= limit) break
                if (seen.add(row.id)) hits.add(Hit(row))
            }
            return hits
        }
    }

    private fun variants(value: String): Set<String> =
        linkedSetOf(value, Kana.toHiragana(value), Kana.toKatakana(value))

    private fun forms(surface: String): List<Deinflection> =
        formsBySurface.getOrPut(surface) {
            deinflector.deinflect(surface).filter { DeinflectionTags.isDictionaryForm(it.tags) }
        }

    private fun tokens(text: String): List<JapaneseToken> =
        tokensByText.getOrPut(text) { tokenizer.tokenize(text) }

    /**
     * The rows found under any of [values], without repeats, best first. On a tie, a
     * headword spelled as one of [values] goes before a row that only shares its
     * reading, so the particle は leads 歯; then the matched text and the row id decide,
     * which is the order SQLite's index scan used to give.
     */
    private fun union(rows: Map<String, List<TermRow>>, values: Collection<String>): List<TermRow> {
        val merged = LinkedHashMap<Long, TermRow>()
        for (value in values) rows[value]?.forEach { merged.putIfAbsent(it.id, it) }
        if (merged.isEmpty()) return emptyList()
        return merged.values.sortedWith(
            ROW_ORDER
                .thenBy { if (it.expression in values) 0 else 1 }
                .thenBy { if (it.expression in values) it.expression else it.reading }
                .thenBy { it.id },
        )
    }

    /**
     * The rows whose expression or reading is each of [values]. Values seen before come
     * from the cache; the rest are read in one query per [QUERY_CHUNK] values.
     */
    private fun rows(values: Collection<String>): Map<String, List<TermRow>> {
        val result = HashMap<String, List<TermRow>>(values.size * 2)
        val missing = ArrayList<String>()
        for (value in values) {
            val cached = rowsByValue[value]
            if (cached != null) result[value] = cached else missing.add(value)
        }
        for (chunk in missing.chunked(QUERY_CHUNK)) {
            val wanted = chunk.toHashSet()
            val found = HashMap<String, MutableList<TermRow>>()
            val placeholders = chunk.joinToString(", ") { "?" }
            val rows = database.query(
                """
                SELECT $ROW_COLUMNS
                FROM terms t
                JOIN dictionaries d ON d.id = t.dictionaryId
                WHERE d.enabled = 1
                  AND (t.expression IN ($placeholders) OR t.reading IN ($placeholders))
                """,
                chunk + chunk,
            )
            for (row in rows.map(::termRow)) {
                if (row.expression in wanted) found.getOrPut(row.expression) { ArrayList() }.add(row)
                if (row.reading != row.expression && row.reading in wanted) {
                    found.getOrPut(row.reading) { ArrayList() }.add(row)
                }
            }
            for (value in chunk) {
                val list = found[value] ?: emptyList()
                rowsByValue[value] = list
                result[value] = list
            }
        }
        return result
    }

    private fun ftsRows(match: String, limit: Int): List<TermRow> = database.query(
        """
        SELECT $ROW_COLUMNS
        FROM terms_fts
        JOIN terms t ON t.id = terms_fts.rowid
        JOIN dictionaries d ON d.id = t.dictionaryId
        WHERE terms_fts MATCH ? AND d.enabled = 1
        ORDER BY d.priority ASC, t.score DESC, LENGTH(t.expression) ASC
        LIMIT ?
        """,
        listOf(match, limit),
    ).map(::termRow)

    /** True when [row]'s part of speech can take the conjugation [form] undid. */
    private fun matchesForm(row: TermRow, form: Deinflection): Boolean {
        // A chain with no class says nothing about the word, so the glossary need not be read.
        if (form.tags.none(DeinflectionTags::isPartOfSpeechTag)) return true
        return DeinflectionTags.matches(partsOfSpeech(row), form.tags)
    }

    /**
     * Every part-of-speech tag of [row]. The `rules` and `definitionTags` columns hold
     * them for JMdict, but Jitendex keeps them in the glossary, so only a row whose
     * columns name no class pays for reading it.
     */
    private fun partsOfSpeech(row: TermRow): Set<String> {
        row.partsOfSpeech?.let { return it }
        val columns = buildSet {
            row.rules.split(' ').filterTo(this) { it.isNotEmpty() }
            row.definitionTags.split(' ').filterTo(this) { it.isNotEmpty() }
        }
        val tags = if (columns.any(DeinflectionTags::isPartOfSpeechTag)) {
            columns
        } else {
            columns + Glossary.partOfSpeechTags(glossaries.glossary(row.glossary))
        }
        row.partsOfSpeech = tags
        return tags
    }

    /** Full results for [hits], in order, reading each glossary block once. */
    private fun results(hits: List<Hit>): List<TermResult> {
        if (hits.isEmpty()) return emptyList()
        val glossary = glossaries.glossaries(hits.map { it.row.glossary })
        return hits.mapIndexed { index, hit ->
            val row = hit.row
            TermResult(
                termId = row.id,
                dictionaryId = row.dictionaryId,
                dictionaryTitle = row.dictionaryTitle,
                expression = row.expression,
                reading = row.reading,
                definitionTags = row.definitionTags,
                termTags = row.termTags,
                rules = row.rules,
                score = row.score,
                sequence = row.sequence,
                glossary = glossary[index],
                deinflection = hit.deinflection,
            )
        }
    }

    private fun termRow(row: List<Any?>): TermRow = TermRow(
        id = row[0] as Long,
        dictionaryId = row[1] as Long,
        dictionaryTitle = row[2] as String,
        priority = (row[3] as Number).toLong(),
        expression = row[4] as String,
        reading = row[5] as String,
        definitionTags = row[6] as String,
        termTags = row[7] as String,
        rules = row[8] as String,
        score = (row[9] as Number).toDouble(),
        sequence = (row[10] as Number?)?.toLong(),
        glossary = GlossaryLocation(
            block = (row[11] as Number).toLong(),
            offset = (row[12] as Number).toInt(),
            length = (row[13] as Number).toInt(),
        ),
    )

    fun kanji(character: String, limit: Int = 8): List<KanjiResult> {
        val value = character.trim()
        if (value.isEmpty()) return emptyList()
        return database.query(
            """
            SELECT k.id, k.dictionaryId, d.title, k.character, k.onyomi, k.kunyomi, k.tags, k.meanings, k.stats
            FROM kanji k
            JOIN dictionaries d ON d.id = k.dictionaryId
            WHERE d.enabled = 1 AND k.character = ?
            ORDER BY d.priority ASC
            LIMIT ?
            """,
            listOf(value, limit),
        ).map { kanjiResult(it) }
    }

    /**
     * The dictionary words whose expression contains [character], for the kanji detail
     * screen. The FTS column filter keeps the scan inside the index instead of matching
     * a wildcard against every expression in the database.
     */
    fun termsContaining(character: String, limit: Int = 40): List<TermResult> {
        val value = character.trim()
        if (value.isEmpty() || limit <= 0) return emptyList()
        val match = FtsText.buildQuery(value) ?: return emptyList()
        // FTS4 column filters do not accept a quoted phrase after the colon, so the
        // phrase is split into one filtered token per character.
        val filtered = match.split(' ').joinToString(" ") { token -> "expression:${token.trim('"')}" }
        return results(ftsRows(filtered, limit).map(::Hit))
    }

    fun searchKanji(query: String, limit: Int = 20): List<KanjiResult> {
        val match = FtsText.buildQuery(query) ?: return emptyList()
        return database.query(
            """
            SELECT k.id, k.dictionaryId, d.title, k.character, k.onyomi, k.kunyomi, k.tags, k.meanings, k.stats
            FROM kanji_fts
            JOIN kanji k ON k.id = kanji_fts.rowid
            JOIN dictionaries d ON d.id = k.dictionaryId
            WHERE kanji_fts MATCH ? AND d.enabled = 1
            ORDER BY d.priority ASC, LENGTH(k.character) ASC
            LIMIT ?
            """,
            listOf(match, limit),
        ).map { kanjiResult(it) }
    }

    private fun kanjiResult(row: List<Any?>): KanjiResult = KanjiResult(
        kanjiId = row[0] as Long,
        dictionaryId = row[1] as Long,
        dictionaryTitle = row[2] as String,
        character = row[3] as String,
        onyomi = row[4] as String,
        kunyomi = row[5] as String,
        tags = row[6] as String,
        meanings = Json.parseToJsonElement(row[7] as String) as? JsonArray ?: JsonArray(emptyList()),
        stats = Json.parseToJsonElement(row[8] as String) as? JsonObject ?: JsonObject(emptyMap()),
    )

    private companion object {
        const val ROW_COLUMNS = "t.id, t.dictionaryId, d.title, d.priority, t.expression, t.reading, " +
            "t.definitionTags, t.termTags, t.rules, t.score, t.sequence, " +
            "t.glossaryBlock, t.glossaryOffset, t.glossaryLength"

        /** The order every query used: dictionary priority, then score, then the shorter headword. */
        val ROW_ORDER: Comparator<TermRow> = compareBy<TermRow> { it.priority }
            .thenByDescending { it.score }
            .thenBy { it.expression.length }

        const val ROW_CACHE_VALUES = 4096
        const val FORM_CACHE_SURFACES = 2048
        const val LINE_CACHE = 64
        const val TAP_CACHE = 256

        fun <K, V> lruMap(capacity: Int): MutableMap<K, V> = object : LinkedHashMap<K, V>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > capacity
        }
    }
}
