package com.elianiva.jisholens.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.elianiva.jisholens.domain.WordMemory
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.headword
import com.elianiva.jisholens.ui.theme.palette

/**
 * Asks for one looked-up word at a time, in the sentence it was met in. The meaning stays
 * hidden until the reader has tried, because recalling a word is what makes it stick, and then
 * shows either way, so a wrong guess is put right at once.
 */
@Composable
fun RecallCard(
    queue: List<WordMemory>,
    onAnswer: (WordMemory, remembered: Boolean) -> Unit,
    onOpenWord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The last word stays drawn while the card closes behind it.
    var last by remember { mutableStateOf(queue.firstOrNull()) }
    queue.firstOrNull()?.let { last = it }
    val word = last ?: return
    AnimatedVisibility(queue.isNotEmpty(), modifier, exit = fadeOut() + shrinkVertically()) {
        Column(
            Modifier
                .fillMaxWidth()
                .sheetCard(MaterialTheme.palette.berry.wash, shape = RoundedCornerShape(Radius.lg))
                .padding(top = Space.lg, bottom = Space.lg),
        ) {
            SectionHeader("Remember this?", Modifier.padding(horizontal = Space.card), count = queue.size, countHue = MaterialTheme.palette.sun)
            AnimatedContent(
                targetState = word,
                contentKey = { it.key },
                transitionSpec = {
                    (slideInHorizontally { it / 3 } + fadeIn())
                        .togetherWith(slideOutHorizontally { -it / 3 } + fadeOut())
                        .using(SizeTransform(clip = false))
                },
                label = "recall",
            ) { shown ->
                RecallQuestion(shown, onAnswer = { onAnswer(shown, it) }, onOpenWord = { onOpenWord(shown.expression) })
            }
        }
    }
}

@Composable
private fun RecallQuestion(word: WordMemory, onAnswer: (Boolean) -> Unit, onOpenWord: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    var revealed by rememberSaveable(word.key) { mutableStateOf(false) }
    // A second tap while the card slides away must not answer twice.
    var answered by rememberSaveable(word.key) { mutableStateOf(false) }
    fun answer(remembered: Boolean) {
        if (answered) return
        answered = true
        haptic.performHapticFeedback(if (remembered) HapticFeedbackType.Confirm else HapticFeedbackType.SegmentTick)
        onAnswer(remembered)
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg)) {
        val context = word.contexts.firstOrNull()
        var layout by remember(word.key) { mutableStateOf<TextLayoutResult?>(null) }
        if (context != null) {
            Text(
                text = context.marked(SpanStyle(color = MaterialTheme.palette.onCandy)),
                modifier = Modifier
                    .padding(horizontal = Space.sm, vertical = Space.xs)
                    .highlight(layout, context.start, context.end, MaterialTheme.palette.lemon),
                style = MaterialTheme.typography.headlineSmallEmphasized.headword.copy(lineHeight = 42.sp),
                onTextLayout = { layout = it },
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text(
                text = word.expression,
                modifier = Modifier.padding(horizontal = Space.sm, vertical = Space.xs),
                style = MaterialTheme.typography.displaySmallEmphasized.headword,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AnimatedVisibility(revealed, enter = fadeIn() + expandVertically()) {
            Row(
                Modifier.fillMaxWidth().padding(start = Space.sm, top = Space.md, end = Space.sm).clickable(onClickLabel = "Look up ${word.expression}", onClick = onOpenWord),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = listOf(word.expression, word.reading).filter(String::isNotBlank).distinct().joinToString("  "),
                        style = MaterialTheme.typography.titleMediumEmphasized.headword,
                    )
                    Text(word.gloss, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = Space.lg), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            if (revealed) {
                PillButton("Forgot", onClick = { answer(false) }, modifier = Modifier.weight(1f), quiet = MaterialTheme.colorScheme.surface)
                PillButton("Got it", onClick = { answer(true) }, modifier = Modifier.weight(1f), main = true)
            } else {
                PillButton("Show meaning", onClick = { revealed = true }, modifier = Modifier.weight(1f), main = true)
            }
        }
    }
}
