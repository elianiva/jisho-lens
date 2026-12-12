package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Copyright
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.elianiva.jisholens.ui.theme.palette
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.data.DictionaryCatalog
import com.elianiva.jisholens.data.DictionarySource

/**
 * The catalogue a reader browses: definitions, kanji, ranks, pitch, and the specialised
 * extras, each entry with its licence and one action that suits its terms. A dictionary
 * the publisher allows the app to fetch gets a download button; the rest point at the
 * publisher's page and the reader imports the file.
 */
@Composable
fun DictionarySourceList(
    onDownload: (List<DictionarySource>) -> Unit,
    onOpenPage: (DictionarySource) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DictionaryCatalog.groups.forEach { (group, sources) ->
            if (sources.isEmpty()) return@forEach
            Text(
                text = group.label,
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp),
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            sources.forEach { source ->
                DictionarySourceCard(
                    source = source,
                    enabled = enabled,
                    onDownload = { onDownload(listOf(source)) },
                    onOpenPage = onOpenPage,
                )
            }
        }
    }
}

/**
 * Four entries that cover a lookup end to end: definitions, kanji, frequency, and pitch.
 * One tap queues every archive, so a new reader starts reading without choosing each one.
 */
@Composable
fun DictionaryStarterCard(
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val set = DictionaryCatalog.starterSet
    val palette = MaterialTheme.palette
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(palette.sky.wash)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mascot(MascotMood.Happy)
            Spacer(Modifier.width(14.dp))
            Column {
                InfoPill("Starter set", Modifier.padding(bottom = 4.dp), icon = Icons.Rounded.AutoAwesome, hue = palette.sky)
                Text("Terms, kanji, frequency, and pitch", style = MaterialTheme.typography.titleMediumEmphasized)
            }
        }
        Text(
            text = set.joinToString(" · ") { it.title },
            modifier = Modifier.padding(top = 14.dp),
            style = MaterialTheme.typography.labelLarge,
        )
        InfoPill(formatBytes(set.sumOf { it.sizeBytes }), Modifier.padding(top = 8.dp), icon = Icons.Rounded.SdStorage)
        PillButton(
            text = "Download the set",
            onClick = onDownload,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            ink = true,
            enabled = enabled,
            icon = { Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp)) },
        )
    }
}

@Composable
private fun DictionarySourceCard(
    source: DictionarySource,
    enabled: Boolean,
    onDownload: () -> Unit,
    onOpenPage: (DictionarySource) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, radius = 24)
            .padding(start = 20.dp, top = 16.dp, end = 14.dp, bottom = 14.dp),
    ) {
        run {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = source.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                KindChip(source.kind.label)
            }
            FlowRow(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InfoPill(formatBytes(source.sizeBytes), icon = Icons.Rounded.SdStorage)
                InfoPill(source.license, icon = Icons.Rounded.Copyright)
            }
            Text(
                text = source.description,
                modifier = Modifier.padding(top = 8.dp, end = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = source.terms,
                modifier = Modifier.padding(top = 6.dp, end = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PillButton(
                    text = if (source.url != null) "Download ${formatBytes(source.sizeBytes)}" else "Get the file",
                    onClick = { if (source.url != null) onDownload() else onOpenPage(source) },
                    enabled = enabled,
                )
                if (source.url != null) {
                    TextButton(onClick = { onOpenPage(source) }, enabled = enabled) {
                        Text("Publisher page")
                    }
                }
            }
        }
    }
}

@Composable
private fun KindChip(label: String) {
    InfoPill(label, hue = MaterialTheme.palette.lilac)
}
