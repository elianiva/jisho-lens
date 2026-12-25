package com.elianiva.jisholens.ui.components

import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.Radius
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.data.ImportState

/**
 * Where an import is, in the expressive progress vocabulary: the walking paws for "working",
 * a wavy bar for how far along, and a plain container for how it ended.
 */
@Composable
fun ImportProgressCard(
    state: ImportState,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        ImportState.Idle -> Unit
        is ImportState.Copying -> ProgressSurface(modifier) {
            ProgressHeader("Copying", state.name, onCancel)
            ByteProgress(state.bytes, state.total)
        }
        is ImportState.Downloading -> ProgressSurface(modifier) {
            ProgressHeader("Downloading", state.name, onCancel)
            ByteProgress(state.bytes, state.total)
        }
        is ImportState.Importing -> ProgressSurface(modifier) {
            ProgressHeader("Importing", state.title, onCancel)
            EndlessBar()
            Text(
                text = state.message,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
            )
        }
        is ImportState.Done -> ResultSurface(
            modifier = modifier,
            container = MaterialTheme.colorScheme.secondaryContainer,
            content = MaterialTheme.colorScheme.onSecondaryContainer,
            icon = Icons.Rounded.CheckCircle,
            title = "Imported ${state.summary.title}",
            detail = "Done in ${state.summary.durationMillis / 1000}s",
        )
        is ImportState.Failed -> ResultSurface(
            modifier = modifier,
            container = MaterialTheme.colorScheme.errorContainer,
            content = MaterialTheme.colorScheme.onErrorContainer,
            icon = Icons.Rounded.ErrorOutline,
            title = "Import failed",
            detail = state.message,
        )
        ImportState.Cancelled -> ResultSurface(
            modifier = modifier,
            container = MaterialTheme.colorScheme.surfaceContainerHigh,
            content = MaterialTheme.colorScheme.onSurface,
            icon = Icons.Rounded.ErrorOutline,
            title = "Import cancelled",
            detail = null,
        )
    }
}

@Composable
private fun ProgressSurface(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.lg),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(Modifier.padding(Space.card), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            content()
        }
    }
}

/** What is happening to the archive called [name], and the way to stop it. */
@Composable
private fun ProgressHeader(title: String, name: String, onCancel: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
        PawLoader(Modifier.size(60.dp, 40.dp), color = MaterialTheme.colorScheme.onPrimaryContainer)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
            Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        }
        TextButton(onClick = onCancel) { Text("Cancel") }
    }
}

/** How many of the [total] bytes are in, or a bar without an end while the total is not known. */
@Composable
private fun ByteProgress(bytes: Long, total: Long?) {
    if (total != null && total > 0) {
        LinearWavyProgressIndicator(
            progress = { (bytes.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f),
        )
        Text(
            text = "${formatBytes(bytes)} of ${formatBytes(total)}",
            style = MaterialTheme.typography.labelLarge,
        )
    } else {
        EndlessBar()
    }
}

@Composable
private fun EndlessBar() {
    LinearWavyProgressIndicator(
        Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f),
    )
}

@Composable
private fun ResultSurface(
    modifier: Modifier,
    container: Color,
    content: Color,
    icon: ImageVector,
    title: String,
    detail: String?,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.lg),
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(Space.card),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.1f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.0f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
