package com.elianiva.jisholens.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.palette

/** Related rows on one card. */
@Composable
fun RowGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(Radius.lg))
            .padding(vertical = Space.xs),
        content = content,
    )
}

/** One line of a [RowGroup]: a name, the current [value], and what sits at the end. A tap runs [onClick]. */
@Composable
fun GroupRow(
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .pressScale(source, pressed = 0.97f)
                        .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = Space.xxl, vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        // The name keeps its room, and a long value is the one that gets cut.
        Text(title, if (value == null) Modifier.weight(1f) else Modifier, style = MaterialTheme.typography.titleSmallEmphasized)
        if (value != null) {
            Text(
                value,
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing?.invoke(this)
    }
}

/** A line of a [RowGroup] that turns something on and off. */
@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    GroupRow(
        title,
        modifier.toggleable(value = checked, interactionSource = source, indication = null, role = Role.Switch, onValueChange = onChange),
        // Only the switch moves under the finger, so the name stays still.
    ) { CandySwitch(checked, Modifier.pressScale(source, pressed = 0.9f)) }
}

/** The switch drawing: a cat's face on a slim track, asleep when off and awake on pink when on. The row it sits in takes the tap. */
@Composable
fun CandySwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val palette = MaterialTheme.palette
    val face = MaterialTheme.colorScheme.surface
    val ink = MaterialTheme.colorScheme.onSurface
    val ends = rememberStretchEnds(if (checked) 1 else 0)
    val awake by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 600f), label = "switch")
    val track by animateColorAsState(if (checked) palette.rose else lerp(palette.faint, palette.soda, 0.3f), label = "switch-track")
    Canvas(modifier.size(52.dp, 28.dp)) {
        val inset = Space.xs.toPx()
        val slim = Size(size.width - inset, size.height - 2 * inset)
        drawRoundRect(track, Offset(inset / 2, inset), slim, CornerRadius(slim.height / 2))
        val mark = stretchedMark(ends, 2, Size(size.height, size.height))
        drawRoundRect(face, mark.topLeft, mark.size, CornerRadius(mark.height / 2))
        val u = 1.dp.toPx()
        val line = Stroke(1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        translate(mark.center.x, mark.center.y) {
            for (side in listOf(-1f, 1f)) {
                val x = side * 5.5f * u
                // An eye opens from a closed lid into a dot.
                if (awake < 0.5f) {
                    drawArc(ink, 20f, 140f, false, Offset(x - 2.5f * u, -4.5f * u), Size(5 * u, 4.5f * u), style = line)
                } else {
                    val tall = 5 * u * awake
                    drawOval(ink, Offset(x - 2 * u, -1.5f * u - tall / 2), Size(4 * u, tall))
                }
            }
            val mouth = Path().apply {
                moveTo(-2.6f * u, 4 * u)
                quadraticTo(-1.3f * u, 6.4f * u, 0f, 4 * u)
                quadraticTo(1.3f * u, 6.4f * u, 2.6f * u, 4 * u)
            }
            drawPath(mouth, ink, style = Stroke(1.5f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** A slim track of choices. The [selected] one sits on a pink candy that is taller than the track and stretches to the next. */
@Composable
fun <T> Choices(entries: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val palette = MaterialTheme.palette
    val sheet = MaterialTheme.colorScheme.surface
    val ends = rememberStretchEnds(entries.indexOf(selected))
    Row(
        modifier
            .fillMaxWidth()
            .drawBehind {
                val inset = Space.xs.toPx()
                val track = Size(size.width - 2 * inset, size.height - 4 * inset)
                drawRoundRect(sheet, Offset(inset, 2 * inset), track, CornerRadius(track.height / 2))
                val mark = stretchedMark(ends, entries.size, Size(size.width / entries.size, size.height - inset))
                drawRoundRect(palette.rose, mark.topLeft.copy(y = mark.top + inset / 2), mark.size, CornerRadius(mark.height / 2))
            }
            .selectableGroup(),
    ) {
        entries.forEach { entry ->
            val on = entry == selected
            val source = remember { MutableInteractionSource() }
            val ink by animateColorAsState(if (on) palette.onRose else MaterialTheme.colorScheme.onSurface, label = "choice-ink")
            Box(
                Modifier
                    .weight(1f)
                    .pressScale(source)
                    .selectable(selected = on, interactionSource = source, indication = null, role = Role.RadioButton) { onSelect(entry) }
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label(entry), style = MaterialTheme.typography.labelLargeEmphasized, color = ink, maxLines = 1)
            }
        }
    }
}
