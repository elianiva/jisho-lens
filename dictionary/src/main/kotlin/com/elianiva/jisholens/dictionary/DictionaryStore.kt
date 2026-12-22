package com.elianiva.jisholens.dictionary

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** A row of the `tags` table. */
data class TagRecord(
    val dictionaryId: Long,
    val name: String,
    val category: String,
    val sortOrder: Int,
    val notes: String,
    val score: Double,
)

/** A row of the `term_meta` table. [data] is the original JSON value. */
data class TermMetaRecord(
    val dictionaryId: Long,
    val expression: String,
    val mode: String,
    val data: String,
    /** The rank of a `freq` row, read at import; null for other modes. */
    val frequency: TermFrequency? = null,
)

/** A row of the `media` table. */
class MediaRecord(
    val dictionaryId: Long,
    val path: String,
    val mediaType: String,
    val width: Int?,
    val height: Int?,
    val data: ByteArray,
)

/** A row of the `dictionaries` table. */
data class DictionaryRecord(
    val id: Long,
    val title: String,
    val revision: String,
    val formatVersion: Int,
    val sequenced: Boolean,
    val enabled: Boolean,
    val priority: Int,
    val alias: String?,
    val importDate: Long,
    val importSuccess: Boolean,
    val prefixWildcardsSupported: Boolean,
    val counts: Map<String, Int>,
    /** Set by the archive's index for frequency dictionaries, null for every other kind. */
    val frequencyMode: String? = null,
    /** The `term_meta` modes the archive imported, such as `freq` or `pitch`. */
    val termMetaModes: Set<String> = emptySet(),
)

/** Dictionary-level operations: listing, enabling, reordering, and removal. */
class DictionaryStore(private val database: SqliteDatabase) {
    fun list(): List<DictionaryRecord> {
        val modes = termMetaModes()
        return database.query(
            """
            SELECT id, title, revision, formatVersion, sequenced, enabled, priority, alias, importDate,
                   importSuccess, prefixWildcardsSupported, countsJson, frequencyMode
            FROM dictionaries
            ORDER BY priority ASC, title ASC
            """,
        ).map { row ->
            DictionaryRecord(
                id = row[0] as Long,
                title = row[1] as String,
                revision = row[2] as String,
                formatVersion = (row[3] as Number).toInt(),
                sequenced = (row[4] as Number).toInt() != 0,
                enabled = (row[5] as Number).toInt() != 0,
                priority = (row[6] as Number).toInt(),
                alias = row[7] as String?,
                importDate = row[8] as Long,
                importSuccess = (row[9] as Number).toInt() != 0,
                prefixWildcardsSupported = (row[10] as Number).toInt() != 0,
                counts = parseCounts(row[11] as String?),
                frequencyMode = row[12] as String?,
                termMetaModes = modes[row[0] as Long].orEmpty(),
            )
        }
    }

    /**
     * The modes of every dictionary. Each pair is one probe of the (dictionaryId, mode)
     * index, so a list refresh does not scan the million rows a frequency dictionary has.
     */
    private fun termMetaModes(): Map<Long, Set<String>> {
        val modes = HashMap<Long, MutableSet<String>>()
        val known = TERM_META_MODES.joinToString(" UNION ALL ") { "SELECT '$it' AS mode" }
        val rows = database.query(
            """
            SELECT d.id, m.mode FROM dictionaries d, ($known) m
            WHERE EXISTS (SELECT 1 FROM term_meta t WHERE t.dictionaryId = d.id AND t.mode = m.mode)
            """,
        )
        for (row in rows) {
            modes.getOrPut((row[0] as Number).toLong()) { HashSet() }.add(row[1] as String)
        }
        return modes
    }

    fun findById(id: Long): DictionaryRecord? = list().firstOrNull { it.id == id }

    fun findByTitle(title: String): DictionaryRecord? = list().firstOrNull { it.title == title }

    fun setEnabled(id: Long, enabled: Boolean) {
        database.execute(
            "UPDATE dictionaries SET enabled = ? WHERE id = ?",
            listOf(if (enabled) 1 else 0, id),
        )
    }

    fun setPriority(id: Long, priority: Int) {
        database.execute("UPDATE dictionaries SET priority = ? WHERE id = ?", listOf(priority, id))
    }

    fun setAlias(id: Long, alias: String?) {
        database.execute("UPDATE dictionaries SET alias = ? WHERE id = ?", listOf(alias, id))
    }

    /** Swaps this dictionary with its neighbour in the current order. */
    fun move(id: Long, delta: Int): Boolean {
        val records = list()
        val index = records.indexOfFirst { it.id == id }
        if (index < 0) return false
        val targetIndex = index + delta
        if (targetIndex !in records.indices) return false
        val current = records[index]
        val target = records[targetIndex]
        database.transaction {
            setPriority(current.id, target.priority)
            setPriority(target.id, current.priority)
        }
        return true
    }

    fun styles(id: Long): String? {
        val rows = database.query("SELECT styles FROM dictionaries WHERE id = ?", listOf(id))
        return rows.firstOrNull()?.firstOrNull() as String?
    }

    fun tags(dictionaryId: Long? = null): List<TagRecord> {
        val rows = if (dictionaryId == null) {
            database.query(
                "SELECT dictionaryId, name, category, sortOrder, notes, score FROM tags ORDER BY dictionaryId, sortOrder, name",
            )
        } else {
            database.query(
                "SELECT dictionaryId, name, category, sortOrder, notes, score FROM tags WHERE dictionaryId = ? ORDER BY sortOrder, name",
                listOf(dictionaryId),
            )
        }
        return rows.map { row ->
            TagRecord(
                dictionaryId = (row[0] as Number).toLong(),
                name = row[1] as String,
                category = row[2] as String,
                sortOrder = (row[3] as Number).toInt(),
                notes = row[4] as String,
                score = (row[5] as Number).toDouble(),
            )
        }
    }

    /**
     * Returns the term metadata of enabled dictionaries for the expressions, in one query
     * per 400 keys, in dictionary priority order, so the first value per expression is
     * the one the reader ranked highest.
     */
    fun termMeta(expressions: Collection<String>): List<TermMetaRecord> {
        if (expressions.isEmpty()) return emptyList()
        val seen = LinkedHashSet(expressions)
        val result = ArrayList<TermMetaRecord>()
        for (chunk in seen.chunked(400)) {
            val placeholders = chunk.joinToString(", ") { "?" }
            val rows = database.query(
                """
                SELECT m.dictionaryId, m.expression, m.mode, m.data, m.frequency, m.reading
                FROM term_meta m
                JOIN dictionaries d ON d.id = m.dictionaryId
                WHERE d.enabled = 1 AND m.expression IN ($placeholders)
                ORDER BY d.priority, m.id
                """,
                chunk,
            )
            rows.mapTo(result) { row ->
                val mode = row[2] as String
                val data = row[3] as String
                TermMetaRecord(
                    dictionaryId = (row[0] as Number).toLong(),
                    expression = row[1] as String,
                    mode = mode,
                    data = data,
                    frequency = when {
                        mode != "freq" -> null
                        row[4] != null -> TermFrequency((row[4] as Number).toDouble(), row[5] as String?)
                        // A row that [MetadataBackfill] has not reached yet.
                        else -> TermFrequency.parse(data)
                    },
                )
            }
        }
        return result
    }

    /**
     * Expressions of rank [from] and up, most common first, [limit] of them after [offset], from the
     * reader's first frequency dictionary that ranks words. One that counts occurrences puts its
     * rarest words at the low end, so it is passed over.
     *
     * JPDB and Jiten give a kanji spelling the rank of its kana spelling too, marked ㋕, so する
     * would bring 為る along with it. Those rows do not count for the kanji.
     */
    fun mostCommon(limit: Int, offset: Int, from: Double = 0.0): List<String> = database.query(
        """
        SELECT expression FROM term_meta
        WHERE frequency IS NOT NULL AND frequency >= ? AND (reading IS NULL OR data NOT LIKE '%㋕%')
            AND dictionaryId = (
            SELECT d.id FROM dictionaries d
            WHERE d.enabled = 1 AND COALESCE(d.frequencyMode, '') != 'occurrence-based'
                AND EXISTS (SELECT 1 FROM term_meta m WHERE m.dictionaryId = d.id AND m.frequency IS NOT NULL)
            ORDER BY d.priority LIMIT 1
        )
        ORDER BY frequency LIMIT ? OFFSET ?
        """,
        listOf(from, limit, offset),
    ).map { it[0] as String }

    fun media(dictionaryId: Long, path: String): MediaRecord? {
        val rows = database.query(
            "SELECT dictionaryId, path, mediaType, width, height, data FROM media WHERE dictionaryId = ? AND path = ? LIMIT 1",
            listOf(dictionaryId, path),
        )
        val row = rows.firstOrNull() ?: return null
        return MediaRecord(
            dictionaryId = (row[0] as Number).toLong(),
            path = row[1] as String,
            mediaType = row[2] as String,
            width = (row[3] as Number?)?.toInt(),
            height = (row[4] as Number?)?.toInt(),
            data = row[5] as ByteArray,
        )
    }

    /** Deletes a dictionary and every row it owns, including its FTS rows. */
    fun delete(id: Long) {
        database.transaction {
            database.execute(
                "DELETE FROM terms_fts WHERE rowid IN (SELECT id FROM terms WHERE dictionaryId = ?)",
                listOf(id),
            )
            database.execute(
                "DELETE FROM kanji_fts WHERE rowid IN (SELECT id FROM kanji WHERE dictionaryId = ?)",
                listOf(id),
            )
            database.execute("DELETE FROM glossary_blocks WHERE dictionaryId = ?", listOf(id))
            database.execute("DELETE FROM terms WHERE dictionaryId = ?", listOf(id))
            database.execute("DELETE FROM kanji WHERE dictionaryId = ?", listOf(id))
            database.execute("DELETE FROM term_meta WHERE dictionaryId = ?", listOf(id))
            database.execute("DELETE FROM kanji_meta WHERE dictionaryId = ?", listOf(id))
            database.execute("DELETE FROM tags WHERE dictionaryId = ?", listOf(id))
            database.execute("DELETE FROM media WHERE dictionaryId = ?", listOf(id))
            database.execute("DELETE FROM dictionaries WHERE id = ?", listOf(id))
        }
    }

    fun removeByTitle(title: String): Boolean {
        val record = findByTitle(title) ?: return false
        delete(record.id)
        return true
    }

    private companion object {
        /** The `term_meta` modes Yomitan defines. */
        val TERM_META_MODES = listOf("freq", "pitch", "ipa")
    }

    private fun parseCounts(value: String?): Map<String, Int> {
        if (value.isNullOrBlank()) return emptyMap()
        val objectValue = Json.parseToJsonElement(value) as? JsonObject ?: return emptyMap()
        return objectValue.mapNotNull { (key, valueElement) ->
            val count = (valueElement as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
            if (count == null) null else key to count
        }.toMap()
    }
}
