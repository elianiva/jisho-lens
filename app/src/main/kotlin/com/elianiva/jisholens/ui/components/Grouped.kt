package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import com.elianiva.jisholens.ui.theme.palette
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** A contained list: segmented items separated by gaps, not dividers, as the list guidelines ask. */
@Composable
fun SegmentedList(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) { content() }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    MonoLabel(text = text, modifier = modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp))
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

/** Switches and toggles that are on use the ink of the main pills, not the accent. */
@Composable
fun inkSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedTrackColor = MaterialTheme.colorScheme.onSurface,
    checkedThumbColor = MaterialTheme.colorScheme.surface,
    checkedIconColor = MaterialTheme.colorScheme.onSurface,
    uncheckedTrackColor = MaterialTheme.palette.faint,
    uncheckedBorderColor = MaterialTheme.colorScheme.outline,
)

@Composable
fun inkToggleColors(): ToggleButtonColors = ToggleButtonDefaults.colors(
    containerColor = MaterialTheme.palette.faint,
    contentColor = MaterialTheme.colorScheme.onSurface,
    checkedContainerColor = MaterialTheme.colorScheme.onSurface,
    checkedContentColor = MaterialTheme.colorScheme.surface,
)
