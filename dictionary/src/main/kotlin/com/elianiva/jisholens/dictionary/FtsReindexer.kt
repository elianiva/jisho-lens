package com.elianiva.jisholens.dictionary

/**
 * Rebuilds the term search index of one dictionary from the glossaries already stored
 * in the database, so a change to how glosses are indexed reaches an imported
 * dictionary without downloading or importing it again.
 */
class FtsReindexer(private val database: SqliteDatabase) {
    fun reindex(dictionaryId: Long): Int = database.transaction {
        database.execute(
            "DELETE FROM terms_fts WHERE rowid IN (SELECT id FROM terms WHERE dictionaryId = ?)",
            listOf(dictionaryId),
        )
        val batch = TermFtsBatch(BATCH_SIZE)
        var total = 0
        // One pass over the dictionary's terms, a page at a time by id. The importer writes
        // ids in block order, so each block inflates once. Asking for the terms of each
        // block in turn scanned every term of the dictionary once per block.
        val glossaries = GlossaryReader(database)
        var after = Long.MIN_VALUE
        while (true) {
            val rows = database.query(
                "SELECT id, expression, reading, glossaryBlock, glossaryOffset, glossaryLength FROM terms " +
                    "WHERE dictionaryId = ? AND id > ? ORDER BY id LIMIT ?",
                listOf(dictionaryId, after, PAGE),
            )
            if (rows.isEmpty()) break
            for (row in rows) {
                val location = GlossaryLocation(
                    block = (row[3] as Number).toLong(),
                    offset = (row[4] as Number).toInt(),
                    length = (row[5] as Number).toInt(),
                )
                val json = glossaries.text(location) ?: continue
                batch.add(
                    id = row[0] as Long,
                    expression = FtsText.indexText(row[1] as String),
                    reading = FtsText.indexText(row[2] as String),
                    gloss = FtsText.indexText(Glossary.text(json)),
                )
                total++
                if (batch.size == BATCH_SIZE) database.flush(batch)
            }
            after = rows.last()[0] as Long
        }
        database.flush(batch)
        total
    }

    private companion object {
        const val PAGE = 5_000
        const val BATCH_SIZE = 2_000
    }
}
