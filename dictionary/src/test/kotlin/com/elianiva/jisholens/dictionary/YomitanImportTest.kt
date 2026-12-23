package com.elianiva.jisholens.dictionary

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class YomitanImportTest {
    @Test
    fun `reindex rebuilds the search index from stored glossaries`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { YomitanImporter(database).import(it) }
            val id = DictionaryStore(database).list().single().id
            fun indexed() = database.query("SELECT rowid, expression, reading, gloss FROM terms_fts ORDER BY rowid")
            val before = indexed()
            database.execute("DELETE FROM terms_fts")
            assertEquals(5, FtsReindexer(database).reindex(id))
            assertEquals(before, indexed())
        }
    }

    @Test
    fun `compaction rewrites a version 1 block and keeps every glossary`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { YomitanImporter(database).import(it) }
            fun glossaries() = DictionaryLookup(database).let { lookup ->
                database.query("SELECT expression FROM terms ORDER BY id").map { row ->
                    lookup.lookup(row[0] as String).first { it.expression == row[0] }.glossary
                }
            }
            val before = glossaries()

            // Rebuild the version 1 layout: every glossary in one block, past 300 KiB of padding.
            val dictionaryId = DictionaryStore(database).list().single().id
            val old = database.query("SELECT id, glossaryBlock, glossaryOffset, glossaryLength FROM terms")
            val inflated = database.query("SELECT id, data FROM glossary_blocks")
                .associate { (it[0] as Long) to JsonCompression.inflate(it[1] as ByteArray) }
            val legacy = java.io.ByteArrayOutputStream()
            legacy.write(ByteArray(300 * 1024) { ' '.code.toByte() })
            val moved = old.map { row ->
                val data = inflated.getValue(row[1] as Long)
                val offset = legacy.size()
                legacy.write(data, (row[2] as Number).toInt(), (row[3] as Number).toInt())
                listOf(offset, (row[3] as Number).toInt(), row[0])
            }
            database.execute("DELETE FROM glossary_blocks")
            val bytes = legacy.toByteArray()
            val compressed = JsonCompression.Compressor().use { it.compress(bytes, 0, bytes.size) }
            database.execute(
                "INSERT INTO glossary_blocks (id, dictionaryId, data) VALUES (1, ?, ?)",
                listOf(dictionaryId, compressed),
            )
            for (args in moved) {
                database.execute("UPDATE terms SET glossaryBlock = 1, glossaryOffset = ?, glossaryLength = ? WHERE id = ?", args)
            }
            database.execute("PRAGMA user_version = 1")
            assertEquals(before, glossaries())

            val compactor = GlossaryCompactor(database)
            assertTrue(compactor.needed())
            while (compactor.step()) Unit
            assertTrue(!compactor.needed())
            assertTrue(database.query("SELECT id FROM glossary_blocks WHERE id = 1").isEmpty())
            val largest = database.query("SELECT MAX(glossaryOffset + glossaryLength) FROM terms").single().single()
            assertTrue((largest as Number).toInt() <= GlossaryBlockWriter.BLOCK_SIZE)
            assertEquals(before, glossaries())
        }
    }

    @Test
    fun `backfill fills a version 2 database to match a fresh import`() {
        Fixtures.database().use { database ->
            val files = mapOf(
                "index.json" to """{"title":"Jitendex","format":3}""".toByteArray(),
                "term_bank_1.json" to """
                    [
                      ["開催","かいさい","","",0,[{"type":"structured-content","content":[
                        {"tag":"span","data":{"class":"tag","code":"n","content":"part-of-speech-info"},"content":"noun"},
                        {"tag":"span","data":{"content":"part-of-speech-info","code":"vs"},"content":"suru"},
                        {"tag":"span","data":{"content":"misc-info","code":"uk"},"content":"kana"},
                        "holding (a meeting)"]}],1,""],
                      ["食べる","たべる","v1","v1",0,["to eat"],2,""]
                    ]
                """.trimIndent().toByteArray(),
                "term_meta_bank_1.json" to """
                    [
                      ["開催","freq",{"reading":"かいさい","frequency":{"value":12,"displayValue":"12㋕"}}],
                      ["開催","pitch",{"reading":"かいさい","pitches":[{"position":0}]}],
                      ["食べる","freq","three"]
                    ]
                """.trimIndent().toByteArray(),
            )
            Fixtures.archive(files).use { YomitanImporter(database).import(it) }
            fun terms(): Map<String, Set<String>?> = database.query("SELECT expression, glossaryPartsOfSpeech FROM terms ORDER BY id")
                .associate { it[0] as String to (it[1] as String?)?.split(' ')?.toSet() }
            fun meta() = database.query("SELECT expression, mode, frequency, reading FROM term_meta ORDER BY id")
            val imported = terms()
            assertEquals(mapOf("開催" to setOf("n", "vs"), "食べる" to setOf("")), imported)
            assertEquals(
                listOf<List<Any?>>(
                    listOf("開催", "freq", 12.0, "かいさい"),
                    listOf("開催", "pitch", null, null),
                    listOf("食べる", "freq", null, null),
                ),
                meta(),
            )
            val importedMeta = meta()

            // Rebuild the version 2 layout, which had none of the three columns.
            database.execute("ALTER TABLE terms DROP COLUMN glossaryPartsOfSpeech")
            database.execute("DROP INDEX index_term_meta_frequency")
            database.execute("ALTER TABLE term_meta DROP COLUMN frequency")
            database.execute("ALTER TABLE term_meta DROP COLUMN reading")
            database.execute("PRAGMA user_version = 2")
            DictionarySchema.ensure(database)
            assertEquals(mapOf<String, Set<String>?>("開催" to null, "食べる" to null), terms())

            // Before the backfill, lookups read the JSON as they did on version 2.
            fun check() {
                assertTrue(DictionaryLookup(database).lookup("開催される").any { it.expression == "開催" })
                val frequency = DictionaryStore(database).termMeta(listOf("開催")).single { it.mode == "freq" }.frequency
                assertEquals(TermFrequency(12.0, "かいさい"), frequency)
            }
            check()

            val backfill = MetadataBackfill(database)
            assertTrue(backfill.needed())
            while (backfill.step()) Unit
            assertTrue(!MetadataBackfill(database).needed())
            assertEquals(imported, terms())
            assertEquals(importedMeta, meta())
            check()
        }
    }

    @Test
    fun `imports every bank`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { archive ->
                val summary = YomitanImporter(database).import(archive)
                assertEquals(
                    mapOf(
                        "tags" to 3,
                        "terms" to 5,
                        "termMeta" to 4,
                        "kanji" to 1,
                        "kanjiMeta" to 1,
                        "media" to 2,
                    ),
                    summary.counts,
                )
            }

            val dictionary = DictionaryStore(database).list().single()
            assertEquals("Test Dictionary", dictionary.title)
            assertEquals(3, dictionary.formatVersion)
            assertTrue(dictionary.sequenced)
            assertTrue(dictionary.enabled)
            assertEquals(5, dictionary.counts["terms"])

            val styles = database.query("SELECT styles FROM dictionaries").first().first()
            assertEquals("li { color: red; }", styles)

            val media = database.query("SELECT path, mediaType, width, height FROM media")
                .associateBy({ it[0] as String }, { Triple(it[1] as String, it[2], it[3]) })
            assertEquals("image/png", media.getValue("media/1.png").first)
            assertEquals(2L, media.getValue("media/1.png").second)
            assertEquals(3L, media.getValue("media/1.png").third)
            assertEquals("image/svg+xml", media.getValue("media/logo.svg").first)
            assertNull(media.getValue("media/logo.svg").second)
        }
    }

    @Test
    fun `stores term metadata as json`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { archive ->
                YomitanImporter(database).import(archive)
            }
            val rows = database.query("SELECT expression, mode, data FROM term_meta ORDER BY id")
            assertEquals(listOf("食べる", "食べ", "飲む", "食べる"), rows.map { it[0] })
            assertEquals("100", rows[0][2])
            assertEquals("""{"value":5,"displayValue":"five"}""", rows[1][2])
            assertEquals("\"three\"", rows[2][2])
        }
    }

    @Test
    fun `looks up exact words`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { archive -> YomitanImporter(database).import(archive) }
            val lookup = DictionaryLookup(database)

            val verb = lookup.lookup("食べる").single()
            assertEquals("たべる", verb.reading)
            assertEquals("v1 vt", verb.definitionTags)
            assertEquals("common", verb.termTags)
            assertEquals("v1", verb.rules)
            assertEquals(10.0, verb.score)
            assertEquals(100L, verb.sequence)
            assertEquals("to eat to consume", verb.glossaryText)

            assertEquals("テスト", lookup.lookup("テスト").single().expression)
            assertTrue(lookup.lookup("タベル").any { it.expression == "食べる" })
            assertTrue(lookup.lookup("知らない言葉").isEmpty())
        }
    }

    @Test
    fun `finishes an empty reading with the expression`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { archive -> YomitanImporter(database).import(archive) }
            val term = DictionaryLookup(database).lookup("テスト").single()
            assertEquals("テスト", term.reading)
            assertNull(term.sequence)
        }
    }

    @Test
    fun `searches japanese and english with fts`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { archive -> YomitanImporter(database).import(archive) }
            val lookup = DictionaryLookup(database)

            assertTrue(lookup.search("食べる").any { it.expression == "食べる" })
            assertTrue(lookup.search("たべ").any { it.expression == "食べる" })
            assertTrue(lookup.search("たべ").any { it.expression == "食べ" })
            assertTrue(lookup.search("eat").any { it.expression == "食べる" })
            assertTrue(lookup.search("Tシャツ").any { it.expression == "Ｔシャツ" })
            assertTrue(lookup.search("drink").any { it.expression == "飲む" })
            assertEquals("食べる", lookup.search("taberu").first().expression)
            assertEquals("食べる", lookup.search("tabemashita").first().expression)
        }
    }

    @Test
    fun `looks up kanji with meanings and stats`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { archive -> YomitanImporter(database).import(archive) }
            val lookup = DictionaryLookup(database)

            val kanji = lookup.kanji("食").single()
            assertEquals("ショク,ジキ", kanji.onyomi)
            assertEquals("く.う,た.べる", kanji.kunyomi)
            assertEquals("eat; food", kanji.meaningsText)
            assertEquals(9, (kanji.stats["strokes"] as JsonPrimitive).intOrNull)

            assertTrue(lookup.searchKanji("food").any { it.character == "食" })
        }
    }

    @Test
    fun `finds terms that contain a kanji`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { archive -> YomitanImporter(database).import(archive) }
            val lookup = DictionaryLookup(database)

            val expressions = lookup.termsContaining("食").map { it.expression }
            assertEquals(listOf("食べる", "食べ"), expressions)
            assertTrue(lookup.termsContaining("走").isEmpty())
        }
    }

    @Test
    fun `imports the old format one layout`() {
        Fixtures.database().use { database ->
            Fixtures.archive(legacyFiles()).use { archive ->
                val summary = YomitanImporter(database).import(archive)
                assertEquals(1, summary.counts["terms"])
                assertEquals(1, summary.counts["kanji"])
            }
            val lookup = DictionaryLookup(database)
            val term = lookup.lookup("走る").single()
            assertEquals("to run; to dash", term.glossaryText)
            assertEquals("走", lookup.kanji("走").single().character)
            assertEquals("to run; extra meaning", lookup.kanji("走").single().meaningsText)
        }
    }

    @Test
    fun `falls back to tag metadata from the index`() {
        Fixtures.database().use { database ->
            Fixtures.archive(tagMetaFiles()).use { archive -> YomitanImporter(database).import(archive) }
            val tags = database.query("SELECT name, category, sortOrder, notes FROM tags ORDER BY name")
            assertEquals(2, tags.size)
            assertEquals(listOf("n", "v5"), tags.map { it[0] })
            assertEquals("noun", tags[0][3])
        }
    }

    @Test
    fun `re-importing a dictionary replaces it`() {
        Fixtures.database().use { database ->
            repeat(2) {
                Fixtures.archive(version3Files()).use { archive -> YomitanImporter(database).import(archive) }
            }
            assertEquals(1, DictionaryStore(database).list().size)
            assertEquals(5, count(database, "terms"))
            assertEquals(5, count(database, "terms_fts"))
            assertEquals(1, count(database, "kanji"))
            assertEquals(1, count(database, "kanji_fts"))
        }
    }

    @Test
    fun `deleting a dictionary removes its rows`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { archive -> YomitanImporter(database).import(archive) }
            val store = DictionaryStore(database)
            val dictionary = store.list().single()

            store.delete(dictionary.id)

            assertTrue(store.list().isEmpty())
            for (table in listOf("terms", "terms_fts", "glossary_blocks", "term_meta", "kanji", "kanji_fts", "kanji_meta", "tags", "media")) {
                assertEquals(0, count(database, table), "$table should be empty")
            }
        }
    }

    @Test
    fun `a disabled dictionary is not searched`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { archive -> YomitanImporter(database).import(archive) }
            val store = DictionaryStore(database)
            val dictionary = store.list().single()

            store.setEnabled(dictionary.id, false)
            assertTrue(DictionaryLookup(database).lookup("食べる").isEmpty())
            assertTrue(DictionaryLookup(database).lookup("食べさせられた").isEmpty())
            assertTrue(DictionaryLookup(database).search("eat").isEmpty())

            store.setEnabled(dictionary.id, true)
            assertEquals(1, DictionaryLookup(database).lookup("食べる").size)
        }
    }

    @Test
    fun `orders banks by their numeric suffix`() {
        Fixtures.archive(
            mapOf(
                "index.json" to """{"title":"Ordered","format":3}""".toByteArray(),
                "term_bank_10.json" to "[]".toByteArray(),
                "term_bank_2.json" to "[]".toByteArray(),
                "term_bank_1.json" to "[]".toByteArray(),
            ),
        ).use { archive ->
            assertEquals(
                listOf("term_bank_1.json", "term_bank_2.json", "term_bank_10.json"),
                archive.bankNames("term_bank_"),
            )
        }
    }

    @Test
    fun `reports a missing index`() {
        Fixtures.archive(mapOf("term_bank_1.json" to "[]".toByteArray())).use { archive ->
            val error = runCatching { archive.readIndex() }.exceptionOrNull()
            assertNotNull(error)
            assertTrue(error is YomitanFormatException)
        }
    }

    @Test
    fun `exposes tags term metadata media and styles`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { archive -> YomitanImporter(database).import(archive) }
            val store = DictionaryStore(database)
            val dictionary = store.list().single()

            val tags = store.tags(dictionary.id).associateBy { it.name }
            assertEquals(3, tags.size)
            assertEquals("noun", tags.getValue("n").notes)
            assertEquals("partOfSpeech", tags.getValue("v1").category)

            val metadata = store.termMeta(listOf("食べる", "飲む")).associateBy { "${it.expression}:${it.mode}" }
            assertEquals("100", metadata.getValue("食べる:freq").data)
            assertEquals("\"three\"", metadata.getValue("飲む:freq").data)
            assertEquals(TermFrequency(100.0, null), metadata.getValue("食べる:freq").frequency)
            assertNull(metadata.getValue("飲む:freq").frequency)

            val media = store.media(dictionary.id, "media/1.png")
            assertNotNull(media)
            assertEquals("image/png", media.mediaType)
            assertEquals(2, media.width)
            assertEquals(3, media.height)
            assertEquals(24, media.data.size)
            assertEquals("li { color: red; }", store.styles(dictionary.id))
        }
    }

    @Test
    fun `term metadata follows dictionary order and skips disabled dictionaries`() {
        Fixtures.database().use { database ->
            fun frequencyFiles(title: String, value: Int) = mapOf(
                "index.json" to """{"title":"$title","format":3}""".toByteArray(),
                "term_meta_bank_1.json" to """[["食べる","freq",$value]]""".toByteArray(),
            )
            Fixtures.archive(version3Files()).use { YomitanImporter(database).import(it) }
            Fixtures.archive(frequencyFiles("Freq A", 7)).use { YomitanImporter(database).import(it) }
            Fixtures.archive(frequencyFiles("Freq B", 9)).use { YomitanImporter(database).import(it) }
            val store = DictionaryStore(database)
            fun first() = store.termMeta(listOf("食べる")).first { it.mode == "freq" }.data
            val b = store.findByTitle("Freq B")!!
            assertEquals(setOf("freq"), b.termMetaModes)
            assertEquals(setOf("freq", "pitch"), store.findByTitle("Test Dictionary")!!.termMetaModes)

            // Test Dictionary leads, then A, then B.
            assertEquals("100", first())
            store.move(b.id, -1)
            store.move(b.id, -1)
            assertEquals("9", first())
            store.setEnabled(b.id, false)
            assertEquals("100", first())
            assertTrue(store.termMeta(listOf("食べる")).none { it.dictionaryId == b.id })
        }
    }

    @Test
    fun `common words come from the first ranking dictionary, without a kanji at its kana's rank`() {
        Fixtures.database().use { database ->
            fun import(title: String, mode: String, rows: String) = Fixtures.archive(
                mapOf(
                    "index.json" to """{"title":"$title","format":3,"frequencyMode":"$mode"}""".toByteArray(),
                    "term_meta_bank_1.json" to rows.toByteArray(),
                ),
            ).use { YomitanImporter(database).import(it) }
            // Counts, so its low end is its rarest words.
            import("Counts", "occurrence-based", """[["稀","freq",1]]""")
            import(
                "Ranks",
                "rank-based",
                """
                [["思う","freq",{"reading":"おもう","frequency":{"value":40,"displayValue":"40"}}],
                 ["為る","freq",{"reading":"する","frequency":{"value":11,"displayValue":"11㋕"}}],
                 ["する","freq",{"value":11,"displayValue":"11㋕"}],
                 ["言う","freq",{"reading":"いう","frequency":{"value":22,"displayValue":"22"}}]]
                """.trimIndent(),
            )
            val store = DictionaryStore(database)
            assertEquals(listOf("する", "言う", "思う"), store.mostCommon(limit = 10, offset = 0))
            assertEquals(listOf("言う", "思う"), store.mostCommon(limit = 10, offset = 0, from = 12.0))
            assertEquals(listOf("言う"), store.mostCommon(limit = 1, offset = 1))
        }
    }

    @Test
    fun `cancels an import and rolls back`() {
        Fixtures.database().use { database ->
            var progressCalls = 0
            val importer = YomitanImporter(
                database = database,
                onProgress = { progressCalls++ },
                shouldContinue = { progressCalls < 2 },
            )
            Fixtures.archive(version3Files()).use { archive ->
                val error = runCatching { importer.import(archive) }.exceptionOrNull()
                assertTrue(error is ImportCancelledException)
            }
            assertTrue(DictionaryStore(database).list().isEmpty())
            val terms = database.query("SELECT COUNT(*) FROM terms").first().first() as Number
            assertEquals(0, terms.toInt())
        }
    }

    @Test
    fun `terms keep their own glossary and bank order across banks, batches, and blocks`() {
        Fixtures.database().use { database ->
            // Rows already in the database, so ids and blocks do not start at 1.
            Fixtures.archive(version3Files()).use { YomitanImporter(database).import(it) }
            // Banks of different lengths, and glossaries long enough that a bank fills several blocks.
            val banks = (1..12).associateWith { bank -> List(bank % 5 + 1) { row -> "語${'ア' + bank}${'ア' + row}" } }
            val files = mapOf("index.json" to """{"title":"Large","format":3}""".toByteArray()) +
                banks.map { (bank, words) ->
                    val rows = words.map { """["$it","","","",0,["$it ${"x".repeat(30_000)}"],0,""]""" }
                    "term_bank_$bank.json" to rows.joinToString(",", "[", "]").toByteArray()
                }
            val words = banks.values.flatten()

            val summary = Fixtures.archive(files).use { YomitanImporter(database, batchSize = 2).import(it) }

            assertEquals(words.size, summary.counts["terms"])
            val stored = database.query("SELECT expression FROM terms WHERE dictionaryId = ? ORDER BY id", listOf(summary.dictionaryId))
            assertEquals(words, stored.map { it.single() })
            val lookup = DictionaryLookup(database)
            for (word in words) {
                val glossary = lookup.lookup(word).single { it.expression == word }.glossaryText
                assertEquals(word, glossary.substringBefore(' '))
                assertEquals(word, lookup.search(word).single().expression)
            }
        }
    }

    @Test
    fun `a broken term bank fails the import and leaves nothing behind`() {
        Fixtures.database().use { database ->
            val files = version3Files() + ("term_bank_3.json" to "{}".toByteArray())
            val error = Fixtures.archive(files).use { runCatching { YomitanImporter(database).import(it) }.exceptionOrNull() }
            assertTrue(error is YomitanFormatException, "$error")
            assertEquals(0, count(database, "dictionaries"))
            assertEquals(0, count(database, "terms"))
        }
    }

    @Test
    fun `a scan without glossaries finds the same words, and a tap after it still reads them`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { archive -> YomitanImporter(database).import(archive) }
            val lookup = DictionaryLookup(database)
            val text = "食べさせられた人と飲む"

            val bare = lookup.scan(text, glossaries = false)
            assertTrue(bare.flatMap { it.results }.all { it.glossary.isEmpty() })
            assertEquals("to drink", lookup.scanAt(text, text.length - 1).first().results.first().glossaryText)
            val full = lookup.scan(text)
            assertEquals(full.map { it.surface to it.results.map { r -> r.termId } }, bare.map { it.surface to it.results.map { r -> r.termId } })
            assertTrue(full.flatMap { it.results }.none { it.glossary.isEmpty() })
        }
    }

    @Test
    fun `scans a line with exact and deinflected words`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { archive -> YomitanImporter(database).import(archive) }
            val lookup = DictionaryLookup(database)

            val matches = lookup.scan("食べる人と飲む")
            assertEquals(listOf("食べる", "飲む"), matches.map { it.surface })
            assertEquals("食べる", matches.first().results.first().expression)

            val conjugated = lookup.scan("食べさせられた")
            assertEquals(listOf("食べさせられた"), conjugated.map { it.surface })
            assertEquals("食べる", conjugated.first().results.first().expression)
        }
    }

    @Test
    fun `collects every word that starts at a tap`() {
        Fixtures.database().use { database ->
            Fixtures.archive(version3Files()).use { archive -> YomitanImporter(database).import(archive) }
            val lookup = DictionaryLookup(database)

            val tapped = lookup.scanAt("食べる人と飲む", 0)
            assertEquals(listOf("食べる", "食べ"), tapped.map { it.surface })
            assertEquals(0, tapped.first().start)
            assertEquals(3, tapped.first().end)

            val later = lookup.scanAt("食べる人と飲む", 5)
            assertEquals(listOf("飲む"), later.map { it.surface })
            assertEquals(5, later.single().start)
            assertEquals(7, later.single().end)

            // The whole conjugated phrase leads, because that is the word the
            // reader tapped; the shorter headword stays as an alternative.
            val conjugated = lookup.scanAt("食べさせられた", 0)
            assertEquals(listOf("食べさせられた", "食べ"), conjugated.map { it.surface })
            val verb = conjugated.first().results.single()
            assertEquals("食べる", verb.expression)
            assertEquals("食べさせられた", verb.deinflection?.originalText)
            assertTrue(verb.deinflection!!.reasons.isNotEmpty())

            assertEquals(1, lookup.scanAt("食べる", 0, limit = 1).size)
            assertTrue(lookup.scanAt("食べる", 3).isEmpty())
            assertTrue(lookup.scanAt("abc", 0).isEmpty())
            assertTrue(lookup.scanAt("", 0).isEmpty())
            assertTrue(lookup.scanAt("食べる", 0, maxLength = 0).isEmpty())
        }
    }

    private fun count(database: SqliteDatabase, table: String): Int =
        (database.query("SELECT COUNT(*) FROM $table").first().first() as Number).toInt()

    private fun version3Files(): Map<String, ByteArray> = mapOf(
        "index.json" to """
            {"title":"Test Dictionary","format":3,"revision":"2026.01.01","sequenced":true,
             "prefixWildcardsSupported":true,"author":"Tester","sourceLanguage":"ja","targetLanguage":"en"}
        """.trimIndent().toByteArray(),
        "term_bank_1.json" to """
            [
              ["食べる","たべる","v1 vt","v1",10,[{"type":"structured-content","content":{"tag":"ul","content":[
                {"tag":"li","content":["to eat","to consume"]}]}}],100,"common"],
              ["食べ","たべ","n","",5,["eating","to live on"],100,""],
              ["Ｔシャツ","ティーシャツ","n","",3,["T-shirt"],200,""],
              ["テスト","","n","",1,["test"],null,""]
            ]
        """.trimIndent().toByteArray(),
        "term_bank_2.json" to """[["飲む","のむ","v5m","v5m",2,["to drink"],300,""]]""".toByteArray(),
        "kanji_bank_1.json" to """
            [["食","ショク,ジキ","く.う,た.べる","",["eat","food"],{"strokes":9,"frequency":1}]]
        """.trimIndent().toByteArray(),
        "term_meta_bank_1.json" to """
            [
              ["食べる","freq",100],
              ["食べ","freq",{"value":5,"displayValue":"five"}],
              ["飲む","freq","three"],
              ["食べる","pitch",{"reading":"たべる","pitches":[{"position":1,"tags":[]}]}]
            ]
        """.trimIndent().toByteArray(),
        "kanji_meta_bank_1.json" to """[["食","freq",1]]""".toByteArray(),
        "tag_bank_1.json" to """
            [["n","partOfSpeech",1,"noun",0],["v1","partOfSpeech",2,"",0],["common","default",0,"",0]]
        """.trimIndent().toByteArray(),
        "styles.css" to "li { color: red; }".toByteArray(),
        "media/1.png" to Fixtures.png(2, 3),
        "media/logo.svg" to "<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>".toByteArray(),
    )

    private fun legacyFiles(): Map<String, ByteArray> = mapOf(
        "index.json" to """{"title":"Legacy Dictionary","format":1}""".toByteArray(),
        "term_bank_1.json" to """[["走る","はしる","v5r","v5r",1,"to run","to dash"]]""".toByteArray(),
        "kanji_bank_1.json" to """[["走","ソウ","はし.る","","to run","extra meaning"]]""".toByteArray(),
    )

    private fun tagMetaFiles(): Map<String, ByteArray> = mapOf(
        "index.json" to """
            {"title":"Meta Tags","format":3,"tagMeta":{
                "n":{"category":"partOfSpeech","order":1,"notes":"noun","score":0.5},
                "v5":{"category":"partOfSpeech"}
            }}
        """.trimIndent().toByteArray(),
        "term_bank_1.json" to """[["走る","はしる","v5","v5",1,["to run"],1,""]]""".toByteArray(),
    )
}
