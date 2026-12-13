package com.elianiva.jisholens.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import com.elianiva.jisholens.ui.theme.Sizes
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Space
import androidx.compose.material.icons.rounded.Lightbulb
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.elianiva.jisholens.ui.theme.palette
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Body text for definitions: large enough to read a dense gloss, and pinned to Japanese glyphs. */
@Composable
private fun glossaryStyle(): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(localeList = JapaneseLocale)

private val blockTags = setOf(
    "ul", "ol", "li", "div", "p", "table", "thead", "tbody", "tfoot", "tr", "td", "th",
    "details", "summary", "img",
)

/**
 * Renders the small structured-content subset that dictionaries use in
 * practice. Unknown tags fall back to their content, and unknown style keys are
 * ignored rather than dropped as text.
 */
@Composable
fun GlossaryContent(
    element: JsonElement,
    dictionaryId: Long,
    loadMedia: suspend (Long, String) -> ByteArray?,
    onQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (element) {
        JsonNull -> Unit
        is JsonArray -> {
            // Both walk the whole subtree, so they run once per glossary, not on every
            // recomposition of a card that scrolls back into view.
            val groups = remember(element) { if (element.any(::isBlock)) grouped(element) else null }
            if (isPillRun(element)) {
                PillRow(element, modifier)
            } else if (groups != null) {
                Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    groups.forEach { child ->
                        GlossaryContent(child, dictionaryId, loadMedia, onQuery)
                    }
                }
            } else {
                val query by rememberUpdatedState(onQuery)
                val linkColor = MaterialTheme.colorScheme.primary
                val text = remember(element, linkColor) { inline(element, { query(it) }, linkColor) }
                if (text.hasStringAnnotations(RUBY, 0, text.length)) {
                    FuriganaText(text, modifier)
                } else {
                    Text(
                        text = text,
                        modifier = modifier,
                        style = glossaryStyle(),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        is JsonObject -> BlockElement(element, dictionaryId, loadMedia, onQuery, modifier)
        is JsonPrimitive -> Text(
            text = element.contentOrNull.orEmpty(),
            modifier = modifier,
            style = glossaryStyle(),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Marks a ruby base in inline text; the annotation holds its reading. */
private const val RUBY = "ruby"

/**
 * Inline text with furigana over its ruby bases. The lines are set tall with the glyphs at the
 * bottom, and each reading is drawn centered in the room above its base, so the sentence still
 * wraps, links, and styles like any other text.
 */
@Composable
private fun FuriganaText(text: AnnotatedString, modifier: Modifier) {
    val base = glossaryStyle()
    val style = base.copy(
        lineHeight = base.fontSize * 1.8f,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Bottom, LineHeightStyle.Trim.None),
    )
    val readingStyle = base.copy(
        fontSize = base.fontSize * 0.55f,
        lineHeight = TextUnit.Unspecified,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val measurer = rememberTextMeasurer()
    val rubies = remember(text) { text.getStringAnnotations(RUBY, 0, text.length) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = text,
        modifier = modifier.drawWithContent {
            drawContent()
            val result = layout ?: return@drawWithContent
            val glyphTop = base.fontSize.toPx() * 0.9f
            // Where the last reading on each line ends, so a reading wider than its kanji, such as
            // しょう over 商, pushes the next one right instead of overlapping it.
            var lastLine = -1
            var lastRight = Float.NEGATIVE_INFINITY
            for (ruby in rubies) {
                // A base that wraps keeps its reading over the part on the first line.
                val line = result.getLineForOffset(ruby.start)
                val last = minOf(ruby.end, result.getLineEnd(line, visibleEnd = true)) - 1
                if (last < ruby.start) continue
                val left = result.getBoundingBox(ruby.start).left
                val right = result.getBoundingBox(last).right
                val reading = measurer.measure(ruby.item, readingStyle, softWrap = false)
                val top = result.getLineBaseline(line) - glyphTop - reading.size.height
                if (line != lastLine) lastRight = Float.NEGATIVE_INFINITY
                val x = maxOf((left + right - reading.size.width) / 2f, lastRight + Space.xxs.toPx())
                drawText(reading, topLeft = Offset(x, top))
                lastLine = line
                lastRight = x + reading.size.width
            }
        },
        style = style,
        color = MaterialTheme.colorScheme.onSurface,
        onTextLayout = { layout = it },
    )
}

/**
 * One piece of a glossary in a lazy list: a block with no blocks left to split inside it.
 * [indent] is the room the lists around it take, [markers] are the sense numbers and bullets
 * that start on this row, each with its width, and [top] is the space above it.
 */
class GlossaryRow(
    val element: JsonElement,
    val indent: Dp,
    val markers: List<Pair<String, Dp>>,
    val top: Dp,
)

/**
 * Splits a glossary into the rows a lazy list shows one by one. Lists and the containers
 * around them are opened up; a run of inline text, a row of pills, a note, an example, a
 * cross-reference, a table, or an image is one row.
 */
fun glossaryRows(glossary: JsonElement): List<GlossaryRow> = buildList {
    // [start] is where this content begins, [lead] are the markers that sit just before it,
    // and [top] is the space above its first row.
    fun split(element: JsonElement, start: Dp, lead: List<Pair<String, Dp>>, top: Dp) {
        val tag = (element as? JsonObject)?.let(::tagOf)
        val role = (element as? JsonObject)?.let(::roleOf)
        when {
            element is JsonArray && !isPillRun(element) && element.any(::isBlock) ->
                grouped(element).forEachIndexed { index, child ->
                    split(child, start, if (index == 0) lead else emptyList(), if (index == 0) top else ROW_GAP)
                }
            role == "sense-groups" ->
                childrenOf((element as JsonObject)["content"]).forEachIndexed { index, child ->
                    val content = (child as? JsonObject)?.get("content") ?: child
                    split(content, start, if (index == 0) lead else emptyList(), if (index == 0) top else GROUP_GAP)
                }
            (tag == "ul" || tag == "ol") && role !in LEAF_ROLES -> {
                val items = childrenOf((element as JsonObject)["content"])
                // A top-level list takes the coin's column either way, so every dictionary's glosses share one keyline.
                val width = if (tag == "ol" || start == 0.dp) BADGE_WIDTH else BULLET_WIDTH
                items.forEachIndexed { index, child ->
                    val marker = (if (tag == "ol") senseNumber(child, index) else BULLET) to width
                    val content = (child as? JsonObject)?.get("content") ?: child
                    split(
                        content,
                        start + width,
                        (if (index == 0) lead else emptyList()) + marker,
                        if (index == 0) top else if (tag == "ol") SENSE_GAP else ROW_GAP,
                    )
                }
            }
            element is JsonObject && role !in LEAF_ROLES && tag !in setOf("table", "img", "ruby") &&
                element["content"]?.let(::isBlock) == true ->
                split(element["content"]!!, start, lead, top)
            else -> add(GlossaryRow(element, start - lead.fold(0.dp) { sum, (_, width) -> sum + width }, lead, top))
        }
    }
    split(glossary, 0.dp, emptyList(), 0.dp)
}

private val ROW_GAP = Space.sm
private val SENSE_GAP = Space.lg
private val GROUP_GAP = Space.xxxl
private val BADGE_WIDTH = Sizes.coin + Space.md
private val BULLET_WIDTH = Space.lg

/** How many lists wrap the current one, so only a top-level list lines up with the sense coins. */
private val LocalListDepth = compositionLocalOf { 0 }
private const val BULLET = "\u2022"

/** Elements that draw themselves as one piece, instead of as the blocks inside them. */
private val LEAF_ROLES = setOf("glossary", "sense-note", "example-sentence", "xref")

/** One row from [glossaryRows]: its markers, then its content. */
@Composable
fun GlossaryRowContent(
    row: GlossaryRow,
    dictionaryId: Long,
    loadMedia: suspend (Long, String) -> ByteArray?,
    onQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier) {
        Spacer(Modifier.width(row.indent))
        row.markers.forEach { (marker, width) -> ListMarker(marker, Modifier.width(width), wide = width == BADGE_WIDTH) }
        GlossaryContent(row.element, dictionaryId, loadMedia, onQuery, Modifier.weight(1f))
    }
}

/** A sense number on a mint coin, or a small bullet. */
@Composable
private fun ListMarker(marker: String, modifier: Modifier, wide: Boolean = marker != BULLET) {
    Box(modifier.padding(top = 1.dp)) {
        if (marker == BULLET) {
            Box(
                Modifier
                    // In the coin's column, the dot sits where the coin's center would be.
                    .padding(start = if (wide) (Sizes.coin - 5.dp) / 2 else Space.xxs, top = Space.md)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.palette.mint.strong.copy(alpha = 0.6f)),
            )
        } else {
            Box(
                Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.palette.mint.wash),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = marker,
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.palette.mint.strong,
                )
            }
        }
    }
}

/** Part of speech, usage, field, and dialect labels as pills, each kind in its own hue. */
@Composable
private fun PillRow(pills: JsonArray, modifier: Modifier) {
    val palette = MaterialTheme.palette
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        pills.forEach { pill ->
            val label = plainText(pill).trim()
            if (label.isEmpty()) return@forEach
            if (!isPill(pill)) {
                Text(
                    text = label,
                    modifier = Modifier.align(Alignment.CenterVertically),
                    style = MaterialTheme.typography.labelLarge.copy(localeList = JapaneseLocale),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@forEach
            }
            val hue = when ((pill as? JsonObject)?.let(::roleOf)) {
                "part-of-speech-info" -> palette.mint
                "misc-info" -> palette.sun
                "field-info" -> palette.sky
                "dialect-info" -> palette.lilac
                else -> palette.berry
            }
            val title = ((pill as? JsonObject)?.get("title") as? JsonPrimitive)?.contentOrNull
            Text(
                text = label,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(hue.wash)
                    .then(if (title != null) Modifier.semantics { contentDescription = title } else Modifier)
                    .padding(horizontal = Space.md, vertical = Space.xs),
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = hue.strong,
            )
        }
    }
}

/** A sense note: a small sun label and the note beside it. */
@Composable
private fun NoteCallout(element: JsonObject, onQuery: (String) -> Unit, modifier: Modifier) {
    val sun = MaterialTheme.palette.sun
    val linkColor = MaterialTheme.colorScheme.primary
    val body = remember(element, linkColor) { inline(findRole(element, "sense-note-content") ?: element, onQuery, linkColor) }
    Row(
        modifier
            .clip(RoundedCornerShape(Radius.nested))
            .background(sun.wash.copy(alpha = 0.7f))
            .padding(horizontal = Space.md, vertical = Space.sm),
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Icon(Icons.Rounded.Lightbulb, contentDescription = "Note", modifier = Modifier.padding(top = 1.dp).size(18.dp), tint = sun.strong)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** An example on a lilac card: the Japanese with furigana and the keyword marked, then its English. */
@Composable
private fun ExampleSentence(
    element: JsonObject,
    dictionaryId: Long,
    loadMedia: suspend (Long, String) -> ByteArray?,
    onQuery: (String) -> Unit,
    modifier: Modifier,
) {
    val lilac = MaterialTheme.palette.lilac
    val linkColor = MaterialTheme.colorScheme.primary
    val japanese = findRole(element, "example-sentence-a")
    val english = remember(element, linkColor) {
        findRole(element, "example-sentence-b")?.let { inline(it, onQuery, linkColor) }
    }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.nested))
            .background(lilac.wash.copy(alpha = 0.55f))
            .padding(start = Space.lg, top = Space.sm, end = Space.lg, bottom = Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        if (japanese != null) GlossaryContent(japanese, dictionaryId, loadMedia, onQuery)
        if (english != null && english.isNotBlank()) {
            Text(english, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A cross-reference: an arrow, the linked word, and what that sense of it means. */
@Composable
private fun CrossReference(element: JsonObject, onQuery: (String) -> Unit, modifier: Modifier) {
    val linkColor = MaterialTheme.colorScheme.primary
    val word = remember(element, linkColor) { findRole(element, "xref-content")?.let { inline(it, onQuery, linkColor) } }
    val gloss = remember(element) { findRole(element, "xref-glossary")?.let { plainText(it).trim() } }
    Row(
        modifier
            .clip(RoundedCornerShape(Radius.nested))
            .border(Sizes.outline, MaterialTheme.palette.faint, RoundedCornerShape(Radius.nested))
            .padding(horizontal = Space.md, vertical = Space.sm),
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Icon(
            Icons.Rounded.SubdirectoryArrowRight,
            contentDescription = "See also",
            modifier = Modifier.padding(top = Space.xxs).size(18.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
            if (word != null) Text(word, style = glossaryStyle())
            if (!gloss.isNullOrEmpty()) {
                Text(gloss, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun BlockElement(
    element: JsonObject,
    dictionaryId: Long,
    loadMedia: suspend (Long, String) -> ByteArray?,
    onQuery: (String) -> Unit,
    modifier: Modifier,
) {
    val tag = tagOf(element)
    val content = element["content"]
    when (roleOf(element)) {
        "example-sentence" -> return ExampleSentence(element, dictionaryId, loadMedia, onQuery, modifier)
        "sense-note" -> return NoteCallout(element, onQuery, modifier)
        "xref" -> return CrossReference(element, onQuery, modifier)
        "glossary" -> return GlossaryContent(JsonArray(listOf(element)), dictionaryId, loadMedia, onQuery, modifier)
        "attribution" -> return Text(
            text = remember(element) { plainText(element).trim() },
            modifier = modifier.padding(top = Space.sm),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        "sense-groups" -> return Column(modifier, verticalArrangement = Arrangement.spacedBy(GROUP_GAP)) {
            childrenOf(content).forEach { child ->
                GlossaryContent((child as? JsonObject)?.get("content") ?: child, dictionaryId, loadMedia, onQuery)
            }
        }
    }
    when (tag) {
        "ul", "ol" -> {
            val depth = LocalListDepth.current
            val wide = tag == "ol" || depth == 0
            Column(modifier, verticalArrangement = Arrangement.spacedBy(if (tag == "ol") SENSE_GAP else ROW_GAP)) {
                childrenOf(content).forEachIndexed { index, child ->
                    val item = child as? JsonObject
                    Row(modifier = Modifier.fillMaxWidth()) {
                        ListMarker(
                            if (tag == "ol") senseNumber(child, index) else BULLET,
                            Modifier.width(if (wide) BADGE_WIDTH else BULLET_WIDTH),
                            wide = wide,
                        )
                        CompositionLocalProvider(LocalListDepth provides depth + 1) {
                            GlossaryContent(
                                element = item?.get("content") ?: child,
                                dictionaryId = dictionaryId,
                                loadMedia = loadMedia,
                                onQuery = onQuery,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
        "li" -> GlossaryContent(
            element = content ?: JsonNull,
            dictionaryId = dictionaryId,
            loadMedia = loadMedia,
            onQuery = onQuery,
            modifier = modifier,
        )
        "table" -> TableElement(element, dictionaryId, loadMedia, onQuery, modifier)
        "img" -> DictionaryImage(element, dictionaryId, loadMedia, modifier)
        "ruby" -> {
            val segments = rubySegments(element)
            RubyText(
                segments = segments,
                modifier = modifier,
                baseStyle = glossaryStyle(),
                readingStyle = MaterialTheme.typography.labelSmall,
            )
        }
        "details" -> {
            Column(modifier) {
                childrenOf(content).forEach { child ->
                    GlossaryContent(child, dictionaryId, loadMedia, onQuery)
                }
            }
        }
        else -> {
            if (content != null) {
                GlossaryContent(content, dictionaryId, loadMedia, onQuery, modifier)
            }
        }
    }
}

@Composable
private fun TableElement(
    element: JsonObject,
    dictionaryId: Long,
    loadMedia: suspend (Long, String) -> ByteArray?,
    onQuery: (String) -> Unit,
    modifier: Modifier,
) {
    val rows = remember(element) { withSenseMarks(childrenOf(element["content"])) }
    Column(
        modifier
            .clip(RoundedCornerShape(Radius.nested))
            .border(Sizes.outline, MaterialTheme.palette.faint, RoundedCornerShape(Radius.nested))
            .padding(horizontal = Space.md, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        // A row under a cell that spans rows starts one column in, so it lines up under its header.
        val widest = rows.maxOfOrNull { childrenOf((it as? JsonObject)?.get("content")).size } ?: 0
        rows.forEach { row ->
            val cells = childrenOf((row as? JsonObject)?.get("content"))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                repeat(widest - cells.size) { Spacer(Modifier.weight(1f)) }
                cells.forEach { cell ->
                    // Every cell holds its column, even an empty corner.
                    Box(Modifier.weight(1f).padding(end = Space.xs)) {
                        val mark = (cell as? JsonObject)?.let(::formMark)
                        if (mark != null) {
                            Text(mark, style = glossaryStyle(), color = MaterialTheme.palette.mint.strong)
                        } else {
                            GlossaryContent(
                                element = (cell as? JsonObject)?.get("content") ?: cell,
                                dictionaryId = dictionaryId,
                                loadMedia = loadMedia,
                                onQuery = onQuery,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DictionaryImage(
    element: JsonObject,
    dictionaryId: Long,
    loadMedia: suspend (Long, String) -> ByteArray?,
    modifier: Modifier,
) {
    val path = (element["path"] as? JsonPrimitive)?.contentOrNull ?: return
    val bitmap by produceState<ImageBitmap?>(initialValue = null, dictionaryId, path) {
        value = withContext(Dispatchers.IO) {
            loadMedia(dictionaryId, path)?.let(::decodeForGlossary)?.asImageBitmap()
        }
    }
    bitmap?.let { image ->
        Image(
            bitmap = image,
            contentDescription = null,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp)
                .padding(vertical = Space.xs)
                .clip(RoundedCornerShape(Radius.nested)),
            contentScale = ContentScale.FillWidth,
        )
    }
}

/**
 * Decodes a dictionary image no larger than the glossary shows it: a full-width image at
 * most 220 dp tall never needs more than [MAX_IMAGE_SIDE] pixels on a side.
 */
private fun decodeForGlossary(bytes: ByteArray): android.graphics.Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= MAX_IMAGE_SIDE || bounds.outHeight / (sample * 2) >= MAX_IMAGE_SIDE) sample *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
}

private const val MAX_IMAGE_SIDE = 1080

private fun isBlock(element: JsonElement): Boolean = when (element) {
    is JsonArray -> element.any(::isBlock)
    // A list of glosses reads as one line, so it sits inline.
    is JsonObject -> roleOf(element) != "glossary" && tagOf(element) in blockTags ||
        (tagOf(element).isEmpty() && element["content"]?.let(::isBlock) == true)
    else -> false
}

/** Structured content lets `content` be one element instead of an array, so list and table code reads both. */
private fun childrenOf(content: JsonElement?): List<JsonElement> = when (content) {
    null, JsonNull -> emptyList()
    is JsonArray -> content
    else -> listOf(content)
}

/**
 * Jitendex sets the senses a form covers, ＊ or ①②, on a row of their own above the forms,
 * where they read as table content. This folds each mark onto its form, as 配る ＊.
 */
private fun withSenseMarks(rows: List<JsonElement>): List<JsonElement> {
    val marksAt = rows.indexOfFirst { (it as? JsonObject)?.let(::roleOf) == "forms-col-senses-row" }
    val formsAt = rows.indexOfFirst { (it as? JsonObject)?.let(::roleOf) == "forms-header-row" }
    if (marksAt < 0 || formsAt != marksAt + 1) return rows
    // The marks row opens with the corner cell that spans both rows; the forms row has no such cell.
    val marks = childrenOf((rows[marksAt] as JsonObject)["content"]).drop(1).map { plainText(it).trim() }
    val forms = childrenOf((rows[formsAt] as JsonObject)["content"])
    val corner = JsonObject(mapOf("tag" to JsonPrimitive("th")))
    val merged = listOf(corner) + forms.mapIndexed { index, cell ->
        val mark = marks.getOrNull(index).orEmpty()
        if (cell !is JsonObject || mark.isEmpty()) return@mapIndexed cell
        JsonObject(cell + ("content" to JsonArray(listOf(cell["content"] ?: JsonNull, JsonPrimitive(" $mark")))))
    }
    val formsRow = JsonObject((rows[formsAt] as JsonObject) + ("content" to JsonArray(merged)))
    return rows.take(marksAt) + formsRow + rows.drop(formsAt + 1)
}

/**
 * The symbol for a forms-table cell that Jitendex leaves empty and marks only by class, such
 * as a high priority form, or null for a cell with its own text.
 */
private fun formMark(cell: JsonObject): String? {
    if (plainText(cell).isNotBlank()) return null
    val kind = ((cell["data"] as? JsonObject)?.get("class") as? JsonPrimitive)?.contentOrNull ?: return null
    return when (kind) {
        "form-pri" -> "◎"
        "form-valid" -> "○"
        "form-rare" -> "▽"
        "form-old" -> "旧"
        "form-out" -> "古"
        "form-irregular" -> "✕"
        "form-search-only" -> "⌕"
        else -> null
    }
}

/** What Jitendex and the yomidevs JMdict say an element is, such as `example-sentence`. */
private fun roleOf(element: JsonObject): String? =
    ((element["data"] as? JsonObject)?.get("content") as? JsonPrimitive)?.contentOrNull

/** A label such as `particle` or `colloquial`, which the dictionaries style as a tag. */
private fun isPill(element: JsonElement): Boolean =
    element is JsonObject && ((element["data"] as? JsonObject)?.get("class") as? JsonPrimitive)?.contentOrNull == "tag"

/** A run of tags with nothing else in it but blank space and restrictions such as 〔配る only〕. */
private fun isPillRun(element: JsonArray): Boolean =
    element.any(::isPill) && element.all { isPill(it) || isRestriction(it) || (it is JsonPrimitive && it.contentOrNull.isNullOrBlank()) }

/** A note on which spellings a sense is for, which Jitendex titles and sets beside the tags. */
private fun isRestriction(element: JsonElement): Boolean =
    element is JsonObject && element["title"] != null && roleOf(element) != "glossary" && !isBlock(element)

/**
 * The number a sense shows. Jitendex numbers senses across groups with a circled digit in
 * `listStyleType`, so the first sense of a second group reads ③, not 1.
 */
private fun senseNumber(item: JsonElement, index: Int): String {
    val style = ((item as? JsonObject)?.get("style") as? JsonObject)?.get("listStyleType")
    val mark = (style as? JsonPrimitive)?.contentOrNull?.trim('"', '\'', ' ')
    val circled = mark?.singleOrNull()?.code?.minus(0x2460)
    return if (circled != null && circled in 0..19) "${circled + 1}" else "${index + 1}"
}

/** [children] with each stretch of inline pieces between blocks gathered into one array, so it reads as one line. */
private fun grouped(children: JsonArray): List<JsonElement> {
    val out = ArrayList<JsonElement>()
    val run = ArrayList<JsonElement>()
    fun flush() {
        if (run.any { !(it is JsonPrimitive && it.contentOrNull.isNullOrBlank()) }) out.add(JsonArray(run.toList()))
        run.clear()
    }
    for (child in children) if (isBlock(child)) { flush(); out.add(child) } else run.add(child)
    flush()
    return out
}

/** The first element under [element] with the given [role]. */
private fun findRole(element: JsonElement, role: String): JsonElement? = when (element) {
    is JsonArray -> element.firstNotNullOfOrNull { findRole(it, role) }
    is JsonObject -> if (roleOf(element) == role) element else findRole(element["content"] ?: JsonNull, role)
    else -> null
}

private fun tagOf(element: JsonObject): String =
    (element["tag"] as? JsonPrimitive)?.contentOrNull.orEmpty()

private fun inline(element: JsonElement, onQuery: (String) -> Unit, linkColor: Color): AnnotatedString =
    buildAnnotatedString {
    appendInline(element, onQuery, linkColor)
}

private fun AnnotatedString.Builder.appendInline(element: JsonElement, onQuery: (String) -> Unit, linkColor: Color) {
    when (element) {
        JsonNull -> Unit
        is JsonPrimitive -> append(element.contentOrNull.orEmpty())
        is JsonArray -> element.forEachIndexed { index, child ->
            // Pieces of English read as separate words, but Japanese runs together: a space
            // here would split 数分間 into 数 分 間.
            if (index > 0) {
                val before = visibleText(element[index - 1]).lastOrNull()
                val after = visibleText(child).firstOrNull()
                if (before != null && after != null && !before.isWhitespace() && !after.isWhitespace() &&
                    !(isJapanese(before) && isJapanese(after)) && before !in "([{（「『" && after !in ")]}）」』,.;:!?、。"
                ) {
                    append(' ')
                }
            }
            appendInline(child, onQuery, linkColor)
        }
        is JsonObject -> {
            val tag = tagOf(element)
            when (roleOf(element)) {
                // Footnote numbers point at sources the card does not show.
                "attribution-footnote", "reference-label" -> return
                // The glosses of one sense on one line, a mint dot between each that never starts a line.
                "glossary" -> {
                    childrenOf(element["content"]).forEachIndexed { index, item ->
                        if (index > 0) withStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Bold)) { append("\u00A0\u00A0·  ") }
                        appendInline((item as? JsonObject)?.get("content") ?: item, onQuery, linkColor)
                    }
                    return
                }
                "example-keyword" -> {
                    withStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Bold)) {
                        appendInline(element["content"] ?: JsonNull, onQuery, linkColor)
                    }
                    return
                }
            }
            when (tag) {
                "br" -> append('\n')
                "rt", "rp" -> Unit
                // The base goes in the text; FuriganaText draws the reading above it.
                "ruby" -> {
                    val children = (element["content"] as? JsonArray).orEmpty()
                    val base = children.firstOrNull { tagOf(it as? JsonObject ?: JsonObject(emptyMap())) != "rt" }
                    val reading = children.firstOrNull { tagOf(it as? JsonObject ?: JsonObject(emptyMap())) == "rt" }
                    val start = length
                    appendInline(base ?: JsonNull, onQuery, linkColor)
                    val readingText = plainText(reading ?: JsonNull).trim()
                    if (readingText.isNotEmpty() && length > start) addStringAnnotation(RUBY, readingText, start, length)
                }
                "a" -> {
                    val href = (element["href"] as? JsonPrimitive)?.contentOrNull
                    val text = inline(element["content"] ?: JsonNull, onQuery, linkColor)
                    val start = length
                    append(text)
                    if (href != null) {
                        val internal = internalQuery(href)
                        val link: LinkAnnotation = if (internal != null) {
                            LinkAnnotation.Clickable(
                                tag = href,
                                styles = linkStyles(linkColor),
                                linkInteractionListener = LinkInteractionListener { onQuery(internal) },
                            )
                        } else {
                            LinkAnnotation.Url(href, linkStyles(linkColor))
                        }
                        when (link) {
                            is LinkAnnotation.Url -> addLink(link, start, length)
                            is LinkAnnotation.Clickable -> addLink(link, start, length)
                        }
                    }
                }
                else -> {
                    applyElementStyle(element) {
                        appendInline(element["content"] ?: JsonNull, onQuery, linkColor)
                    }
                }
            }
        }
    }
}

private inline fun AnnotatedString.Builder.applyElementStyle(
    element: JsonObject,
    crossinline block: AnnotatedString.Builder.() -> Unit,
) {
    val style = element["style"] as? JsonObject
    if (style == null) {
        block()
        return
    }
    val span = SpanStyle(
        color = (style["color"] as? JsonPrimitive)?.contentOrNull
            ?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() }
            ?: Color.Unspecified,
        fontWeight = (style["fontWeight"] as? JsonPrimitive)?.contentOrNull
            ?.let { if (it == "bold" || it.toIntOrNull()?.let { weight -> weight >= 600 } == true) FontWeight.Bold else null },
        fontStyle = (style["fontStyle"] as? JsonPrimitive)?.contentOrNull
            ?.let { if (it == "italic") FontStyle.Italic else null },
        textDecoration = (style["textDecoration"] as? JsonPrimitive)?.contentOrNull
            ?.let { if (it.contains("underline")) TextDecoration.Underline else null },
    )
    withStyle(span) { block() }
}

/** Links read as bold mint words, like the example keywords, and tint while pressed. */
private fun linkStyles(color: Color): TextLinkStyles = TextLinkStyles(
    style = SpanStyle(color = color, fontWeight = FontWeight.SemiBold),
    pressedStyle = SpanStyle(color = color, fontWeight = FontWeight.SemiBold, background = color.copy(alpha = 0.14f)),
)

private fun internalQuery(href: String): String? {
    val uri = Uri.parse(href)
    return uri.getQueryParameter("query")
        ?: uri.getQueryParameter("kanji")
        ?: uri.fragment?.substringAfter("kanji=")?.takeIf { it.isNotBlank() }
}

private fun rubySegments(element: JsonObject): List<com.elianiva.jisholens.dictionary.RubySegment> {
    val children = (element["content"] as? JsonArray).orEmpty()
    val base = children.firstOrNull { tagOf(it as? JsonObject ?: JsonObject(emptyMap())) != "rt" }
    val reading = children.firstOrNull { tagOf(it as? JsonObject ?: JsonObject(emptyMap())) == "rt" }
    val baseText = plainText(base ?: JsonNull)
    val readingText = plainText(reading ?: JsonNull)
    return listOf(com.elianiva.jisholens.dictionary.RubySegment(baseText, readingText.ifBlank { null }))
}

/** Kana, kanji, and Japanese punctuation, which run together without spaces. */
private fun isJapanese(char: Char): Boolean {
    val block = Character.UnicodeBlock.of(char)
    return block == Character.UnicodeBlock.HIRAGANA ||
        block == Character.UnicodeBlock.KATAKANA ||
        block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
        block == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION ||
        block == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS
}

/** The text an inline element shows: furigana and its parentheses are left out. */
private fun visibleText(element: JsonElement): String = when (element) {
    JsonNull -> ""
    is JsonPrimitive -> element.contentOrNull.orEmpty()
    is JsonArray -> element.joinToString("") { visibleText(it) }
    is JsonObject -> if (tagOf(element) in setOf("rt", "rp")) "" else visibleText(element["content"] ?: JsonNull)
}

private fun plainText(element: JsonElement): String = when (element) {
    JsonNull -> ""
    is JsonPrimitive -> element.contentOrNull.orEmpty()
    is JsonArray -> element.joinToString("") { plainText(it) }
    is JsonObject -> plainText(element["content"] ?: JsonNull)
}
