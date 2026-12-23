package com.elianiva.jisholens.dictionary

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

data class ImportSummary(
    val dictionaryId: Long,
    val title: String,
    val counts: Map<String, Int>,
    val durationMillis: Long,
)

class ImportCancelledException : Exception("Dictionary import cancelled")

/**
 * Imports a Yomitan archive into the SQLite schema.
 *
 * The whole import runs in one transaction, so a failure leaves no partial
 * dictionary behind. Importing a dictionary whose title already exists replaces
 * it, keeping its priority, alias, and enabled state.
 *
 * Rows are read as column spans over the bank text and appended to columnar
 * batches, so a 500,000-row dictionary does not allocate an object tree per
 * entry.
 */
class YomitanImporter(
    private val database: SqliteDatabase,
    private val onProgress: (String) -> Unit = {},
    private val batchSize: Int = 2_000,
    /** Also called from the threads that prepare term banks. */
    private val shouldContinue: () -> Boolean = { true },
) {
    private val store = DictionaryStore(database)

    fun import(archive: YomitanArchive, alias: String? = null): ImportSummary {
        val startedAt = System.nanoTime()
        val index = archive.readIndex()
        val previous = store.findByTitle(index.title)
        onProgress("Importing ${index.title} (format ${index.formatVersion})")
        checkCancelled()

        val counts = database.transaction {
            if (previous != null) {
                store.delete(previous.id)
            }
            val dictionaryId = insertDictionary(
                index = index,
                alias = alias ?: previous?.alias,
                priority = previous?.priority,
                enabled = previous?.enabled ?: true,
            )
            // Indexes are rebuilt once at the end: maintaining six b-trees for
            // every inserted row is the slowest part of a bulk load. Only the tables
            // this archive fills lose theirs, so a small pitch or frequency import
            // does not rebuild the term indexes of every other dictionary.
            DictionarySchema.dropIndexes(database, bulkTables(archive))

            val imported = LinkedHashMap<String, Int>()
            imported["tags"] = importTags(archive, dictionaryId, index)
            imported["terms"] = importTerms(archive, dictionaryId, index)
            imported["termMeta"] = importTermMeta(archive, dictionaryId)
            imported["kanji"] = importKanji(archive, dictionaryId, index)
            imported["kanjiMeta"] = importKanjiMeta(archive, dictionaryId)
            imported["media"] = importMedia(archive, dictionaryId)

            database.execute(
                "UPDATE dictionaries SET countsJson = ? WHERE id = ?",
                listOf(countsJson(imported), dictionaryId),
            )
            DictionarySchema.createIndexes(database)
            if (needsReverseIndexes()) {
                DictionarySchema.createReverseIndexes(database)
            }
            dictionaryId to imported
        }

        val durationMillis = (System.nanoTime() - startedAt) / 1_000_000
        return ImportSummary(counts.first, index.title, counts.second, durationMillis)
    }

    private fun insertDictionary(
        index: YomitanIndex,
        alias: String?,
        priority: Int?,
        enabled: Boolean,
    ): Long {
        val nextPriority = priority
            ?: ((database.query("SELECT COALESCE(MAX(priority), -1) + 1 FROM dictionaries").first().first() as Number).toInt())
        database.execute(
            """
            INSERT INTO dictionaries (
                title, revision, formatVersion, sequenced, enabled, priority, alias, importDate,
                importSuccess, prefixWildcardsSupported, styles, frequencyMode, sourceLanguage,
                targetLanguage, author, url, description, attribution, isUpdatable, indexUrl,
                downloadUrl, countsJson
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            listOf(
                index.title,
                index.revision,
                index.formatVersion,
                index.sequenced.asInt(),
                enabled.asInt(),
                nextPriority,
                alias,
                System.currentTimeMillis(),
                1,
                index.prefixWildcardsSupported.asInt(),
                index.styles,
                index.frequencyMode,
                index.sourceLanguage,
                index.targetLanguage,
                index.author,
                index.url,
                index.description,
                index.attribution,
                index.isUpdatable?.asInt(),
                index.indexUrl,
                index.downloadUrl,
                null,
            ),
        )
        return (database.query("SELECT last_insert_rowid()").first().first() as Number).toLong()
    }

    private fun importTags(archive: YomitanArchive, dictionaryId: Long, index: YomitanIndex): Int {
        val tags = ArrayList<YomitanTag>()
        archive.bankNames("tag_bank_").forEach { bank ->
            checkCancelled()
            archive.forEachBankRow(bank) { row ->
                checkCancelled()
                YomitanParsing.tag(row)?.let { tags.add(it) }
            }
        }
        if (tags.isEmpty()) {
            tags.addAll(index.tagMeta)
        }
        if (tags.isEmpty()) return 0

        var id = nextId("tags")
        val batch = TagBatch(batchSize, dictionaryId)
        tags.forEach { tag ->
            batch.add(id++, tag)
            if (batch.size == batchSize) flush(batch)
        }
        flush(batch)
        onProgress("Imported ${tags.size} tags")
        return tags.size
    }

    /**
     * Imports the term banks. Unzipping, parsing, and compressing them takes longer than the
     * inserts, so [TERM_WORKERS] threads prepare the banks ahead while this thread, the only
     * one that touches the database, writes them in order.
     */
    private fun importTerms(archive: YomitanArchive, dictionaryId: Long, index: YomitanIndex): Int {
        val banks = ArrayDeque(archive.bankNames("term_bank_"))
        if (banks.isEmpty()) return 0
        val firstTerm = nextId("terms")
        var nextTerm = firstTerm
        var nextBlock = GlossaryBlockWriter.nextId(database)
        val workers = Executors.newFixedThreadPool(TERM_WORKERS)
        try {
            val ahead = ArrayDeque<PendingBank>()
            while (true) {
                checkCancelled()
                while (banks.isNotEmpty() && ahead.size <= TERM_WORKERS) {
                    val size = archive.size(banks.first())
                    // Some dictionaries put everything in one huge bank, and two of those at
                    // once would not fit in a phone's heap.
                    if (ahead.isNotEmpty() && ahead.sumOf { it.size } + size > MAX_BYTES_AHEAD) break
                    val name = banks.removeFirst()
                    ahead.add(PendingBank(name, size, workers.submit<TermBank> { termBank(archive, name, dictionaryId, index) }))
                }
                val next = ahead.firstOrNull() ?: break
                val bank = try {
                    next.bank.get()
                } catch (error: ExecutionException) {
                    throw error.cause ?: error
                }
                ahead.removeFirst()
                bank.blocks.forEachIndexed { block, data ->
                    GlossaryBlockWriter.insert(database, nextBlock + block, dictionaryId, data)
                }
                var count = 0
                for ((terms, fts) in bank.batches) {
                    checkCancelled()
                    terms.firstId = nextTerm
                    terms.firstBlock = nextBlock
                    fts.firstId = nextTerm
                    nextTerm += terms.size
                    count += terms.size
                    flush(terms)
                    flush(fts)
                }
                nextBlock += bank.blocks.size
                onProgress("${next.name}: $count terms")
            }
        } finally {
            // The caller closes the archive next, so no worker may still be reading it.
            workers.shutdownNow()
            workers.awaitTermination(1, TimeUnit.MINUTES)
        }
        return (nextTerm - firstTerm).toInt()
    }

    private class PendingBank(val name: String, val size: Long, val bank: Future<TermBank>)

    /** One term bank ready to insert. Its rows count terms and blocks from the start of the bank. */
    private class TermBank(val blocks: List<ByteArray>, val batches: List<Pair<TermBatch, TermFtsBatch>>)

    /** Reads one term bank. Runs on a worker, so it must not touch [database]. */
    private fun termBank(archive: YomitanArchive, name: String, dictionaryId: Long, index: YomitanIndex): TermBank {
        val v3 = index.formatVersion != 1
        val blocks = ArrayList<ByteArray>()
        val batches = ArrayList<Pair<TermBatch, TermFtsBatch>>()
        GlossaryBlockWriter(firstId = 0) { _, data -> blocks.add(data) }.use { glossaries ->
            archive.forEachBankRow(name) { row ->
                checkCancelled()
                val expression = row.string(0)
                if (!expression.isNullOrEmpty()) {
                    val reading = row.string(1)?.ifEmpty { expression } ?: expression
                    val glossaryJson = if (!v3) {
                        arrayFrom(row, 5)
                    } else {
                        if (row.has(5)) row.raw(5) else "[]"
                    }
                    val glossaryText = if (v3 && row.isArray(5)) {
                        Glossary.text(row.source, row.start(5), row.end(5))
                    } else {
                        Glossary.text(glossaryJson)
                    }
                    if (v3 && row.isArray(5)) {
                        glossaries.add(row.source, row.start(5), row.end(5))
                    } else {
                        glossaries.add(glossaryJson)
                    }
                    val definitionTags = row.string(2).orEmpty()
                    val rules = row.string(3).orEmpty()
                    if (batches.isEmpty() || batches.last().first.size == batchSize) {
                        batches.add(TermBatch(batchSize, dictionaryId) to TermFtsBatch(batchSize))
                    }
                    val (terms, fts) = batches.last()
                    terms.add(
                        expression = expression,
                        reading = reading,
                        definitionTags = definitionTags,
                        rules = rules,
                        score = row.number(4),
                        glossaryBlock = glossaries.blockId.toInt(),
                        glossaryOffset = glossaries.offset,
                        glossaryLength = glossaries.size,
                        sequence = if (v3) row.long(6) else null,
                        termTags = if (v3) row.string(7).orEmpty() else "",
                        expressionReverse = if (index.prefixWildcardsSupported) reverse(expression) else "",
                        readingReverse = if (index.prefixWildcardsSupported) reverse(reading) else "",
                        glossaryPartsOfSpeech = glossaryPartsOfSpeech(rules, definitionTags) {
                            if (v3 && row.isArray(5)) {
                                Glossary.partOfSpeechTags(row.source, row.start(5), row.end(5))
                            } else {
                                Glossary.partOfSpeechTags(glossaryJson)
                            }
                        },
                    )
                    fts.add(
                        id = fts.size.toLong(),
                        expression = FtsText.indexText(expression),
                        reading = FtsText.indexText(reading),
                        gloss = FtsText.indexText(glossaryText),
                    )
                }
            }
        }
        return TermBank(blocks, batches)
    }

    private fun importTermMeta(archive: YomitanArchive, dictionaryId: Long): Int {
        val batch = TermMetaBatch(batchSize, dictionaryId)
        var nextId = nextId("term_meta")
        var total = 0
        for (bank in archive.bankNames("term_meta_bank_")) {
            checkCancelled()
            var bankCount = 0
            archive.forEachBankRow(bank) { row ->
                checkCancelled()
                val expression = row.string(0)
                val mode = row.string(1)
                if (expression != null && mode != null) {
                    val data = if (row.has(2)) row.raw(2) else "null"
                    val frequency = if (mode == "freq") TermFrequency.parse(data) else null
                    batch.add(nextId++, expression, mode, data, frequency)
                    bankCount++
                    if (batch.size == batchSize) flush(batch)
                }
            }
            total += bankCount
            onProgress("$bank: $bankCount term metadata")
            flush(batch)
        }
        return total
    }

    private fun importKanji(archive: YomitanArchive, dictionaryId: Long, index: YomitanIndex): Int {
        val batch = KanjiBatch(batchSize, dictionaryId)
        val fts = KanjiFtsBatch(batchSize)
        val v3 = index.formatVersion != 1
        var nextId = nextId("kanji")
        var total = 0
        for (bank in archive.bankNames("kanji_bank_")) {
            checkCancelled()
            var bankCount = 0
            archive.forEachBankRow(bank) { row ->
                checkCancelled()
                val character = row.string(0)
                if (!character.isNullOrEmpty()) {
                    val meaningsJson = if (v3 && row.isArray(4)) row.raw(4) else arrayFrom(row, 4)
                    val meaningsText = if (v3 && row.isArray(4)) {
                        Glossary.text(row.source, row.start(4), row.end(4))
                    } else {
                        Glossary.text(meaningsJson)
                    }
                    val kanjiId = nextId++
                    batch.add(
                        id = kanjiId,
                        character = character,
                        onyomi = row.string(1).orEmpty(),
                        kunyomi = row.string(2).orEmpty(),
                        tags = row.string(3).orEmpty(),
                        meaningsJson = meaningsJson,
                        statsJson = if (v3 && row.isObject(5)) row.raw(5) else "{}",
                    )
                    fts.add(kanjiId, FtsText.indexText(character), FtsText.indexText(meaningsText))
                    bankCount++
                    if (batch.size == batchSize) {
                        flush(batch)
                        flush(fts)
                    }
                }
            }
            total += bankCount
            onProgress("$bank: $bankCount kanji")
            flush(batch)
            flush(fts)
        }
        return total
    }

    private fun importKanjiMeta(archive: YomitanArchive, dictionaryId: Long): Int {
        val batch = KanjiMetaBatch(batchSize, dictionaryId)
        var nextId = nextId("kanji_meta")
        var total = 0
        for (bank in archive.bankNames("kanji_meta_bank_")) {
            checkCancelled()
            var bankCount = 0
            archive.forEachBankRow(bank) { row ->
                checkCancelled()
                val character = row.string(0)
                val mode = row.string(1)
                if (character != null && mode != null) {
                    batch.add(nextId++, character, mode, if (row.has(2)) row.raw(2) else "null")
                    bankCount++
                    if (batch.size == batchSize) flush(batch)
                }
            }
            total += bankCount
            onProgress("$bank: $bankCount kanji metadata")
            flush(batch)
        }
        return total
    }

    private fun importMedia(archive: YomitanArchive, dictionaryId: Long): Int {
        val names = archive.mediaNames()
        if (names.isEmpty()) return 0
        val batch = MediaBatch(batchSize, dictionaryId)
        var nextId = nextId("media")
        for (name in names) {
            checkCancelled()
            val bytes = archive.readBytes(name)
            val size = ImageSize.read(bytes)
            batch.add(nextId++, name, mimeType(name), size?.first, size?.second, bytes)
            if (batch.size == batchSize) flush(batch)
        }
        flush(batch)
        onProgress("Imported ${names.size} media files")
        return names.size
    }

    private fun checkCancelled() {
        if (!shouldContinue()) throw ImportCancelledException()
    }

    private fun flush(batch: ColumnBatch) {
        if (batch.size == 0) return
        database.executeBatch(batch.sql, batch.size) { row, arguments -> batch.bind(row, arguments) }
        batch.clear()
    }

    /** JSON array assembled from columns [from] onwards, used by format 1 banks. */
    private fun arrayFrom(row: JsonRow, from: Int): String {
        if (row.columnCount <= from) return "[]"
        val builder = StringBuilder(128)
        builder.append('[')
        for (column in from until row.columnCount) {
            if (column > from) builder.append(',')
            builder.append(row.raw(column))
        }
        builder.append(']')
        return builder.toString()
    }

    /** The large tables [archive] writes rows into. Tags are a few hundred rows, so they keep their index. */
    private fun bulkTables(archive: YomitanArchive): Set<String> = buildSet {
        if (archive.bankNames("term_bank_").isNotEmpty()) addAll(listOf("terms", "glossary_blocks"))
        if (archive.bankNames("term_meta_bank_").isNotEmpty()) add("term_meta")
        if (archive.bankNames("kanji_bank_").isNotEmpty()) add("kanji")
        if (archive.bankNames("kanji_meta_bank_").isNotEmpty()) add("kanji_meta")
        if (archive.mediaNames().isNotEmpty()) add("media")
    }

    private fun needsReverseIndexes(): Boolean =
        (database.query(
            "SELECT COUNT(*) FROM dictionaries WHERE prefixWildcardsSupported = 1",
        ).first().first() as Number).toInt() > 0

    private fun nextId(table: String): Long =
        (database.query("SELECT COALESCE(MAX(id), 0) + 1 FROM $table").first().first() as Number).toLong()

    private fun reverse(value: String): String {
        val builder = StringBuilder(value.length)
        var index = value.length
        while (index > 0) {
            val codePoint = value.codePointBefore(index)
            builder.appendCodePoint(codePoint)
            index -= Character.charCount(codePoint)
        }
        return builder.toString()
    }

    private fun mimeType(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "apng", "png" -> "image/png"
        "avif" -> "image/avif"
        "bmp" -> "image/bmp"
        "gif" -> "image/gif"
        "ico" -> "image/x-icon"
        "jpeg", "jpg" -> "image/jpeg"
        "svg" -> "image/svg+xml"
        "tga" -> "image/x-tga"
        "tif", "tiff" -> "image/tiff"
        "webp" -> "image/webp"
        else -> "application/octet-stream"
    }

    private fun countsJson(counts: Map<String, Int>): String = buildJsonObject {
        counts.forEach { (key, value) -> put(key, value) }
    }.toString()

    private fun Boolean.asInt(): Int = if (this) 1 else 0

    private companion object {
        /** Two keep up with the inserts; more would only cost memory and heat. */
        const val TERM_WORKERS = 2

        /** Uncompressed bank bytes prepared ahead of the inserts, unless a single bank is larger. */
        const val MAX_BYTES_AHEAD = 24L * 1024 * 1024
    }
}
