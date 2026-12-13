package com.elianiva.jisholens.ui.components

import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Space
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItemColors
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import com.elianiva.jisholens.ui.theme.palette
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The gap between list rows. Rows never join; each one is its own soft card. */
val RowGap = Space.cardGap

/** A contained list of separate round rows. */
@Composable
fun SegmentedList(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(RowGap), content = content)
}

/** Every row is fully round, and squishes a little rounder-cornered when pressed. */
@Composable
fun roundRowShapes(): ListItemShapes {
    val rest = RoundedCornerShape(Radius.lg)
    return ListItemDefaults.shapes(rest, rest, RoundedCornerShape(Radius.md), rest, rest, rest)
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    // On the screen margin, like every other heading, with a section's space above and a chip gap below.
    SectionHeader(text, modifier.padding(top = Space.section, bottom = Space.sm))
}

/** Segmented items are white cards on the paper, like every other card. */
@Composable
fun segmentedItemColors(): ListItemColors =
    ListItemDefaults.segmentedColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ).copy(
        selectedContentColor = MaterialTheme.colorScheme.onSurface,
        selectedSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedLeadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedTrailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

/** Switches and toggles that are on use the Miku teal accent. */
@Composable
fun accentSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedTrackColor = MaterialTheme.colorScheme.primary,
    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
    checkedIconColor = MaterialTheme.colorScheme.primary,
    uncheckedTrackColor = MaterialTheme.palette.faint,
    uncheckedBorderColor = MaterialTheme.colorScheme.outline,
)

@Composable
fun accentToggleColors(): ToggleButtonColors = ToggleButtonDefaults.colors(
    containerColor = MaterialTheme.palette.faint,
    contentColor = MaterialTheme.colorScheme.onSurface,
    checkedContainerColor = MaterialTheme.colorScheme.primary,
    checkedContentColor = MaterialTheme.colorScheme.onPrimary,
)
