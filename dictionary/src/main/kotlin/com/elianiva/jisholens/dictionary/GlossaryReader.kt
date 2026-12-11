package com.elianiva.jisholens.dictionary

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray

/**
 * Reads glossary JSON out of the compressed blocks, keeping recently inflated blocks
 * up to [budgetBytes].
 *
 * Neighbouring words of a line often share a block, and a tap on the same line reads
 * the same blocks again, so the cache answers most reads without inflating anything.
 * The budget bounds memory: a database from before [GlossaryCompactor] still has
 * 4 MiB blocks, and a scan used to inflate dozens of them at once.
 */
internal class GlossaryReader(
    private val database: SqliteDatabase,
    private val budgetBytes: Int = 4 * 1024 * 1024,
) {
    private val blocks = LinkedHashMap<Long, ByteArray>(64, 0.75f, true)
    private var cachedBytes = 0

    /** The glossary of each location, keyed by its index in [locations]. */
    fun glossaries(locations: List<GlossaryLocation>): Array<JsonArray> {
        val result = Array(locations.size) { EMPTY }
        // Block by block, so a set of rows spread over many legacy blocks holds one in memory at a time.
        for ((block, indices) in locations.indices.groupBy { locations[it].block }) {
            val data = block(block) ?: continue
            for (index in indices) result[index] = parse(data, locations[index])
        }
        return result
    }

    fun glossary(location: GlossaryLocation): JsonArray {
        val data = block(location.block) ?: return EMPTY
        return parse(data, location)
    }

    /** The raw JSON text of [location], for indexing. */
    fun text(location: GlossaryLocation): String? {
        val data = block(location.block) ?: return null
        return String(data, location.offset, location.length, Charsets.UTF_8)
    }

    fun clear() {
        blocks.clear()
        cachedBytes = 0
    }

    private fun parse(data: ByteArray, location: GlossaryLocation): JsonArray {
        if (location.offset < 0 || location.offset + location.length > data.size) return EMPTY
        return Json.parseToJsonElement(String(data, location.offset, location.length, Charsets.UTF_8)) as? JsonArray
            ?: EMPTY
    }

    private fun block(id: Long): ByteArray? {
        blocks[id]?.let { return it }
        val compressed = database.query("SELECT data FROM glossary_blocks WHERE id = ?", listOf(id))
            .firstOrNull()?.get(0) as? ByteArray ?: return null
        return JsonCompression.inflate(compressed).also { put(id, it) }
    }

    private fun put(id: Long, data: ByteArray) {
        blocks[id] = data
        cachedBytes += data.size
        // The newest block stays even when it alone is over budget; the caller is about to read it.
        val iterator = blocks.entries.iterator()
        while (cachedBytes > budgetBytes && blocks.size > 1) {
            val eldest = iterator.next()
            cachedBytes -= eldest.value.size
            iterator.remove()
        }
    }

    private companion object {
        val EMPTY = JsonArray(emptyList())
    }
}

/** Where one term's glossary sits: its block, and the byte range in the inflated block. */
internal data class GlossaryLocation(val block: Long, val offset: Int, val length: Int)
