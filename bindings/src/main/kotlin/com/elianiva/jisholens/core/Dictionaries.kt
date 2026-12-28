package com.elianiva.jisholens.core

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * One connection to the dictionaries in [file], which the core creates when it does not exist.
 * Use a connection from one thread at a time. A second connection keeps answering while the
 * first one imports.
 *
 * [model] names the tokenizer model. [lookup], [scan], and [scanAt] need it.
 */
class Dictionaries(file: File, model: File? = null) : AutoCloseable {
    private var handle = body(Native.open(file.path.encodeToByteArray(), model?.path.orEmpty().encodeToByteArray())).decodeToString().toULong().toLong()

    /** Every dictionary, in the reader's order. */
    fun list(): List<DictionaryRecord> = ask(Request("dictionaries"))

    fun setEnabled(id: Long, enabled: Boolean) = run(Request("setEnabled", id = id, enabled = enabled))

    /** Swaps a dictionary with the one [delta] places away. False when there is none. */
    fun move(id: Long, delta: Int): Boolean = ask(Request("move", id = id, delta = delta))

    fun delete(id: Long) = run(Request("delete", id = id))

    /** Gives the space of deleted rows back to the phone. */
    fun compact() = run(Request("compact"))

    /** Moves what the last writes added from the write-ahead log into the database. */
    fun checkpoint() = run(Request("checkpoint"))

    /** Forgets cached rows. Call it after another connection changed the dictionaries. */
    fun invalidate() = run(Request("invalidate"))

    /**
     * Imports a Yomitan archive, all of it or nothing. One with the same title gives its place
     * to the new one. [shouldContinue] answers after each [onProgress].
     */
    fun import(archive: File, onProgress: (String) -> Unit = {}, shouldContinue: () -> Boolean = { true }): ImportSummary {
        val start = System.nanoTime()
        val answer = call(Request("import", id = System.currentTimeMillis(), path = archive.path)) { message ->
            onProgress(message.decodeToString())
            shouldContinue()
        }
        return json.decodeFromString<ImportSummary>(answer.decodeToString()).copy(durationMillis = (System.nanoTime() - start) / 1_000_000)
    }

    fun tags(): List<Tag> = ask(Request("tags"))

    /** The metadata of [expressions] in enabled dictionaries, in the reader's order. */
    fun termMeta(expressions: Collection<String>): List<TermMeta> = ask(Request("termMeta", texts = expressions.toList()))

    /** Words of rank [from] and up, most common first. Empty without a frequency dictionary. */
    fun mostCommon(limit: Int, offset: Int, from: Double): List<String> = ask(Request("mostCommon", limit = limit, offset = offset, from = from))

    fun media(dictionaryId: Long, path: String): ByteArray? = call(Request("media", id = dictionaryId, path = path)).takeIf { it.isNotEmpty() }

    /** The entries for a word. Text longer than any headword answers with the words inside it. */
    fun lookup(text: String, limit: Int = 32): List<Term> = ask(Request("lookup", text = text, limit = limit))

    /** The entries that mention [text] in any column, or that it conjugates. */
    fun search(text: String, limit: Int = 50): List<Term> = ask(Request("search", text = text, limit = limit))

    /** The entries whose expression contains [text]. */
    fun containing(text: String, limit: Int): List<Term> = ask(Request("containing", text = text, limit = limit))

    /** The words in [text]. Without [glossaries] the scan does far less work, and no term has one. */
    fun scan(text: String, glossaries: Boolean = true, limit: Int = 6): List<Match> =
        ask(Request("scan", text = text, limit = limit, glossary = glossaries))

    /** The words that a tap at [offset] could mean, best first. */
    fun scanAt(text: String, offset: Int, maxCharacters: Int = 12, limit: Int = 8): List<Match> =
        ask(Request("scanAt", text = text, offset = offset, chars = maxCharacters, limit = limit))

    fun kanji(character: String, limit: Int = 8): List<Kanji> = ask(Request("kanji", text = character, limit = limit))

    override fun close() {
        Native.close(handle)
        handle = 0
    }

    private inline fun <reified T> ask(request: Request): T = json.decodeFromString(call(request).decodeToString())

    private fun run(request: Request) {
        call(request)
    }

    private fun call(request: Request, progress: Progress? = null): ByteArray =
        body(Native.call(handle, json.encodeToString(request).encodeToByteArray(), progress))

    private companion object {
        val json = Json
    }
}
