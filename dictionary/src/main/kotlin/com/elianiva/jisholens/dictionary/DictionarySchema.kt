package com.elianiva.jisholens.dictionary

/**
 * The database layout. It mirrors Yomitan's object stores instead of inventing
 * a new dictionary model, so an imported archive keeps its tags, sequence
 * groups, metadata, and media.
 *
 * Three deliberate choices:
 *  - Glossary JSON lives in 64 KiB zlib-compressed blocks (`glossary_blocks`),
 *    and each term stores its block, offset, and length. Per-row compression
 *    added a stream header to every entry and compressed much worse. Version 1
 *    databases have 4 MiB blocks, which [GlossaryCompactor] rewrites.
 *  - The importer stores what a lookup would otherwise parse out of JSON: the
 *    glossary's part-of-speech codes on `terms`, and the rank and reading of
 *    each `freq` row on `term_meta`. Version 2 databases lack them, which
 *    [MetadataBackfill] fills in.
 *  - `terms_fts` and `kanji_fts` are FTS4 tables with `unicode61`, available in
 *    Android's bundled SQLite. FTS5 is not.
 *  - CJK text is indexed one character per token, so partial Japanese input can
 *    still match. See [FtsText].
 *
 * Indexes are created separately from tables: a bulk import drops them first
 * and rebuilds them once at the end, which is much faster than maintaining six
 * b-trees row by row.
 */
object DictionarySchema {
    /** 2: glossary blocks are 64 KiB. 3: parts of speech and frequencies are columns. */
    const val VERSION = 3

    val tableStatements: List<String> = listOf(
        """
        CREATE TABLE IF NOT EXISTS dictionaries (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            revision TEXT NOT NULL DEFAULT '',
            formatVersion INTEGER NOT NULL DEFAULT 1,
            sequenced INTEGER NOT NULL DEFAULT 0,
            enabled INTEGER NOT NULL DEFAULT 1,
            priority INTEGER NOT NULL DEFAULT 0,
            alias TEXT,
            importDate INTEGER NOT NULL,
            importSuccess INTEGER NOT NULL DEFAULT 1,
            prefixWildcardsSupported INTEGER NOT NULL DEFAULT 0,
            styles TEXT,
            frequencyMode TEXT,
            sourceLanguage TEXT,
            targetLanguage TEXT,
            author TEXT,
            url TEXT,
            description TEXT,
            attribution TEXT,
            isUpdatable INTEGER,
            indexUrl TEXT,
            downloadUrl TEXT,
            countsJson TEXT
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS terms (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            dictionaryId INTEGER NOT NULL,
            expression TEXT NOT NULL,
            reading TEXT NOT NULL,
            definitionTags TEXT NOT NULL DEFAULT '',
            rules TEXT NOT NULL DEFAULT '',
            score REAL NOT NULL DEFAULT 0,
            glossaryBlock INTEGER NOT NULL,
            glossaryOffset INTEGER NOT NULL,
            glossaryLength INTEGER NOT NULL,
            sequence INTEGER,
            termTags TEXT NOT NULL DEFAULT '',
            expressionReverse TEXT NOT NULL DEFAULT '',
            readingReverse TEXT NOT NULL DEFAULT '',
            glossaryPartsOfSpeech TEXT
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS glossary_blocks (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            dictionaryId INTEGER NOT NULL,
            data BLOB NOT NULL
        )
        """,
        """
        CREATE VIRTUAL TABLE IF NOT EXISTS terms_fts USING fts4(
            expression,
            reading,
            gloss,
            tokenize=unicode61
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS term_meta (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            dictionaryId INTEGER NOT NULL,
            expression TEXT NOT NULL,
            mode TEXT NOT NULL,
            data TEXT NOT NULL,
            frequency REAL,
            reading TEXT
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS kanji (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            dictionaryId INTEGER NOT NULL,
            character TEXT NOT NULL,
            onyomi TEXT NOT NULL DEFAULT '',
            kunyomi TEXT NOT NULL DEFAULT '',
            tags TEXT NOT NULL DEFAULT '',
            meanings TEXT NOT NULL DEFAULT '[]',
            stats TEXT NOT NULL DEFAULT '{}'
        )
        """,
        """
        CREATE VIRTUAL TABLE IF NOT EXISTS kanji_fts USING fts4(
            character,
            meanings,
            tokenize=unicode61
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS kanji_meta (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            dictionaryId INTEGER NOT NULL,
            character TEXT NOT NULL,
            mode TEXT NOT NULL,
            data TEXT NOT NULL
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS tags (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            dictionaryId INTEGER NOT NULL,
            name TEXT NOT NULL,
            category TEXT NOT NULL DEFAULT 'default',
            sortOrder INTEGER NOT NULL DEFAULT 0,
            notes TEXT NOT NULL DEFAULT '',
            score REAL NOT NULL DEFAULT 0
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS media (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            dictionaryId INTEGER NOT NULL,
            path TEXT NOT NULL,
            mediaType TEXT NOT NULL,
            width INTEGER,
            height INTEGER,
            data BLOB NOT NULL
        )
        """,
    )

    /** Every index serves a query or a delete by dictionary; none exists for a column nothing filters on. */
    val indexStatements: List<String> = listOf(
        "CREATE UNIQUE INDEX IF NOT EXISTS index_dictionaries_title ON dictionaries(title)",
        "CREATE INDEX IF NOT EXISTS index_dictionaries_priority ON dictionaries(priority)",
        "CREATE INDEX IF NOT EXISTS index_terms_dictionaryId ON terms(dictionaryId)",
        "CREATE INDEX IF NOT EXISTS index_terms_expression ON terms(expression)",
        "CREATE INDEX IF NOT EXISTS index_terms_reading ON terms(reading)",
        "CREATE INDEX IF NOT EXISTS index_glossary_blocks_dictionaryId ON glossary_blocks(dictionaryId)",
        // Answers both a delete by dictionary and whether a dictionary has a mode, without a scan.
        "CREATE INDEX IF NOT EXISTS index_term_meta_dictionaryId_mode ON term_meta(dictionaryId, mode)",
        "CREATE INDEX IF NOT EXISTS index_term_meta_expression ON term_meta(expression)",
        // Lists the most common words of a frequency dictionary without sorting all of it.
        "CREATE INDEX IF NOT EXISTS index_term_meta_frequency ON term_meta(dictionaryId, frequency) " +
            "WHERE frequency IS NOT NULL",
        "CREATE INDEX IF NOT EXISTS index_kanji_dictionaryId ON kanji(dictionaryId)",
        "CREATE INDEX IF NOT EXISTS index_kanji_character ON kanji(character)",
        "CREATE INDEX IF NOT EXISTS index_kanji_meta_dictionaryId ON kanji_meta(dictionaryId)",
        "CREATE INDEX IF NOT EXISTS index_tags_dictionaryId ON tags(dictionaryId)",
        "CREATE INDEX IF NOT EXISTS index_media_dictionaryId_path ON media(dictionaryId, path)",
    )

    /** Indexes that earlier versions created and nothing reads any more. */
    private val retiredIndexNames: List<String> = listOf(
        "index_terms_sequence",
        "index_term_meta_dictionaryId",
        "index_term_meta_mode",
        "index_kanji_meta_character",
        "index_tags_name",
        "index_media_dictionaryId",
        "index_media_path",
    )

    /**
     * Prefix wildcards need the reversed columns to be searchable by suffix.
     * Only dictionaries that declare support pay for these indexes.
     */
    val reverseIndexStatements: List<String> = listOf(
        "CREATE INDEX IF NOT EXISTS index_terms_expressionReverse ON terms(expressionReverse)",
        "CREATE INDEX IF NOT EXISTS index_terms_readingReverse ON terms(readingReverse)",
    )

    private fun name(statement: String) = statement.substringAfter("INDEX IF NOT EXISTS ").substringBefore(" ON ")

    private fun table(statement: String) = statement.substringAfter(" ON ").substringBefore("(")

    fun ensure(database: SqliteDatabase) {
        val existing = database.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'dictionaries'",
        )
        if (existing.isEmpty()) {
            create(database)
        } else {
            retiredIndexNames.forEach { database.execute("DROP INDEX IF EXISTS $it") }
            addedColumns.forEach { (table, column) ->
                val columns = database.query("PRAGMA table_info($table)").map { it[1] as String }
                if (column.substringBefore(' ') !in columns) database.execute("ALTER TABLE $table ADD COLUMN $column")
            }
            createIndexes(database)
        }
    }

    /**
     * Columns that version 3 added. They stay null on older rows until [MetadataBackfill]
     * fills them, and lookups parse the JSON for a null one, as before.
     */
    private val addedColumns: List<Pair<String, String>> = listOf(
        "terms" to "glossaryPartsOfSpeech TEXT",
        "term_meta" to "frequency REAL",
        "term_meta" to "reading TEXT",
    )

    fun create(database: SqliteDatabase) {
        database.transaction {
            tableStatements.forEach { database.execute(it) }
            database.execute("PRAGMA user_version = $VERSION")
            createIndexes(database)
        }
    }

    fun createIndexes(database: SqliteDatabase) {
        indexStatements.forEach { database.execute(it) }
    }

    /**
     * Drops the indexes on [tables] only, so a bulk load into them skips per-row index
     * upkeep while the indexes of every other table, such as the terms of a large
     * dictionary beside a small pitch import, stay as they are.
     */
    fun dropIndexes(database: SqliteDatabase, tables: Set<String>) {
        (indexStatements + reverseIndexStatements)
            .filter { table(it) in tables }
            .forEach { database.execute("DROP INDEX IF EXISTS ${name(it)}") }
    }

    fun createReverseIndexes(database: SqliteDatabase) {
        reverseIndexStatements.forEach { database.execute(it) }
    }
}
