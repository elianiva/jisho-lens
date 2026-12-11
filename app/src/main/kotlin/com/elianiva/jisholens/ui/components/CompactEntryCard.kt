package com.elianiva.jisholens.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.dictionary.Glossary
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.PitchAccent
import com.elianiva.jisholens.domain.PitchShape
import com.elianiva.jisholens.domain.deinflectionPhrase
import com.elianiva.jisholens.domain.isHigh
import com.elianiva.jisholens.domain.label
import com.elianiva.jisholens.domain.morae
import com.elianiva.jisholens.domain.shape
import com.elianiva.jisholens.ui.theme.Hue
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.headword
import com.elianiva.jisholens.ui.theme.palette

/**
 * The flat card every sheet sits on: big round corners and no shadow. Over another app's
 * page, where a white card can meet a white page, [outline] draws a hairline instead.
 */
fun Modifier.sheetCard(color: Color, radius: Int = 36, outline: Color = Color.Transparent): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    return clip(shape)
        .background(color)
        .then(if (outline.alpha > 0f) Modifier.border(1.5.dp, outline, shape) else Modifier)
}

/**
 * The card that sits over a frozen screen and under a selection.
 *
 * A mono line on top tells how the word was reached. The headword follows with its reading,
 * the pitch drawn in its pattern's color, small chips, and the first two senses. Tapping the
 * card opens the full entry, and a long press runs [onLongPress], such as copying the word.
 */
@Composable
fun CompactEntryCard(
    entry: Entry,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    onKanji: ((Char) -> Unit)? = null,
    onSpeak: (() -> Unit)? = null,
    note: String = "",
    onEditNote: (() -> Unit)? = null,
    expandDescription: String = "Open the full entry",
    position: String? = null,
    onLongPress: (() -> Unit)? = null,
    longPressLabel: String? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val palette = MaterialTheme.palette
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val gloss = remember(entry) { Glossary.text(entry.glossary) }
    val phrase = remember(entry) { deinflectionPhrase(entry.deinflectionReasons, gloss) }
    Column(
        modifier
            .fillMaxWidth()
            .sharedEntryCard(entry)
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow)
            .combinedClickable(
                onClickLabel = expandDescription,
                onLongClickLabel = longPressLabel,
                onLongClick = onLongPress?.let { press ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        press()
                    }
                },
                onClick = onExpand,
            )
            .padding(start = 24.dp, top = 20.dp, end = 22.dp, bottom = 18.dp),
    ) {
        val reached = entry.deinflection?.let { surface ->
            listOfNotNull(surface, phrase?.chain).joinToString(" · ")
        }
        if (reached != null || position != null) {
            Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                MonoLabel(reached.orEmpty(), Modifier.weight(1f))
                if (position != null) MonoLabel(position)
            }
        }
        // A long reading moves under the headword instead of squeezing it to nothing.
        FlowRow(itemVerticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val hasRuby = entry.ruby.any { it.reading != null }
            if (onKanji != null && hasRuby) {
                RubyText(
                    segments = entry.ruby,
                    baseStyle = MaterialTheme.typography.displayMediumEmphasized.headword,
                    readingStyle = MaterialTheme.typography.labelMedium,
                    readingColor = muted,
                    onKanji = onKanji,
                    modifier = Modifier.sharedEntryWord(entry),
                )
            } else {
                Text(
                    text = entry.expression,
                    style = MaterialTheme.typography.displayMediumEmphasized.headword,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.sharedEntryWord(entry),
                )
                if (entry.reading.isNotBlank() && entry.reading != entry.expression) {
                    Text(
                        text = entry.reading,
                        style = MaterialTheme.typography.titleSmall.copy(localeList = JapaneseLocale),
                        color = muted,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
            }
        }
        val pitch = entry.pitch.firstOrNull()
        if (pitch != null) PitchDots(pitch, entry.reading, Modifier.padding(top = 6.dp, bottom = 2.dp))
        EntryChips(entry, pitch, Modifier.padding(top = 6.dp))
        val compact = compactGloss(gloss)
        if (compact.isNotBlank()) {
            Text(
                text = compact,
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        phrase?.meaning?.let { meaning ->
            Text(
                text = "“$meaning”",
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
        }
        if (note.isNotBlank()) {
            Row(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.sun.wash)
                    .then(if (onEditNote != null) Modifier.clickable(onClickLabel = "Edit the note", onClick = onEditNote) else Modifier)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.StickyNote2, null, Modifier.size(14.dp), tint = palette.sun.strong)
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (actions != null || onSpeak != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onSpeak != null) {
                    SoftCircleButton(onClick = onSpeak, contentDescription = "Pronounce ${entry.expression}") {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(20.dp))
                    }
                }
                actions?.invoke(this)
            }
        }
    }
}

/** The JLPT level when a dictionary tags it, the pitch pattern, and the frequency rank. */
@Composable
internal fun EntryChips(entry: Entry, pitch: PitchAccent?, modifier: Modifier = Modifier) {
    val palette = MaterialTheme.palette
    val jlpt = remember(entry) { entry.tags.firstNotNullOfOrNull { jlptLevel(it.name) } }
    val pattern = pitch?.let { accent ->
        val count = morae(accent.reading.ifBlank { entry.reading }).size
        if (count == 0) null else accent.label(count).substringBefore(' ') to palette.pitchHue(accent.shape(count))
    }
    if (jlpt == null && pattern == null && entry.frequency == null) return
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        jlpt?.let { Chip("JLPT N$it", palette.lime) }
        pattern?.let { (name, hue) -> Chip(name.replaceFirstChar(Char::uppercase), hue) }
        entry.frequency?.let { rank ->
            MonoLabel(
                text = "#" + "%,d".format(rank.toLong()),
                modifier = Modifier.semantics { contentDescription = "Frequency rank ${rank.toLong()}" },
            )
        }
    }
}

@Composable
private fun Chip(text: String, hue: Hue) {
    Text(
        text = text,
        modifier = Modifier
            .clip(CircleShape)
            .background(hue.wash)
            .padding(horizontal = 11.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMediumEmphasized,
        color = hue.strong,
    )
}

/** `jlpt-n4`, `JLPT N4`, or `N4` as a level, and anything else as null. */
internal fun jlptLevel(tag: String): Int? =
    JlptTag.find(tag.trim())?.groupValues?.get(1)?.toInt()

private val JlptTag = Regex("""(?i)^(?:jlpt[\s_-]?)?n([1-5])$""")

/**
 * The pitch as a line through one dot per mora, high or low, in the pattern's color. The
 * line draws itself in when the word changes. Odaka gets one hollow dot for the particle.
 */
@Composable
fun PitchDots(accent: PitchAccent, fallbackReading: String, modifier: Modifier = Modifier) {
    val reading = accent.reading.ifBlank { fallbackReading }
    val count = remember(reading) { morae(reading).size }
    if (count == 0) return
    val shape = accent.shape(count)
    val hue = MaterialTheme.palette.pitchHue(shape)
    val particle = shape == PitchShape.Odaka ||
        shape == PitchShape.Heiban
    val points = count + if (particle) 1 else 0
    val motion = LocalDecorativeMotion.current
    val draw = remember(accent, reading) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(accent, reading) { draw.animateTo(1f, tween(520)) }
    val step = 18.dp
    // The dots and the line are built once per size and accent; each frame of the draw-in
    // only cuts the line to length.
    Spacer(
        modifier
            .width(step * (points - 1) + 10.dp)
            .height(18.dp)
            .semantics { contentDescription = "Pitch accent ${accent.label(count)}" }
            .drawWithCache {
                val pad = 5.dp.toPx()
                val stepPx = step.toPx()
                val highY = 4.dp.toPx()
                val lowY = size.height - 4.dp.toPx()
                val dots = (1..points).map { index ->
                    val high = if (index > count) shape == PitchShape.Heiban else accent.isHigh(index, count)
                    Offset(pad + (index - 1) * stepPx, if (high) highY else lowY)
                }
                val path = Path().apply {
                    moveTo(dots.first().x, dots.first().y)
                    dots.drop(1).forEach { lineTo(it.x, it.y) }
                }
                val measure = PathMeasure().apply { setPath(path, false) }
                val partial = Path()
                val line = Stroke(1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val ring = Stroke(1.4.dp.toPx())
                onDrawBehind {
                    val progress = draw.value
                    val shownPath = if (progress >= 1f) {
                        path
                    } else {
                        partial.rewind()
                        measure.getSegment(0f, measure.length * progress, partial, true)
                        partial
                    }
                    drawPath(shownPath, hue.strong, style = line)
                    dots.forEachIndexed { index, dot ->
                        val shown = ((progress * points) - index).coerceIn(0f, 1f)
                        if (shown <= 0f) return@forEachIndexed
                        val radius = 2.8.dp.toPx() * shown
                        if (index == count) {
                            drawCircle(hue.wash, radius, dot)
                            drawCircle(hue.strong, radius, dot, style = ring)
                        } else {
                            drawCircle(hue.strong, radius, dot)
                        }
                    }
                }
            },
    )
}

/** The first two senses as one paragraph; the full entry has the rest. */
internal fun compactGloss(text: String): String =
    text.split(';').take(2).joinToString(";").trim()
