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

    /** Parsed glossaries of recent entries, so a tap on a word shown before parses no JSON. */
    private val parsed = object : LinkedHashMap<GlossaryLocation, JsonArray>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<GlossaryLocation, JsonArray>?) =
            size > PARSED_ENTRIES
    }

    /** The glossary of each location, keyed by its index in [locations]. */
    fun glossaries(locations: List<GlossaryLocation>): Array<JsonArray> {
        val result = Array(locations.size) { EMPTY }
        val missing = ArrayList<Int>()
        for (index in locations.indices) {
            val cached = parsed[locations[index]]
            if (cached != null) result[index] = cached else missing.add(index)
        }
        if (missing.isEmpty()) return result
        // The blocks not in memory come in one query per FETCH_BLOCKS, still compressed, and
        // inflate one at a time, so a database whose blocks are still 4 MiB stays bounded.
        for (chunk in missing.groupBy { locations[it].block }.entries.chunked(FETCH_BLOCKS)) {
            val compressed = compressedBlocks(chunk.map { it.key }.filter { it !in blocks })
            for ((block, indices) in chunk) {
                val data = blocks[block] ?: compressed[block]?.let { JsonCompression.inflate(it).also { put(block, it) } }
                    ?: continue
                for (index in indices) result[index] = parse(data, locations[index])
            }
        }
        return result
    }

    private fun compressedBlocks(ids: List<Long>): Map<Long, ByteArray> {
        if (ids.isEmpty()) return emptyMap()
        val placeholders = ids.joinToString(", ") { "?" }
        return database.query("SELECT id, data FROM glossary_blocks WHERE id IN ($placeholders)", ids)
            .associate { (it[0] as Number).toLong() to it[1] as ByteArray }
    }

    fun glossary(location: GlossaryLocation): JsonArray {
        parsed[location]?.let { return it }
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
        parsed.clear()
        cachedBytes = 0
    }

    private fun parse(data: ByteArray, location: GlossaryLocation): JsonArray {
        if (location.offset < 0 || location.offset + location.length > data.size) return EMPTY
        val glossary = Json.parseToJsonElement(String(data, location.offset, location.length, Charsets.UTF_8)) as? JsonArray
            ?: EMPTY
        parsed[location] = glossary
        return glossary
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

        /** A full tap shows up to 64 entries; a few taps' worth stay parsed. */
        const val PARSED_ENTRIES = 512
        const val FETCH_BLOCKS = 16
    }
}

/** Where one term's glossary sits: its block, and the byte range in the inflated block. */
internal data class GlossaryLocation(val block: Long, val offset: Int, val length: Int)
