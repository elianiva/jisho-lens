package com.elianiva.jisholens.dictionary

/**
 * Appends glossaries to compressed blocks instead of compressing each row.
 *
 * Per-row zlib spends about 40 bytes on a stream header for a few hundred bytes
 * of text, so a 500,000-term dictionary pays several megabytes of headers and
 * thousands of small compressions. A lookup, though, inflates a whole block to
 * read one entry, so a block must stay small. On Jitendex, 64 KiB blocks store
 * 26% more than 4 MiB blocks did, and inflate in 1/70 of the time and memory.
 *
 * Each term stores the block id, the byte offset, and the length inside the
 * uncompressed block. [write] gets each finished block, numbered from [firstId].
 */
internal class GlossaryBlockWriter(
    firstId: Long,
    private val targetSize: Int = BLOCK_SIZE,
    private val write: (id: Long, data: ByteArray) -> Unit,
) : AutoCloseable {
    private val compressor = JsonCompression.Compressor()
    private var buffer = ByteArray(targetSize)
    private var length = 0
    private var currentBlockId = firstId

    var blockId = 0L
        private set

    var offset = 0
        private set

    var size = 0
        private set

    fun add(value: String) {
        add(value.toByteArray(Charsets.UTF_8))
    }

    /** Encodes a range of the bank text straight into the block, with no intermediate string. */
    fun add(text: String, start: Int, end: Int) {
        val worstCase = Utf8.maxBytes(end - start)
        if (length > 0 && length + worstCase > targetSize) flush()
        ensureCapacity(worstCase)
        blockId = currentBlockId
        offset = length
        val written = Utf8.encode(text, start, end, buffer, length)
        size = written
        length += written
    }

    fun add(bytes: ByteArray, from: Int = 0, count: Int = bytes.size - from) {
        if (length > 0 && length + count > targetSize) flush()
        ensureCapacity(count)
        System.arraycopy(bytes, from, buffer, length, count)
        blockId = currentBlockId
        offset = length
        size = count
        length += count
    }

    /** One entry larger than a block gets a block of its own. */
    private fun ensureCapacity(bytes: Int) {
        if (length + bytes > buffer.size) buffer = buffer.copyOf(maxOf(length + bytes, buffer.size * 2))
    }

    fun flush() {
        if (length == 0) return
        write(currentBlockId, compressor.compress(buffer, 0, length))
        currentBlockId++
        length = 0
    }

    override fun close() {
        flush()
        compressor.close()
    }

    companion object {
        const val BLOCK_SIZE = 64 * 1024

        fun nextId(database: SqliteDatabase): Long =
            (database.query("SELECT COALESCE(MAX(id), 0) + 1 FROM glossary_blocks").first().first() as Number).toLong()

        fun insert(database: SqliteDatabase, id: Long, dictionaryId: Long, data: ByteArray) = database.execute(
            "INSERT INTO glossary_blocks (id, dictionaryId, data) VALUES (?, ?, ?)",
            listOf(id, dictionaryId, data),
        )
    }
}
