package com.elianiva.jisholens.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.elianiva.jisholens.dictionary.Glossary
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.PitchAccent
import com.elianiva.jisholens.domain.WordContext
import com.elianiva.jisholens.domain.dictionaryName
import com.elianiva.jisholens.domain.glossLines
import com.elianiva.jisholens.domain.isHigh
import com.elianiva.jisholens.domain.label
import com.elianiva.jisholens.domain.morae
import java.text.Normalizer

/**
 * One mined word. [word] and [reading] are plain text and tell two notes apart; every other
 * field is HTML, because Anki renders its fields as HTML.
 */
data class AnkiNote(
    val word: String,
    val reading: String,
    val furigana: String,
    val meaning: String,
    val sentence: String,
    val pitch: String,
    val note: String,
    val frequency: String,
    val source: String,
) {
    /**
     * The value for each of [names], in order. A field the reader added to the note type stays
     * empty, and the first field always holds the word, because Anki rejects a note without it.
     */
    fun fields(names: List<String>): List<String> = names.mapIndexed { index, name ->
        when (name) {
            "Word" -> escapeHtml(word)
            "Reading" -> escapeHtml(reading)
            "Furigana" -> furigana
            "Meaning" -> meaning
            "Sentence" -> sentence
            "Pitch" -> pitch
            "Note" -> note
            "Frequency" -> frequency
            "Source" -> source
            else -> if (index == 0) escapeHtml(word) else ""
        }
    }

    companion object {
        val FIELDS = listOf("Word", "Reading", "Furigana", "Meaning", "Sentence", "Pitch", "Note", "Frequency", "Source")
    }
}

/** Builds the note for [entry], met in [context], with the reader's own [note] on it. */
fun buildAnkiNote(entry: Entry, context: WordContext? = null, note: String = ""): AnkiNote = AnkiNote(
    word = ankiText(entry.expression),
    reading = ankiText(entry.reading),
    furigana = furigana(entry),
    meaning = glossLines(entry.glossary).let { lines ->
        when (lines.size) {
            0 -> ""
            1 -> escapeHtml(lines.single())
            else -> lines.joinToString("", "<ol>", "</ol>") { "<li>${escapeHtml(it)}</li>" }
        }
    },
    sentence = context?.let(::sentenceHtml).orEmpty(),
    pitch = entry.pitch.firstOrNull()?.let { pitchHtml(it, entry.reading) }.orEmpty(),
    note = escapeHtml(note.trim()),
    frequency = entry.frequency?.toLong()?.toString().orEmpty(),
    source = escapeHtml(dictionaryName(entry.dictionaryTitle)),
)

/** [text] as Anki stores it. It composes text, so a compatibility kanji would no longer match itself. */
internal fun ankiText(text: String): String = Normalizer.normalize(text.trim(), Normalizer.Form.NFC)

/** Anki's furigana syntax, such as ` 食[た]べる`: a space starts each kanji run. */
private fun furigana(entry: Entry): String {
    if (entry.ruby.none { it.reading != null }) return escapeHtml(entry.expression)
    return entry.ruby.joinToString("") { segment ->
        val text = escapeHtml(segment.text)
        segment.reading?.let { " $text[${escapeHtml(it)}]" } ?: text
    }.trim()
}

/** The sentence with the met word in bold. */
private fun sentenceHtml(context: WordContext): String {
    val text = context.text
    val start = context.start.coerceIn(0, text.length)
    val end = context.end.coerceIn(start, text.length)
    if (start == end) return escapeHtml(text.trim())
    return (
        escapeHtml(text.substring(0, start)) +
            "<b>" + escapeHtml(text.substring(start, end)) + "</b>" +
            escapeHtml(text.substring(end))
        ).trim()
}

/** Each mora as a span, high ones overlined, with a mark where the pitch drops. */
private fun pitchHtml(pitch: PitchAccent, reading: String): String {
    val morae = morae(pitch.reading.ifBlank { reading })
    if (morae.isEmpty()) return ""
    val spans = morae.mapIndexed { index, mora ->
        val high = pitch.isHigh(index + 1, morae.size)
        val drop = pitch.position == index + 1
        val kind = listOfNotNull("h".takeIf { high }, "d".takeIf { drop }).joinToString(" ")
        if (kind.isEmpty()) "<span>${escapeHtml(mora)}</span>" else "<span class=\"$kind\">${escapeHtml(mora)}</span>"
    }
    return "<span class=\"${pitch.label(morae.size).substringBefore(' ')}\">${spans.joinToString("")}</span>"
}

internal fun escapeHtml(text: String): String = buildString(text.length) {
    for (character in text) {
        when (character) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\n' -> append("<br>")
            // Anki separates fields with this character.
            '\u001f' -> append(' ')
            else -> append(character)
        }
    }
}

/**
 * Opens the note in an editor, for when the app may not write to AnkiDroid itself: in
 * AnkiDroid's note editor when it is installed, and in the share sheet otherwise.
 *
 * AnkiDroid takes shared text in three places, one of which imports files, so a plain
 * `ACTION_SEND` to its package asks the reader to pick one. Only its note editor answers
 * this action.
 */
fun Context.openAnkiEditor(entry: Entry, context: WordContext?) {
    val front = if (entry.reading.isNotBlank() && entry.reading != entry.expression) {
        "${entry.expression}（${entry.reading}）"
    } else {
        entry.expression
    }
    val back = listOfNotNull(
        Glossary.text(entry.glossary).trim().ifEmpty { null },
        context?.text?.trim()?.ifEmpty { null },
        entry.pitch.firstOrNull()?.let { it.label(morae(it.reading.ifBlank { entry.reading }).size) },
    ).joinToString("\n\n")
    val editor = Intent("org.openintents.action.CREATE_FLASHCARD")
        .setPackage(ANKI_PACKAGE)
        .putExtra("SOURCE_TEXT", front)
        .putExtra("TARGET_TEXT", back)
    val intent = if (packageManager.resolveActivity(editor, PackageManager.MATCH_DEFAULT_ONLY) != null) {
        editor
    } else {
        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, front)
            .putExtra(Intent.EXTRA_TEXT, "$front\n\n$back")
        Intent.createChooser(share, null)
    }
    // The reader calls this from an activity; anything else needs its own task.
    if (this !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
}

/** Package name of AnkiDroid, the only deck that this action talks to. */
const val ANKI_PACKAGE = "com.ichi2.anki"
