package com.elianiva.jisholens.core

import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DictionariesTest {
    @TempDir
    lateinit var directory: File

    private val model = File(System.getProperty("jisho.model"))

    private fun open() = Dictionaries(File(directory, "jisho.db"), model)

    private fun archive(title: String, vararg files: Pair<String, ByteArray>): File {
        val file = File(directory, "$title.zip")
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((name, data) in listOf("index.json" to """{"title":"$title","format":3,"revision":"1"}""".toByteArray()) + files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        return file
    }

    private fun terms(vararg rows: String) = "term_bank_1.json" to rows.joinToString(",", "[", "]").toByteArray()

    private val taberu = """["食べる","たべる","v1 vt","v1",10,["to eat"],1,"P"]"""

    @Test
    fun `an entry carries what a card shows`() = open().use { db ->
        assertEquals(mapOf("terms" to 1), db.import(archive("Test", terms(taberu))).counts.filterValues { it > 0 })
        val term = db.lookup("食べた").single()
        assertEquals(listOf(RubySegment("食", "た"), RubySegment("べ"), RubySegment("る")), term.ruby)
        assertEquals(listOf("v1", "vt", "P"), term.tags)
        assertEquals(listOf("to eat"), term.senses)
        assertEquals("食べた", term.deinflection)
        assertEquals(listOf("食べた", "食べる"), listOf(term.forms.first(), term.forms.last()))
    }

    @Test
    fun `ranges count UTF-16 units, also after a character that takes two`() = open().use { db ->
        db.import(archive("Test", terms(taberu)))
        val text = "😀𠮟、食べた。"
        val match = db.scan(text, glossaries = false).single()
        assertEquals("食べた", text.substring(match.start, match.end))
        assertEquals(listOf(RubySegment("食", "た"), RubySegment("べ"), RubySegment("た")), match.terms.single().surfaceRuby)
        assertTrue(match.terms.single().glossary.isEmpty())
        assertEquals(match.start, db.scanAt(text, match.start + 1).first().start)
    }

    @Test
    fun `a second connection answers while the first one imports, and sees the result after it`() = open().use { writer ->
        writer.import(archive("One", terms(taberu)))
        open().use { reader ->
            var during = 0
            writer.import(archive("Two", terms(taberu)), onProgress = { during += reader.lookup("食べる").size })
            assertTrue(during > 0)
            reader.invalidate()
            assertEquals(2, reader.lookup("食べる").size)
            writer.checkpoint()
            writer.delete(writer.list().first { it.title == "One" }.id)
            writer.compact()
            reader.invalidate()
            assertEquals(listOf("Two"), reader.lookup("食べる").map { it.dictionary })
        }
    }

    @Test
    fun `a cancelled import leaves the database as it was`() = open().use { db ->
        db.import(archive("Kept", terms(taberu)))
        var steps = 0
        assertFailsWith<ImportCancelledException> { db.import(archive("Dropped", terms(taberu)), shouldContinue = { ++steps < 2 }) }
        assertEquals(listOf("Kept"), db.list().map { it.title })
        assertEquals("Kept", db.lookup("食べる").single().dictionary)
    }

    @Test
    fun `a failure in the progress callback reaches the caller`() = open().use { db ->
        assertFailsWith<IllegalArgumentException> { db.import(archive("Test", terms(taberu)), onProgress = { throw IllegalArgumentException() }) }
        assertEquals(emptyList(), db.list())
    }

    @Test
    fun `media comes back as the same bytes`() = open().use { db ->
        val picture = ByteArray(300) { it.toByte() }
        db.import(archive("Test", terms(taberu), "img/a.png" to picture))
        val id = db.list().single().id
        assertContentEquals(picture, db.media(id, "img/a.png"))
        assertNull(db.media(id, "img/b.png"))
    }

    @Test
    fun `an archive that does not parse says why`() = open().use { db ->
        val file = File(directory, "broken.zip").apply { writeText("not a zip") }
        assertTrue(assertFailsWith<CoreException> { db.import(file) }.message!!.isNotBlank())
        assertEquals(emptyList(), db.list())
    }

    @Test
    fun `a closed connection refuses a call`() {
        val db = open()
        db.close()
        assertFailsWith<CoreException> { db.list() }
    }
}
