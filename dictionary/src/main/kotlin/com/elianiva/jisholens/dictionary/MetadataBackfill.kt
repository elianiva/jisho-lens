package com.elianiva.jisholens.dictionary

/**
 * Fills the columns that schema version 3 added on a database imported before it: the
 * glossary's part-of-speech codes on each term, and the rank and reading of each `freq`
 * row of `term_meta`.
 *
 * Each [step] fills one page in its own transaction. A lookup parses the JSON of a row
 * that is still null, as it did before version 3, so lookups give the same answers while
 * this runs, and an interrupted run resumes at the first null row.
 */
class MetadataBackfill(private val database: SqliteDatabase) {
    private var afterTerm = Long.MIN_VALUE
    private var afterMeta = Long.MIN_VALUE
    private var blockId = Long.MIN_VALUE
    private var block: ByteArray? = null

    /** True when the database still has rows to fill. */
    fun needed(): Boolean = database.userVersion() < DictionarySchema.VERSION

    /** Fills one page. Returns false once none are left. */
    fun step(): Boolean {
        if (!needed()) return false
        if (database.transaction { fillTerms() || fillFrequencies() }) return true
        database.execute("PRAGMA user_version = ${DictionarySchema.VERSION}")
        return false
    }

    private fun fillTerms(): Boolean {
        val rows = database.query(
            """
            SELECT id, rules, definitionTags, glossaryBlock, glossaryOffset, glossaryLength FROM terms
            WHERE id > ? AND glossaryPartsOfSpeech IS NULL ORDER BY id LIMIT ?
            """,
            listOf(afterTerm, TERM_PAGE),
        )
        if (rows.isEmpty()) return false
        val values = Array(rows.size) { index ->
            val row = rows[index]
            glossaryPartsOfSpeech(row[1] as String, row[2] as String) {
                val data = block((row[3] as Number).toLong()) ?: return@glossaryPartsOfSpeech emptySet()
                val offset = (row[4] as Number).toInt()
                val length = (row[5] as Number).toInt()
                if (offset < 0 || offset + length > data.size) return@glossaryPartsOfSpeech emptySet()
                Glossary.partOfSpeechTags(String(data, offset, length, Charsets.UTF_8))
            }
        }
        database.executeBatch("UPDATE terms SET glossaryPartsOfSpeech = ? WHERE id = ?", rows.size) { index, arguments ->
            arguments.add(values[index])
            arguments.add(rows[index][0])
        }
        afterTerm = rows.last()[0] as Long
        return true
    }

    private fun fillFrequencies(): Boolean {
        val rows = database.query(
            "SELECT id, data FROM term_meta WHERE id > ? AND mode = 'freq' AND frequency IS NULL ORDER BY id LIMIT ?",
            listOf(afterMeta, META_PAGE),
        )
        if (rows.isEmpty()) return false
        // A row with no number stays null, and [afterMeta] moves past it.
        val parsed = rows.mapNotNull { row -> TermFrequency.parse(row[1] as String)?.let { row[0] to it } }
        database.executeBatch("UPDATE term_meta SET frequency = ?, reading = ? WHERE id = ?", parsed.size) { index, arguments ->
            val (id, frequency) = parsed[index]
            arguments.add(frequency.value)
            arguments.add(frequency.reading)
            arguments.add(id)
        }
        afterMeta = rows.last()[0] as Long
        return true
    }

    /** Terms are stored in block order, so one inflated block serves a run of rows. */
    private fun block(id: Long): ByteArray? {
        if (id != blockId) {
            blockId = id
            block = (database.query("SELECT data FROM glossary_blocks WHERE id = ?", listOf(id))
                .firstOrNull()?.get(0) as? ByteArray)?.let(JsonCompression::inflate)
        }
        return block
    }

    private companion object {
        const val TERM_PAGE = 2_000
        const val META_PAGE = 5_000
    }
}

internal fun SqliteDatabase.userVersion(): Int =
    (query("PRAGMA user_version").firstOrNull()?.firstOrNull() as? Number)?.toInt() ?: 0
