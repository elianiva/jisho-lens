package com.elianiva.jisholens.dictionary

/**
 * Rewrites the 4 MiB glossary blocks of databases imported before schema version 2
 * into [GlossaryBlockWriter.BLOCK_SIZE] blocks.
 *
 * A lookup inflates a whole block to read one entry, so on the old layout a dense
 * line inflated hundreds of megabytes and ran out of memory. Each [step] moves one
 * old block in its own transaction: the terms point at either the old block or the
 * new ones, never at nothing, so lookups keep working between steps and an
 * interrupted run resumes where it stopped.
 *
 * Callers must drop cached term rows after each step, since the rows they hold
 * point at the block that step deleted.
 */
class GlossaryCompactor(private val database: SqliteDatabase) {
    private class LegacyBlock(val id: Long, val firstTerm: Long, val lastTerm: Long)

    private var pending: ArrayDeque<LegacyBlock>? = null

    /** True when the database still has old blocks to rewrite. */
    fun needed(): Boolean = database.userVersion() < COMPACT_VERSION

    /** Rewrites one old block. Returns false once none are left. */
    fun step(): Boolean {
        if (!needed()) return false
        val queue = pending ?: legacyBlocks().also { pending = it }
        val block = queue.removeFirstOrNull()
        if (block == null) {
            database.execute("PRAGMA user_version = $COMPACT_VERSION")
            return false
        }
        database.transaction { rewrite(block) }
        return true
    }

    /** Old blocks ran to 4 MiB; new ones stay near 64 KiB unless one entry is larger. */
    private fun legacyBlocks(): ArrayDeque<LegacyBlock> = database.query(
        """
        SELECT glossaryBlock, MIN(id), MAX(id) FROM terms
        GROUP BY glossaryBlock
        HAVING MAX(glossaryOffset + glossaryLength) > ?
        """,
        listOf(LEGACY_BLOCK_BYTES),
    ).mapTo(ArrayDeque()) { LegacyBlock(it[0] as Long, it[1] as Long, it[2] as Long) }

    private fun rewrite(block: LegacyBlock) {
        val row = database.query(
            "SELECT dictionaryId, data FROM glossary_blocks WHERE id = ?",
            listOf(block.id),
        ).firstOrNull() ?: return
        val data = JsonCompression.inflate(row[1] as ByteArray)
        // The terms of one block were imported together, so their ids form a narrow range
        // and the primary key finds them without an index on glossaryBlock.
        val terms = database.query(
            """
            SELECT id, glossaryOffset, glossaryLength FROM terms
            WHERE id BETWEEN ? AND ? AND glossaryBlock = ?
            ORDER BY glossaryOffset
            """,
            listOf(block.firstTerm, block.lastTerm, block.id),
        )
        val ids = LongArray(terms.size)
        val blocks = LongArray(terms.size)
        val offsets = IntArray(terms.size)
        val lengths = IntArray(terms.size)
        val dictionaryId = row[0] as Long
        GlossaryBlockWriter(GlossaryBlockWriter.nextId(database)) { id, bytes ->
            GlossaryBlockWriter.insert(database, id, dictionaryId, bytes)
        }.use { writer ->
            terms.forEachIndexed { index, term ->
                val offset = (term[1] as Number).toInt()
                val length = (term[2] as Number).toInt()
                writer.add(data, offset, length)
                ids[index] = term[0] as Long
                blocks[index] = writer.blockId
                offsets[index] = writer.offset
                lengths[index] = writer.size
            }
        }
        database.executeBatch(
            "UPDATE terms SET glossaryBlock = ?, glossaryOffset = ?, glossaryLength = ? WHERE id = ?",
            terms.size,
        ) { index, arguments ->
            arguments.add(blocks[index])
            arguments.add(offsets[index])
            arguments.add(lengths[index])
            arguments.add(ids[index])
        }
        database.execute("DELETE FROM glossary_blocks WHERE id = ?", listOf(block.id))
    }

    private companion object {
        const val LEGACY_BLOCK_BYTES = 4 * GlossaryBlockWriter.BLOCK_SIZE

        /** The schema version that introduced the small blocks; [MetadataBackfill] takes it further. */
        const val COMPACT_VERSION = 2
    }
}
