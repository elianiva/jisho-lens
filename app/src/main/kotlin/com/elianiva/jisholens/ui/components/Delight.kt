package com.elianiva.jisholens.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.elianiva.jisholens.domain.PitchShape
import com.elianiva.jisholens.ui.theme.Hue
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.JishoPalette
import com.elianiva.jisholens.ui.theme.palette
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/** The small mono labels that carry meta: counts, dates, ranks, `LENS // 4 LINES`. */
val MonoStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
    fontSize = 11.5.sp,
    letterSpacing = 0.08.em,
)

@Composable
fun MonoLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines: Int = 1,
) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = MonoStyle.copy(localeList = JapaneseLocale),
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Each pitch pattern keeps one hue across the app. */
fun JishoPalette.pitchHue(shape: PitchShape): Hue = when (shape) {
    PitchShape.Heiban -> sky
    PitchShape.Atamadaka -> berry
    PitchShape.Nakadaka -> sun
    PitchShape.Odaka -> mint
}

/** Things you press give way a little and spring back. */
@Composable
fun Modifier.pressScale(source: InteractionSource, pressed: Float = 0.95f): Modifier {
    val isPressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressed else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 900f),
        label = "press-scale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * The 済 mark for a known word. Marking a word fills it lime with a small turn, throws six
 * colored dots, and ticks the phone; unmarking it lets go quietly.
 */
@Composable
fun KnownMark(
    known: Boolean,
    onToggle: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val palette = MaterialTheme.palette
    val haptic = LocalHapticFeedback.current
    var presses by remember { mutableIntStateOf(0) }
    var marking by remember { mutableStateOf(false) }
    val pop = remember { Animatable(1f) }
    val burst = remember { Animatable(1f) }
    LaunchedEffect(presses) {
        if (presses == 0) return@LaunchedEffect
        if (marking) burst.snapTo(0f)
        pop.snapTo(0f)
        coroutineScope {
            launch { pop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 520f)) }
            if (marking) launch { burst.animateTo(1f, tween(480)) }
        }
    }
    val fill by animateColorAsState(if (known) palette.lime.wash else Color.Transparent, label = "known-fill")
    val ink by animateColorAsState(
        if (known) palette.lime.strong else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "known-ink",
    )
    val dots = listOf(palette.lime, palette.sun, palette.sky, palette.berry, palette.mint, palette.lilac)
    Box(modifier.size(52.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(52.dp)) {
            val progress = burst.value
            if (progress >= 1f) return@Canvas
            val center = Offset(size.width / 2, size.height / 2)
            dots.forEachIndexed { index, hue ->
                val angle = index / dots.size.toFloat() * 2 * Math.PI - Math.PI / 2
                val distance = (18.dp.toPx() + 12.dp.toPx() * progress)
                drawCircle(
                    color = hue.strong.copy(alpha = 1f - progress),
                    radius = 2.5.dp.toPx() * (1f - progress * 0.4f),
                    center = center + Offset(cos(angle).toFloat() * distance, sin(angle).toFloat() * distance),
                )
            }
        }
        val faint = palette.faint
        Box(
            Modifier
                .size(48.dp)
                .graphicsLayer {
                    val value = pop.value
                    scaleX = 0.72f + 0.28f * value
                    scaleY = 0.72f + 0.28f * value
                    rotationZ = if (marking) -14f * (1f - value) else 0f
                }
                .clip(CircleShape)
                .background(fill)
                .then(if (known) Modifier else Modifier.border(1.5.dp, faint, CircleShape))
                .toggleable(value = known, role = Role.Checkbox) {
                    marking = !known
                    haptic.performHapticFeedback(if (marking) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    presses++
                    onToggle()
                }
                .clearAndSetSemantics {
                    this.contentDescription = contentDescription
                    stateDescription = if (known) "Known" else "Not known"
                    toggleableState = ToggleableState(known)
                    role = Role.Checkbox
                    onClick { onToggle(); true }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text("済", style = MaterialTheme.typography.titleMediumEmphasized.copy(localeList = JapaneseLocale), color = ink)
        }
    }
}
