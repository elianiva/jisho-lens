package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.elianiva.jisholens.domain.EarlierMeeting
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.WordContext
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Sizes
import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.palette

/** One row of buttons for the word, the same on every card: speak, Anki, note, and known. */
@Composable
fun EntryActions(
    entry: Entry,
    modifier: Modifier = Modifier,
    context: WordContext? = null,
    note: String = "",
    onEditNote: (() -> Unit)? = null,
    onSpeak: (() -> Unit)? = null,
    onSpeakSentence: (() -> Unit)? = null,
) {
    val study = LocalWordStudy.current
    if (study == null && onEditNote == null && onSpeak == null) return
    val word = entry.expression
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        if (onSpeak != null) {
            SoftCircleButton(
                onClick = onSpeak,
                contentDescription = "Pronounce $word",
                onLongClick = onSpeakSentence,
                longClickLabel = if (onSpeakSentence != null) "Read the sentence aloud" else null,
            ) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(Sizes.icon))
            }
        }
        if (study != null) AnkiButton(study, entry, context, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
        if (onEditNote != null) {
            SoftCircleButton(
                onClick = onEditNote,
                contentDescription = if (note.isBlank()) "Add a note for $word" else "Edit the note for $word",
                tint = if (note.isBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.palette.sun.strong,
            ) {
                Icon(Icons.AutoMirrored.Rounded.StickyNote2, null, Modifier.size(Sizes.icon))
            }
        }
        if (study != null) {
            val known = study.isKnown(word)
            KnownMark(known = known, onToggle = { study.setKnown(word, !known) }, contentDescription = "Known word $word")
        }
    }
}

/**
 * Where the reader met this word before, shown when they look it up again. The old sentence
 * is a cue the new one lacks, and reminders like this helped readers learn words in a study of
 * a dictionary that gave them (Dang and others, 2013, "RoLo").
 */
@Composable
fun EarlierMeetingCard(meeting: EarlierMeeting, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.nested))
            .background(MaterialTheme.palette.faint)
            .padding(horizontal = Space.md, vertical = Space.sm)
            .semantics(mergeDescendants = true) { contentDescription = "Looked up ${meeting.lookups} times" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Icon(Icons.Rounded.History, null, Modifier.size(Sizes.iconSm), tint = muted)
        val context = meeting.context
        Text(
            text = context?.marked(SpanStyle(fontWeight = FontWeight.Bold)) ?: AnnotatedString("Looked up"),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium.copy(localeList = JapaneseLocale),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text("×${meeting.lookups}", style = MaterialTheme.typography.labelLargeEmphasized, color = muted)
    }
}

/** The sentence with its word set in [style]. */
fun WordContext.marked(style: SpanStyle): AnnotatedString = buildAnnotatedString {
    val from = start.coerceIn(0, text.length)
    val to = end.coerceIn(from, text.length)
    append(text.substring(0, from))
    withStyle(style) { append(text.substring(from, to)) }
    append(text.substring(to))
}
