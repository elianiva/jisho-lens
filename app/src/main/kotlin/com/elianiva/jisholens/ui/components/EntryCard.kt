package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.layout.Box
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Space
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.WordContext
import com.elianiva.jisholens.domain.deinflectionPhrase
import com.elianiva.jisholens.domain.glossLines
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.headword

/**
 * One dictionary entry on a card: the headword leads with its reading, tags and frequency sit
 * beneath it, and the definitions run at body-large size. Without [titled], the page already
 * shows the word, so the rest of the entry sits on the page itself.
 */
@Composable
fun EntryCard(
    entry: Entry,
    loadMedia: suspend (dictionaryId: Long, path: String) -> ByteArray?,
    onQuery: (String) -> Unit,
    onSaveNote: (String) -> Unit,
    modifier: Modifier = Modifier,
    onKanji: ((String) -> Unit)? = null,
    note: String = "",
    onSpeak: (() -> Unit)? = null,
    context: WordContext? = null,
    titled: Boolean = true,
) {
    Column(
        modifier
            .fillMaxWidth()
            .sharedEntryCard(entry)
            .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())
            .then(
                if (titled) {
                    Modifier.sheetCard(MaterialTheme.colorScheme.surfaceContainerLow).padding(Space.card)
                } else {
                    Modifier.padding(Space.sm)
                },
            ),
    ) {
        EntryHeader(entry, onKanji, onSpeak, context, note, onSaveNote, titled)
        if (entry.glossary.isNotEmpty()) {
            GlossaryContent(
                element = entry.glossary,
                dictionaryId = entry.dictionaryId,
                loadMedia = loadMedia,
                onQuery = onQuery,
                modifier = Modifier.padding(top = Space.lg),
            )
        }
        EntryFooter(entry, note, onSaveNote)
    }
}

/**
 * The full entry as rows of a lazy list, so a dictionary with dozens of senses builds only the
 * ones on screen. The rows draw one card between them: the header rounds its top, [rows] fill
 * the middle, and the footer rounds the bottom.
 */
fun LazyListScope.entryCardItems(
    entry: Entry,
    rows: List<GlossaryRow>,
    loadMedia: suspend (dictionaryId: Long, path: String) -> ByteArray?,
    onQuery: (String) -> Unit,
    onKanji: ((String) -> Unit)?,
    note: String,
    onSaveNote: (String) -> Unit,
    onSpeak: (() -> Unit)?,
    context: WordContext?,
) {
    val key = "${entry.termId}:${entry.dictionaryId}"
    item(key = "$key:head") {
        Column(
            Modifier
                .fillMaxWidth()
                .sharedEntryCard(entry)
                .clip(RoundedCornerShape(topStart = Radius.xl, topEnd = Radius.xl))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(start = Space.card, top = Space.card, end = Space.card, bottom = Space.lg),
        ) {
            EntryHeader(entry, onKanji, onSpeak, context, note, onSaveNote)
        }
    }
    itemsIndexed(rows, key = { index, _ -> "$key:$index" }) { _, row ->
        GlossaryRowContent(
            row = row,
            dictionaryId = entry.dictionaryId,
            loadMedia = loadMedia,
            onQuery = onQuery,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(start = Space.card, top = row.top, end = Space.card),
        )
    }
    item(key = "$key:foot") {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = Radius.xl, bottomEnd = Radius.xl))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(start = Space.card, top = Space.sm, end = Space.card, bottom = Space.lg),
        ) {
            EntryFooter(entry, note, onSaveNote)
        }
    }
}

/** The headword with its furigana or pitch, its chips and tags, and how the word was reached. */
@Composable
private fun EntryHeader(
    entry: Entry,
    onKanji: ((String) -> Unit)?,
    onSpeak: (() -> Unit)?,
    context: WordContext?,
    note: String,
    onSaveNote: (String) -> Unit,
    titled: Boolean = true,
) {
    val phrase = remember(entry) { deinflectionPhrase(entry.deinflectionReasons, glossLines(entry.glossary).firstOrNull()) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        DictionaryTag(entry.dictionaryTitle)
        entry.deinflection?.let { surface -> ReachedChain(surface, phrase?.steps.orEmpty()) }
    }
    val pitch = entry.pitch.firstOrNull()
    if (titled) Box(Modifier.padding(top = Space.lg)) {
        RubyText(
            // The beads under the word already spell its reading.
            segments = if (pitch != null) entry.ruby.map { it.copy(reading = null) } else entry.ruby,
            baseStyle = MaterialTheme.typography.displayMediumEmphasized.headword,
            readingStyle = MaterialTheme.typography.labelLarge,
            readingColor = muted,
            onKanji = onKanji,
            modifier = Modifier.sharedEntryWord(entry),
        )
    }
    if (titled && pitch != null) {
        PitchBeads(pitch, entry.reading, Modifier.padding(top = Space.md, bottom = Space.xs))
    } else if (titled && entry.reading.isNotBlank() && entry.reading != entry.expression &&
        entry.ruby.none { it.reading != null }
    ) {
        Text(
            text = entry.reading,
            style = MaterialTheme.typography.titleMedium.copy(localeList = JapaneseLocale),
            color = muted,
        )
    }
    EntryChips(entry, pitch, Modifier.padding(top = Space.sm))
    phrase?.meaning?.let { DerivedMeaning(it, Modifier.padding(top = Space.sm)) }

    if (entry.tags.isNotEmpty()) {
        FlowRow(
            modifier = Modifier.padding(top = Space.md),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            entry.tags.forEach { tag -> TagChip(tag) }
        }
    }
    LocalWordStudy.current?.earlier(entry, context)?.let { EarlierMeetingCard(it, Modifier.padding(top = Space.lg)) }
    // Above the meanings, so a long entry does not push its buttons off the screen.
    EntryActions(
        entry = entry,
        onEditNote = rememberNoteEditor(note, entry.expression, onSaveNote),
        modifier = Modifier.padding(top = Space.lg),
        context = context,
        note = note,
        onSpeak = onSpeak,
    )
}

/** The note the reader keeps on this word. */
@Composable
private fun EntryFooter(entry: Entry, note: String, onSaveNote: (String) -> Unit) {
    if (note.isNotBlank()) EntryNote(note = note, expression = entry.expression, onSave = onSaveNote)
}
