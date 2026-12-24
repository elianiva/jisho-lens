package com.elianiva.jisholens.ui.components

import com.elianiva.jisholens.ui.theme.tight
import com.elianiva.jisholens.ui.theme.Sizes
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.heightIn
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Space
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elianiva.jisholens.dictionary.Glossary
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.PitchAccent
import com.elianiva.jisholens.domain.PitchShape
import com.elianiva.jisholens.domain.WordContext
import com.elianiva.jisholens.domain.LadderStep
import com.elianiva.jisholens.domain.deinflectionLadder
import com.elianiva.jisholens.domain.glossLines
import com.elianiva.jisholens.domain.grammarOf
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
 * The card that sits over a frozen screen and under a selection.
 *
 * A mono line on top tells how the word was reached. The headword follows with its reading
 * as pitch beads, small chips, and the first senses. Tapping the
 * card opens the full entry with [onExpand], and a long press runs [onLongPress], such as copying the word.
 */
@Composable
fun CompactEntryCard(
    entry: Entry,
    onExpand: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onKanji: ((Char) -> Unit)? = null,
    note: String = "",
    onEditNote: (() -> Unit)? = null,
    expandDescription: String = "Open the full entry",
    page: Pair<Int, Int>? = null,
    onLongPress: (() -> Unit)? = null,
    longPressLabel: String? = null,
    context: WordContext? = null,
    actions: (@Composable () -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val palette = MaterialTheme.palette
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val senses = remember(entry) { glossLines(entry.glossary) }
    val phrase = remember(entry) { deinflectionPhrase(entry.deinflectionReasons, senses.firstOrNull()) }
    // The card must leave the tapped line in sight, so a short screen gets less of the entry.
    val short = LocalWindowInfo.current.containerSize.height < with(LocalDensity.current) { SHORT_SCREEN.toPx() }
    val ladder = remember(entry, short) {
        if (short) emptyList() else deinflectionLadder(entry.deinflectionReasons, entry.deinflectionForms, senses.firstOrNull())
    }
    Column(
        modifier
            .fillMaxWidth()
            .sharedEntryCard(entry)
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, lift = LocalCardLift.current)
            .combinedClickable(
                enabled = onExpand != null,
                onClickLabel = expandDescription,
                onLongClickLabel = longPressLabel,
                onLongClick = onLongPress?.let { press ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        press()
                    }
                },
                onClick = { onExpand?.invoke() },
            )
            .padding(Space.card),
    ) {
        val reached = entry.deinflection?.takeIf { ladder.isEmpty() }
        if (reached != null || page != null) {
            Row(Modifier.fillMaxWidth().padding(bottom = Space.sm), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    if (reached != null) ReachedChain(reached, phrase?.steps.orEmpty())
                }
                if (page != null) PageDots(count = page.second, selected = page.first)
            }
        }
        // A long reading moves under the headword instead of squeezing it to nothing.
        FlowRow(itemVerticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            val pitch = entry.pitch.firstOrNull()
            val hasRuby = entry.ruby.any { it.reading != null }
            if (onKanji != null && hasRuby) {
                RubyText(
                    // The beads under the word already spell its reading.
                    segments = if (pitch != null) entry.ruby.map { it.copy(reading = null) } else entry.ruby,
                    baseStyle = MaterialTheme.typography.displayMediumEmphasized.headword,
                    readingStyle = MaterialTheme.typography.labelMedium,
                    readingColor = muted,
                    onKanji = onKanji,
                    modifier = Modifier.sharedEntryWord(entry).jellyIn(entry.expression),
                )
            } else {
                Text(
                    text = entry.expression,
                    style = MaterialTheme.typography.displayMediumEmphasized.headword.tight,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.sharedEntryWord(entry).jellyIn(entry.expression),
                )
                if (pitch == null && entry.reading.isNotBlank() && entry.reading != entry.expression) {
                    Text(
                        text = entry.reading,
                        style = MaterialTheme.typography.titleSmall.copy(localeList = JapaneseLocale),
                        color = muted,
                        modifier = Modifier.padding(bottom = Space.sm),
                    )
                }
            }
        }
        val pitch = entry.pitch.firstOrNull()
        if (pitch != null) PitchBeads(pitch, entry.reading, Modifier.padding(top = Space.md, bottom = Space.xs))
        EntryChips(entry, pitch, Modifier.padding(top = Space.sm))
        GrammarChips(entry, Modifier.padding(top = Space.sm))
        if (ladder.isNotEmpty()) InflectionLadder(ladder, Modifier.padding(top = Space.lg))
        if (senses.isNotEmpty()) FirstSenses(senses, if (short) 1 else 2, Modifier.padding(top = if (ladder.isEmpty()) Space.md else Space.lg))
        if (ladder.isEmpty()) phrase?.meaning?.let { meaning ->
            Text(
                text = "“$meaning”",
                modifier = Modifier.padding(top = Space.xxs),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
        }
        if (note.isNotBlank()) {
            Row(
                modifier = Modifier
                    .padding(top = Space.md)
                    .clip(RoundedCornerShape(Radius.nested))
                    .background(palette.sun.wash)
                    .then(if (onEditNote != null) Modifier.clickable(onClickLabel = "Edit the note", onClick = onEditNote) else Modifier)
                    .padding(horizontal = Space.md, vertical = Space.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                Icon(Icons.AutoMirrored.Rounded.StickyNote2, null, Modifier.size(Sizes.iconSm), tint = palette.sun.strong)
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Without a sentence the reminder has nothing to recall, so only the full entry counts it.
        LocalWordStudy.current?.earlier(entry, context)?.takeIf { !short && it.context != null }?.let { meeting ->
            EarlierMeetingCard(meeting, Modifier.padding(top = Space.md))
        }
        if (actions != null) Box(Modifier.padding(top = Space.lg)) { actions() }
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
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        jlpt?.let { Chip("JLPT N$it", palette.lime) }
        pattern?.let { (name, hue) -> Chip(name.replaceFirstChar(Char::uppercase), hue) }
        entry.frequency?.let { rank ->
            InfoPill(
                "%,d".format(rank.toLong()),
                Modifier.semantics(mergeDescendants = true) { contentDescription = "Frequency rank ${rank.toLong()}" },
                icon = Icons.AutoMirrored.Rounded.TrendingUp,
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
            .heightIn(min = Sizes.chip)
            .wrapContentHeight()
            .padding(horizontal = Space.md),
        style = MaterialTheme.typography.labelMediumEmphasized,
        color = hue.strong,
    )
}

/**
 * The word's grammar as the reader meets it: the kana a verb's ending moves through, the
 * する and の a noun takes, and を or が for its object. Every chip is mint, the part-of-speech
 * hue of the full entry.
 */
@Composable
internal fun GrammarChips(entry: Entry, modifier: Modifier = Modifier) {
    val grammar = remember(entry) {
        grammarOf(Glossary.partOfSpeechTags(entry.glossary.toString()) + entry.tags.map { it.name }, entry.reading)
    }
    if (grammar.isEmpty) return
    val mint = MaterialTheme.palette.mint
    val style = MaterialTheme.typography.labelMediumEmphasized.copy(localeList = JapaneseLocale)
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (grammar.endings.isNotEmpty()) {
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(mint.wash)
                    .semantics(mergeDescendants = true) { contentDescription = if (grammar.godan) "Godan verb" else "Ichidan verb" }
                    .heightIn(min = Sizes.chip)
                    .padding(start = Space.md, end = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.xxs),
            ) {
                Text(if (grammar.godan) "五段" else "一段", Modifier.padding(end = Space.xs), style = style, color = mint.strong)
                grammar.endings.forEach { kana ->
                    val on = kana == grammar.ending
                    Text(
                        kana.toString(),
                        Modifier
                            .size(20.dp, 22.dp)
                            .clip(RoundedCornerShape(Radius.xs))
                            .background(if (on) mint.strong else MaterialTheme.colorScheme.surfaceContainerLow)
                            .wrapContentSize(),
                        style = style,
                        color = if (on) MaterialTheme.colorScheme.surfaceContainerLow else mint.strong,
                    )
                }
            }
        }
        if (grammar.noun) GrammarChip(AnnotatedString("名詞"), MaterialTheme.palette.faint, MaterialTheme.colorScheme.onSurface, "Noun")
        grammar.forms.forEach { form ->
            val text = buildAnnotatedString {
                append(entry.expression)
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(form) }
                if (form != "する") append("〜")
            }
            GrammarChip(text, mint.wash, mint.strong)
        }
        grammar.particles.forEach { particle ->
            val transitive = particle == 'を'
            val text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(particle) }
                append(if (transitive) "  takes an object" else "  no object")
            }
            GrammarChip(text, mint.wash, mint.strong, if (transitive) "Transitive, takes an object with を" else "Intransitive, no object")
        }
    }
}

@Composable
private fun GrammarChip(text: AnnotatedString, container: Color, content: Color, description: String? = null) {
    Text(
        text = text,
        modifier = Modifier
            .clip(CircleShape)
            .background(container)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .heightIn(min = Sizes.chip)
            .wrapContentHeight()
            .padding(horizontal = Space.md),
        style = MaterialTheme.typography.labelMediumEmphasized.copy(localeList = JapaneseLocale),
        color = content,
    )
}

/** `jlpt-n4`, `JLPT N4`, or `N4` as a level, and anything else as null. */
internal fun jlptLevel(tag: String): Int? =
    JlptTag.find(tag.trim())?.groupValues?.get(1)?.toInt()

private val JlptTag = Regex("""(?i)^(?:jlpt[\s_-]?)?n([1-5])$""")

/**
 * The reading as one bead per mora. High beads are lemon and sit a step up, so the pitch reads
 * as a shape. A small bead at the end is the particle, for the patterns that only differ there.
 * The beads drop in one after another when the word changes.
 */
@Composable
fun PitchBeads(
    accent: PitchAccent,
    fallbackReading: String,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
    low: Color = MaterialTheme.palette.faint,
) {
    val palette = MaterialTheme.palette
    val reading = accent.reading.ifBlank { fallbackReading }
    // Counted in hiragana, shown in the script the reading is written in.
    val morae = remember(reading) {
        var at = 0
        morae(reading).map { mora -> reading.substring(at, at + mora.length).also { at += mora.length } }
    }
    val count = morae.size
    if (count == 0) return
    val shape = accent.shape(count)
    val motion = LocalDecorativeMotion.current
    val drop = remember(accent, reading) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(accent, reading) { drop.animateTo(1f, tween(320 + 60 * count, easing = LinearEasing)) }
    val step = size / 3
    // Each bead starts a little after the one before, overshoots, and settles.
    fun Modifier.bead(index: Int, high: Boolean) = this
        .padding(top = if (high) 0.dp else step, bottom = if (high) step else 0.dp)
        .graphicsLayer {
            val t = ((drop.value * (count + 4) - index) / 4f).coerceIn(0f, 1f)
            val eased = 1f - (1f - t) * (1f - t) * (1f - 2.2f * t)
            alpha = (t * 3f).coerceAtMost(1f)
            scaleX = eased
            scaleY = eased
            translationY = (1f - eased) * step.toPx()
        }
    FlowRow(
        modifier.clearAndSetSemantics { contentDescription = "$reading, pitch accent ${accent.label(count)}" },
        horizontalArrangement = Arrangement.spacedBy(size / 9),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        morae.forEachIndexed { index, mora ->
            val high = accent.isHigh(index + 1, count)
            Box(
                Modifier.bead(index, high).size(size).clip(CircleShape).background(if (high) palette.lemon else low),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = mora,
                    // Two kana in one bead, such as きゃ, are set smaller.
                    style = MaterialTheme.typography.titleSmallEmphasized.headword.tight.copy(
                        fontSize = with(LocalDensity.current) { (size * if (mora.length > 1) 0.38f else 0.54f).toSp() },
                        letterSpacing = 0.sp,
                    ),
                    color = if (high) palette.onCandy else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        if (shape == PitchShape.Odaka || shape == PitchShape.Heiban) {
            val high = shape == PitchShape.Heiban
            Box(Modifier.bead(count, high).height(size), contentAlignment = Alignment.Center) {
                Box(Modifier.size(size / 3).clip(CircleShape).background(if (high) palette.lemon else low))
            }
        }
    }
}

/**
 * How the word on the page was built, read from the outside in: the outer box is the word on
 * the page and what it means, and each rule, under an arrow, opens one box further in, down to
 * the dictionary form in the middle. Each box is one shade deeper than the one around it.
 */
@Composable
private fun InflectionLadder(steps: List<LadderStep>, modifier: Modifier = Modifier) {
    val lilac = MaterialTheme.palette.lilac
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val fills = listOf(
        card,
        lerp(lilac.wash, card, 0.55f),
        lilac.wash,
        lerp(lilac.wash, lilac.strong, 0.12f),
    )
    NestedStep(steps, steps.lastIndex, depth = 0, fills = fills, modifier = modifier.fillMaxWidth())
}

@Composable
private fun NestedStep(
    steps: List<LadderStep>,
    index: Int,
    depth: Int,
    fills: List<Color>,
    modifier: Modifier = Modifier,
) {
    val step = steps[index]
    val outer = depth == 0
    val lilac = MaterialTheme.palette.lilac
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val softEnding = lerp(lilac.strong, card, 0.28f)
    // Each box sits inside the last, so its corners shrink a step; the full inset would square them off.
    val shape = RoundedCornerShape((Radius.nested - Space.xs * depth).coerceAtLeast(Radius.xs))
    Column(
        modifier
            .clip(shape)
            .background(fills[depth.coerceAtMost(fills.lastIndex)])
            .then(if (outer) Modifier.border(Sizes.outline, lerp(lilac.strong, card, 0.45f), shape) else Modifier)
            .padding(Space.md),
    ) {
        val word = buildAnnotatedString {
            append(step.form.removeSuffix(step.ending))
            withStyle(SpanStyle(color = if (outer) lilac.strong else softEnding)) { append(step.ending) }
        }
        // A long meaning wraps under the word and stays right-aligned.
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = Space.xs),
            horizontalArrangement = Arrangement.spacedBy(Space.md),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = word,
                style = if (outer) {
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold).headword
                } else {
                    MaterialTheme.typography.bodyMedium.headword
                },
            )
            step.meaning?.let { meaning ->
                Text(
                    text = meaning,
                    modifier = Modifier.weight(1f),
                    style = if (outer) MaterialTheme.typography.titleMediumEmphasized else MaterialTheme.typography.bodyMedium,
                    color = if (outer) MaterialTheme.colorScheme.onSurface else muted,
                    textAlign = TextAlign.End,
                )
            }
        }
        if (step.rule != null) {
            // The rule this box added; the box inside is the word before it.
            Row(
                modifier = Modifier.padding(start = Space.xs, end = Space.xs, top = Space.xxs, bottom = Space.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                Icon(Icons.Rounded.ArrowDownward, null, Modifier.size(12.dp), tint = softEnding)
                Text(
                    text = step.rule,
                    style = MaterialTheme.typography.labelMedium,
                    color = lerp(lilac.strong, muted, 0.35f),
                    maxLines = 1,
                )
            }
            NestedStep(steps, index - 1, depth + 1, fills, Modifier.fillMaxWidth())
        }
    }
}

/** The first [count] senses, one line each with the lead gloss bold, then a count of the rest. */
@Composable
private fun FirstSenses(senses: List<String>, count: Int, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        senses.take(count).forEachIndexed { index, sense ->
            val split = leadGlossEnd(sense)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(28.dp)) {
                    Text(
                        "${index + 1}",
                        modifier = Modifier.size(20.dp).clip(CircleShape).background(MaterialTheme.palette.mint.wash).wrapContentSize(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.palette.mint.strong,
                    )
                }
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(sense.substring(0, split)) }
                        withStyle(SpanStyle(color = muted)) { append(sense.substring(split)) }
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val rest = senses.size - count
        if (rest > 0) {
            Text(
                text = if (rest == 1) "+1 more sense" else "+$rest more senses",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Below this window height the card would cover the line it explains. */
private val SHORT_SCREEN = 700.dp

/** Where the lead gloss of a sense ends: at its first comma outside parentheses. */
private fun leadGlossEnd(sense: String): Int {
    var depth = 0
    sense.forEachIndexed { index, char ->
        when (char) {
            '(' -> depth++
            ')' -> depth = (depth - 1).coerceAtLeast(0)
            ',' -> if (depth == 0) return index
        }
    }
    return sense.length
}
