package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.layout.wrapContentHeight
import com.elianiva.jisholens.ui.theme.Sizes
import androidx.compose.foundation.layout.heightIn
import com.elianiva.jisholens.ui.theme.Space
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.elianiva.jisholens.domain.EntryTag
import com.elianiva.jisholens.ui.theme.palette

/** Tags that mean "you will meet this word often". */
private val priorityTags = setOf("common", "P", "ichi1", "news1", "spec1", "gai1", JITENDEX_COMMON)

/** Jitendex marks a common word with a star, which says little on its own. */
private const val JITENDEX_COMMON = "★"

/**
 * A tag from the dictionary as a soft pill. Tags for frequent words are lime, like JLPT
 * levels; grammar tags stay faint. Tags that carry a note open it.
 */
@Composable
fun TagChip(tag: EntryTag, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val priority = tag.name in priorityTags
    val palette = MaterialTheme.palette
    Text(
        text = if (tag.name == JITENDEX_COMMON) "common" else tag.name,
        modifier = modifier
            .clip(CircleShape)
            .background(if (priority) palette.lime.wash else palette.faint)
            .then(if (tag.notes != null) Modifier.clickable(onClickLabel = "What this tag means") { open = true } else Modifier)
            .heightIn(min = Sizes.chip)
            .wrapContentHeight()
            .padding(horizontal = Space.md),
        style = MaterialTheme.typography.labelMediumEmphasized,
        color = if (priority) palette.lime.strong else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(tag.name) },
            text = { Text(tag.notes.orEmpty()) },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text("Close") }
            },
        )
    }
}
