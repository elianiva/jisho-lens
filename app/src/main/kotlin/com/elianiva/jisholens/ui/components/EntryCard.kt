package com.elianiva.jisholens.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.dictionary.Glossary
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.EntryTag
import com.elianiva.jisholens.domain.deinflectionPhrase
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.headword
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull

/**
 * One dictionary entry on a single tonal container: the headword leads with its furigana in the
 * accent color, tags and frequency sit beneath it, and the definitions run at body-large size.
 */
@Composable
fun EntryCard(
    entry: Entry,
    loadMedia: suspend (dictionaryId: Long, path: String) -> ByteArray?,
    onQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
    onKanji: ((Char) -> Unit)? = null,
    note: String = "",
    onSaveNote: ((String) -> Unit)? = null,
    onSpeak: (() -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .sharedEntryCard(entry)
            .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(start = 24.dp, top = 20.dp, end = 22.dp, bottom = 20.dp),
    ) {
        EntryHeader(entry, onKanji, onSpeak)
        if (entry.glossary != JsonNull && entry.glossary != JsonArray(emptyList())) {
            GlossaryContent(
                element = entry.glossary,
                dictionaryId = entry.dictionaryId,
                loadMedia = loadMedia,
                onQuery = onQuery,
                modifier = Modifier.padding(top = 16.dp),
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
    onKanji: ((Char) -> Unit)? = null,
    note: String = "",
    onSaveNote: ((String) -> Unit)? = null,
    onSpeak: (() -> Unit)? = null,
) {
    val key = "${entry.termId}:${entry.dictionaryId}"
    item(key = "$key:head") {
        Column(
            Modifier
                .fillMaxWidth()
                .sharedEntryCard(entry)
                .clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(start = 24.dp, top = 20.dp, end = 22.dp, bottom = 16.dp),
        ) {
            EntryHeader(entry, onKanji, onSpeak)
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
                .padding(start = 24.dp, top = row.top, end = 22.dp),
        )
    }
    item(key = "$key:foot") {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(start = 24.dp, top = 8.dp, end = 22.dp, bottom = 20.dp),
        ) {
            EntryFooter(entry, note, onSaveNote)
        }
    }
}

/** The headword with its furigana or pitch, its chips and tags, and how the word was reached. */
@Composable
private fun EntryHeader(entry: Entry, onKanji: ((Char) -> Unit)?, onSpeak: (() -> Unit)?) {
    var selectedTag by remember { mutableStateOf<EntryTag?>(null) }
    val gloss = remember(entry) { Glossary.text(entry.glossary) }
    val phrase = remember(entry) { deinflectionPhrase(entry.deinflectionReasons, gloss) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MonoLabel(
                text = entry.deinflection?.let { surface -> listOfNotNull(surface, phrase?.chain).joinToString(" · ") }
                    ?: entry.dictionaryTitle,
                modifier = Modifier.weight(1f),
                maxLines = 2,
            )
            if (onSpeak != null) {
                SoftCircleButton(onClick = onSpeak, contentDescription = "Pronounce ${entry.expression}") {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(20.dp))
                }
            }
        }
        RubyText(
            segments = entry.ruby,
            baseStyle = MaterialTheme.typography.displayMediumEmphasized.headword,
            readingStyle = MaterialTheme.typography.labelLarge,
            readingColor = muted,
            onKanji = onKanji,
            modifier = Modifier.sharedEntryWord(entry),
        )
        if (entry.ruby.isEmpty()) {
            Text(
                text = entry.expression,
                modifier = Modifier.sharedEntryWord(entry),
                style = MaterialTheme.typography.displayMediumEmphasized.headword,
            )
        }
        val pitch = entry.pitch.firstOrNull()
        if (pitch != null) {
            PitchDots(pitch, entry.reading, Modifier.padding(top = 6.dp, bottom = 2.dp))
        } else if (entry.reading.isNotBlank() && entry.reading != entry.expression &&
            entry.ruby.none { it.reading != null }
        ) {
            Text(
                text = entry.reading,
                style = MaterialTheme.typography.titleMedium.copy(localeList = JapaneseLocale),
                color = muted,
            )
        }
        EntryChips(entry, pitch, Modifier.padding(top = 6.dp))
        phrase?.meaning?.let { meaning ->
            Text(
                text = "“$meaning”",
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
        }

        if (entry.tags.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                entry.tags.forEach { tag ->
                    TagChip(tag = tag, onClick = { selectedTag = it })
                }
            }
        }
    }
    selectedTag?.let { tag ->
        AlertDialog(
            onDismissRequest = { selectedTag = null },
            title = { Text(tag.name) },
            text = { Text(tag.notes.orEmpty()) },
            confirmButton = {
                TextButton(onClick = { selectedTag = null }) { Text("Close") }
            },
        )
    }
}

/** The note, and the dictionary a deinflected entry came from. */
@Composable
private fun EntryFooter(entry: Entry, note: String, onSaveNote: ((String) -> Unit)?) {
    Column {
        if (onSaveNote != null) {
            EntryNote(note = note, onSave = onSaveNote, expression = entry.expression)
        }

        if (entry.deinflection != null && entry.dictionaryTitle.isNotBlank()) {
            Row(
                modifier = Modifier.padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = entry.dictionaryTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
