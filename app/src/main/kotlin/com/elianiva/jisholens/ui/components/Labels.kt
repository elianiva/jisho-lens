package com.elianiva.jisholens.ui.components

import com.elianiva.jisholens.ui.theme.Space
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.ui.theme.Hue
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.palette

/** A section title with its count in a mint bubble, and room for an action at the end. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().defaultMinSize(minHeight = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMediumEmphasized.copy(localeList = JapaneseLocale),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (count != null) CountBubble(count)
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            trailing()
        }
    }
}

/** A number on a small pill. */
@Composable
fun CountBubble(count: Int, hue: Hue = MaterialTheme.palette.mint) {
    Text(
        text = "%,d".format(count),
        modifier = Modifier
            .clip(CircleShape)
            .background(hue.wash)
            .defaultMinSize(minWidth = 26.dp)
            .padding(horizontal = Space.sm, vertical = Space.xxs),
        style = MaterialTheme.typography.labelLargeEmphasized,
        color = hue.strong,
        maxLines = 1,
    )
}

/** A fact on a pill, such as a file name, a size, or a licence, with an icon for what it is. */
@Composable
fun InfoPill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    hue: Hue? = null,
) {
    val ink = hue?.strong ?: MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier
            .clip(CircleShape)
            .background(hue?.wash ?: MaterialTheme.palette.faint)
            .padding(start = if (icon != null) Space.sm else Space.md, end = Space.md, top = Space.xs, bottom = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = ink)
        Text(
            text,
            style = MaterialTheme.typography.labelLargeEmphasized.copy(localeList = JapaneseLocale),
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A dictionary's name beside its own little shape. Each dictionary keeps one shape and hue
 * everywhere, picked from its name, so its cards are easy to tell apart.
 */
@Composable
fun DictionaryTag(title: String, modifier: Modifier = Modifier, selected: Boolean = true) {
    val name = dictionaryName(title)
    val hue = dictionaryHue(title)
    val shapes = DictionaryShapes
    Row(
        modifier.semantics { contentDescription = name },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        ShapeBadge(
            polygon = shapes[Math.floorMod(name.hashCode(), shapes.size)],
            containerColor = if (selected) hue.strong else MaterialTheme.colorScheme.outlineVariant,
            size = 14.dp,
        )
        Text(
            name,
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The hue a dictionary's shape and tabs use. */
@Composable
fun dictionaryHue(title: String): Hue {
    val palette = MaterialTheme.palette
    val hues = listOf(palette.sky, palette.berry, palette.lilac, palette.mint, palette.sun, palette.lime)
    return hues[Math.floorMod(dictionaryName(title).hashCode(), hues.size)]
}

/** `Jitendex.org [2026-11-23]` reads as `Jitendex`: the date stamp and the domain are noise. */
fun dictionaryName(title: String): String =
    title.replace(Regex("""\s*[\[(][^\])]*[\])]"""), "")
        .removeSuffix(".org").removeSuffix(".com")
        .trim()
        .ifEmpty { title }

/**
 * How a scanned word reached its dictionary form: the word as written, then each rule
 * undone, joined by arrows. 食べさせられた → causative → passive → past.
 */
@Composable
fun ReachedChain(surface: String, steps: List<String>, modifier: Modifier = Modifier) {
    val palette = MaterialTheme.palette
    FlowRow(
        modifier.semantics(mergeDescendants = true) {
            contentDescription = (listOf(surface) + steps).joinToString(", ")
        },
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        InfoPill(surface, hue = palette.sun)
        steps.forEach { step ->
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            InfoPill(step, hue = palette.lilac)
        }
    }
}

/** The shapes of several dictionaries, overlapped like a hand of cards. */
@Composable
fun DictionaryStack(titles: List<String>, modifier: Modifier = Modifier) {
    val shapes = DictionaryShapes
    val surface = MaterialTheme.colorScheme.surface
    Row(
        modifier.semantics {
            contentDescription = titles.joinToString(", ") { dictionaryName(it) }
        },
        horizontalArrangement = Arrangement.spacedBy((-8).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        titles.forEach { title ->
            val name = dictionaryName(title)
            Box(Modifier.size(28.dp).clip(CircleShape).background(surface), contentAlignment = Alignment.Center) {
                ShapeBadge(
                    polygon = shapes[Math.floorMod(name.hashCode(), shapes.size)],
                    containerColor = dictionaryHue(title).strong,
                    size = 22.dp,
                )
            }
        }
    }
}

/** Which of [count] choices is showing: a dot each, the current one stretched into a pill. */
@Composable
fun PageDots(count: Int, selected: Int, modifier: Modifier = Modifier) {
    val palette = MaterialTheme.palette
    Row(
        modifier.semantics { contentDescription = "${selected + 1} of $count" },
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val width by animateDpAsState(if (index == selected) 16.dp else 6.dp, label = "page-dot")
            Box(
                Modifier
                    .width(width)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(if (index == selected) palette.mint.strong else palette.faint),
            )
        }
    }
}
