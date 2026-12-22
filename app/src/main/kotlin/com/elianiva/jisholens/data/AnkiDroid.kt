package com.elianiva.jisholens.data

import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import com.elianiva.jisholens.domain.Entry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/** A deck cards can go to. */
data class AnkiDeck(val id: Long, val name: String)

/** AnkiDroid cannot open its collection, nearly always because the reader has not set it up yet. */
class AnkiNotReadyException(cause: Throwable?) : Exception("AnkiDroid cannot open its collection", cause)

/** Whether the app can write to AnkiDroid. */
enum class AnkiAccess { NotInstalled, NeedsPermission, Granted }

/**
 * Writes notes to AnkiDroid through its content provider.
 *
 * AnkiDroid publishes a client library for this, but it is LGPL-3.0 and this app is MIT, so
 * the few provider paths and columns it needs are written out here. The provider answers in
 * AnkiDroid's own process, which can take a second or two to start, so nothing here runs on
 * the main thread.
 */
class AnkiDroid(context: Context) {
    private val context = context.applicationContext
    private val resolver = this.context.contentResolver

    /** One write at a time, so two quick taps cannot both find the note missing and add it twice. */
    private val writing = Mutex()

    /** The note type last found, so a screen of cards does not ask for the whole list once each. */
    @Volatile
    private var known: NoteType? = null

    fun access(): AnkiAccess = when {
        context.packageManager.resolveContentProvider(AUTHORITY, 0) == null -> AnkiAccess.NotInstalled
        context.checkSelfPermission(PERMISSION) != PackageManager.PERMISSION_GRANTED -> AnkiAccess.NeedsPermission
        else -> AnkiAccess.Granted
    }

    /** The decks a card can go to, by name. Filtered decks only borrow cards, so they are left out. */
    suspend fun decks(): List<AnkiDeck> = withContext(Dispatchers.IO) {
        rows(DECKS, arrayOf("deck_id", "deck_name", "deck_dyn")) { cursor ->
            AnkiDeck(cursor.getLong(0), cursor.getString(1)).takeUnless { cursor.getString(2).toBoolean() }
        }.sortedBy { it.name.lowercase() }
    }

    /** True when a note this app made for [entry] is in the collection. */
    suspend fun contains(entry: Entry): Boolean = withContext(Dispatchers.IO) {
        val type = known ?: noteType() ?: return@withContext false
        contains(type, ankiText(entry.expression), ankiText(entry.reading))
    }

    /**
     * Adds [note] to the deck with id [deckId], or to a Jisho Lens deck when it is null or gone.
     * Returns false when the word was in the collection already. Throws when AnkiDroid refuses.
     */
    suspend fun add(note: AnkiNote, deckId: Long?): Boolean = withContext(Dispatchers.IO) {
        writing.withLock {
            val type = noteType() ?: createNoteType()
            if (contains(type, note.word, note.reading)) return@withLock false
            val values = ContentValues().apply {
                put("mid", type.id)
                put("flds", note.fields(type.fields).joinToString(SEPARATOR))
                put("tags", TAG)
            }
            // The deck on the path puts the cards there in the same step, so a failure cannot
            // leave a card behind in the wrong deck.
            val target = NOTES.buildUpon().appendQueryParameter("deckId", deck(deckId).toString()).build()
            check(resolver.bulkInsert(target, arrayOf(values)) == 1) { "AnkiDroid did not add the note" }
            true
        }
    }

    private suspend fun deck(id: Long?): Long {
        val decks = decks()
        if (id != null && decks.any { it.id == id }) return id
        return decks.firstOrNull { it.name == NAME }?.id
            ?: created(DECKS, ContentValues().apply { put("deck_name", NAME) })
    }

    private class NoteType(val id: Long, val fields: List<String>)

    private fun noteType(): NoteType? =
        rows(NOTE_TYPES, arrayOf("_id", "name", "field_names")) { cursor ->
            if (cursor.getString(1) == NAME) NoteType(cursor.getLong(0), cursor.getString(2).split(SEPARATOR)) else null
        }.firstOrNull().also { known = it }

    private fun createNoteType(): NoteType {
        val id = created(
            NOTE_TYPES,
            ContentValues().apply {
                put("name", NAME)
                put("field_names", AnkiNote.FIELDS.joinToString(SEPARATOR))
                put("num_cards", 1)
                put("css", AnkiCardTemplate.CSS)
            },
        )
        val template = NOTE_TYPES.buildUpon().appendPath("$id").appendPath("templates").appendPath("0").build()
        resolver.update(
            template,
            ContentValues().apply {
                put("card_template_name", "Word")
                put("question_format", AnkiCardTemplate.FRONT)
                put("answer_format", AnkiCardTemplate.BACK)
            },
            null,
            null,
        )
        return NoteType(id, AnkiNote.FIELDS)
    }

    private fun contains(type: NoteType, word: String, reading: String): Boolean {
        val readingAt = type.fields.indexOf("Reading")
        // Anki indexes notes by a checksum of their first field, which makes this instant in a
        // collection of any size.
        val selection = "mid = ${type.id} AND csum = ${checksum(word)}"
        return rows(NOTES_SQL, arrayOf("flds"), selection) { cursor ->
            val fields = cursor.getString(0).split(SEPARATOR)
            fields[0] == escapeHtml(word) && (readingAt < 0 || fields.getOrNull(readingAt) == escapeHtml(reading))
        }.any { it }
    }

    private fun created(table: Uri, values: ContentValues): Long =
        checkNotNull(resolver.insert(table, values)?.lastPathSegment?.toLongOrNull()) { "AnkiDroid did not answer" }

    private fun <T : Any> rows(
        table: Uri,
        columns: Array<String>,
        selection: String? = null,
        read: (Cursor) -> T?,
    ): List<T> {
        // Until it is set up, AnkiDroid throws when it can pass the error on, and answers nothing
        // when it cannot.
        val cursor = try {
            resolver.query(table, columns, selection, null, null)
        } catch (error: IllegalStateException) {
            throw AnkiNotReadyException(error)
        } ?: throw AnkiNotReadyException(null)
        return cursor.use { buildList { while (it.moveToNext()) read(it)?.let(::add) } }
    }

    companion object {
        const val PERMISSION = "com.ichi2.anki.permission.READ_WRITE_DATABASE"

        /** The deck and the note type the app makes. */
        const val NAME = "Jisho Lens"

        private const val TAG = "jisho-lens"
        private const val AUTHORITY = "com.ichi2.anki.flashcards"
        private const val SEPARATOR = "\u001f"
        private val ROOT = Uri.parse("content://$AUTHORITY")
        private val NOTES = Uri.withAppendedPath(ROOT, "notes")

        /** The same notes, searched with SQL instead of Anki's search syntax. */
        private val NOTES_SQL = Uri.withAppendedPath(ROOT, "notes_v2")
        private val NOTE_TYPES = Uri.withAppendedPath(ROOT, "models")
        private val DECKS = Uri.withAppendedPath(ROOT, "decks")

        /** Anki's own checksum: the first 32 bits of the SHA-1 of the first field's text. */
        internal fun checksum(field: String): Long =
            MessageDigest.getInstance("SHA-1").digest(field.toByteArray())
                .take(4)
                .fold(0L) { sum, byte -> (sum shl 8) or (byte.toLong() and 0xff) }
    }
}

/** The card AnkiDroid shows: the word in its sentence first, then its reading, pitch, and meaning. */
private object AnkiCardTemplate {
    const val FRONT = """<div class="word" lang="ja">{{Word}}</div>
{{#Sentence}}<div class="sentence" lang="ja">{{Sentence}}</div>{{/Sentence}}"""

    // The pitch is drawn over the whole reading, so it takes the furigana's place when there is one.
    const val BACK = """{{#Pitch}}<div class="pitch" lang="ja">{{Pitch}}</div>
<div class="word" lang="ja">{{Word}}</div>{{/Pitch}}
{{^Pitch}}<div class="word" lang="ja">{{furigana:Furigana}}</div>{{/Pitch}}
{{#Sentence}}<div class="sentence" lang="ja">{{Sentence}}</div>{{/Sentence}}
<hr id="answer">
<div class="meaning">{{Meaning}}</div>
{{#Note}}<div class="note">{{Note}}</div>{{/Note}}
<div class="source">{{Source}}</div>"""

    // The default color's sheet, inks, and job hues from Color.kt in hex, because an older
    // WebView cannot read OKLCH.
    const val CSS = """.card {
  max-width: 34rem;
  margin: 0 auto;
  padding: 2rem 1.25rem;
  background: #fffdf9;
  color: #00343e;
  font-family: "Zen Maru Gothic", "Noto Sans JP", "Noto Sans CJK JP", sans-serif;
  font-size: 18px;
  line-height: 1.5;
  text-align: center;
}
.word { font-size: 3rem; font-weight: 700; line-height: 1.4; }
.word rt { font-size: 1rem; font-weight: 500; color: #406b75; }
.pitch { font-size: 1.25rem; }
.pitch span span { padding-top: 2px; border-top: 2px solid transparent; }
.pitch .h { border-top-color: currentColor; }
.pitch .d { border-right: 2px solid currentColor; }
.heiban { color: #0573aa; }
.atamadaka { color: #a24a69; }
.nakadaka { color: #8c6306; }
.odaka { color: #077d73; }
.sentence { margin-top: 1.25rem; font-size: 1.35rem; line-height: 1.8; }
.sentence b { color: #077d73; }
hr { margin: 1.5rem 0; border: 0; border-top: 1px solid #d2f2ed; }
.meaning { font-size: 1.15rem; text-align: left; }
.meaning ol { margin: 0; padding-left: 1.5rem; }
.meaning li + li { margin-top: .35rem; }
.note { margin-top: 1rem; padding: .75rem 1rem; border-radius: 12px; background: #fdefba; text-align: left; }
.source { margin-top: 1.5rem; font-size: .8rem; color: #406b75; }
.nightMode.card, .nightMode .card { background: #10272c; color: #e7f5f8; }
.nightMode .word rt, .nightMode .source { color: #b5d4dc; }
.nightMode .heiban { color: #a4d8fe; }
.nightMode .atamadaka { color: #febccf; }
.nightMode .nakadaka { color: #edce79; }
.nightMode .odaka { color: #72e9da; }
.nightMode .sentence b { color: #72e9da; }
.nightMode hr { border-top-color: #2f5053; }
.nightMode .note { background: #453d1d; }"""
}
