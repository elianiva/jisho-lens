package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.dictionary.RubySegment
import com.elianiva.jisholens.domain.isKanji
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.tight

/**
 * Text with furigana set above each segment. When any segment has a reading, every one
 * reserves its line, so bases with and without a reading share one baseline. A kanji base is a link when [onKanji] is set: the
 * character opens its own detail screen.
 */
@Composable
fun RubyText(
    segments: List<RubySegment>,
    modifier: Modifier = Modifier,
    baseStyle: TextStyle = MaterialTheme.typography.headlineMedium,
    readingStyle: TextStyle = MaterialTheme.typography.labelMedium,
    readingColor: Color = MaterialTheme.colorScheme.primary,
    onKanji: ((String) -> Unit)? = null,
) {
    if (segments.isEmpty()) return
    val read = segments.any { it.reading != null }
    val description = segments.joinToString("") { it.text } +
        segments.mapNotNull { it.reading }.joinToString("", prefix = "、")
    FlowRow(
        // Links need their own semantics to stay reachable; without them one spoken word is enough.
        modifier = if (onKanji == null) {
            modifier.clearAndSetSemantics { contentDescription = description }
        } else {
            modifier
        },
        horizontalArrangement = Arrangement.Start,
        verticalArrangement = Arrangement.Bottom,
    ) {
        for (segment in segments) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Both lines are cut to their glyphs, so the reading sits just above its kanji.
                if (read) Text(
                    text = segment.reading ?: " ",
                    style = readingStyle.tight.copy(localeList = JapaneseLocale),
                    color = readingColor,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                )
                val base = if (onKanji == null) {
                    AnnotatedString(segment.text)
                } else {
                    annotatedKanji(segment.text, onKanji)
                }
                Text(
                    text = base,
                    style = baseStyle.tight.copy(localeList = JapaneseLocale),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** One clickable link per kanji, with a thin underline as the only mark of the tap, unless the caller draws its own. */
internal fun annotatedKanji(text: String, onKanji: (String) -> Unit, underline: Boolean = true): AnnotatedString = buildAnnotatedString {
    text.codePoints().forEach { codePoint ->
        val character = String(Character.toChars(codePoint))
        if (isKanji(codePoint)) {
            withLink(
                LinkAnnotation.Clickable(
                    tag = "kanji:$character",
                    styles = TextLinkStyles(style = SpanStyle(textDecoration = if (underline) TextDecoration.Underline else TextDecoration.None)),
                    linkInteractionListener = { onKanji(character) },
                ),
            ) {
                append(character)
            }
        } else {
            append(character)
        }
    }
}

/**
 * A round-cornered block of [color] behind the characters from [start] to [end], one per line
 * when they wrap. [layout] is the text's own, once it has been laid out.
 */
fun Modifier.highlight(layout: TextLayoutResult?, start: Int, end: Int, color: Color): Modifier = drawBehind {
    val text = layout ?: return@drawBehind
    val from = start.coerceIn(0, text.layoutInput.text.length)
    val to = end.coerceIn(from, text.layoutInput.text.length)
    if (from == to) return@drawBehind
    val pad = 3.dp.toPx()
    for (line in text.getLineForOffset(from)..text.getLineForOffset(to - 1)) {
        val first = maxOf(from, text.getLineStart(line))
        val last = minOf(to, text.getLineEnd(line)) - 1
        if (last < first) continue
        val left = text.getBoundingBox(first).left
        val right = text.getBoundingBox(last).right
        // The glyphs, not the line, so a tall line keeps air between two highlights.
        val glyphs = text.layoutInput.style.fontSize.toPx() * 1.24f
        val middle = (text.getLineTop(line) + text.getLineBottom(line)) / 2
        drawRoundRect(
            color = color,
            topLeft = Offset(left - pad, middle - glyphs / 2),
            size = Size(right - left + pad * 2, glyphs),
            cornerRadius = CornerRadius(8.dp.toPx()),
        )
    }
}
