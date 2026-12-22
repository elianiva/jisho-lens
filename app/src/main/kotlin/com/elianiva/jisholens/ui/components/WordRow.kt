package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.glossLines
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.headword

/** A word the reader has not met: a tap looks it up, and its seal files it as known already. */
@Composable
fun NewWordRow(entry: Entry, onOpen: (String) -> Unit, onKnown: (String) -> Unit, modifier: Modifier = Modifier) {
    val gloss = remember(entry.termId) { glossLines(entry.glossary).firstOrNull().orEmpty() }
    WordRow(entry.expression, entry.reading, gloss, onClick = { onOpen(entry.expression) }, modifier) {
        KnownMark(known = false, onToggle = { onKnown(entry.expression) }, contentDescription = "Known word ${entry.expression}")
    }
}

/** A word in a list: the word and its reading over its first meaning, and an action at the end. */
@Composable
fun WordRow(
    word: String,
    reading: String,
    gloss: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    val source = remember { MutableInteractionSource() }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier
            .fillMaxWidth()
            .pressScale(source, pressed = 0.98f)
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(Radius.lg))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClickLabel = "Look up $word", onClick = onClick)
            .padding(start = Space.xxl, top = Space.md, end = Space.md, bottom = Space.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(
                    text = word,
                    modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
                    style = MaterialTheme.typography.titleLargeEmphasized.headword,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (reading.isNotBlank() && reading != word) {
                    Text(
                        text = reading,
                        modifier = Modifier.alignByBaseline(),
                        style = MaterialTheme.typography.bodyMedium.copy(localeList = JapaneseLocale),
                        color = muted,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            if (gloss.isNotBlank()) {
                Text(gloss, style = MaterialTheme.typography.bodyMedium, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing()
    }
}
