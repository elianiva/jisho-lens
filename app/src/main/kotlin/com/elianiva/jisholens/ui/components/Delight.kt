package com.elianiva.jisholens.ui.components

import com.elianiva.jisholens.ui.theme.Sizes
import androidx.compose.foundation.layout.requiredSize
import com.elianiva.jisholens.ui.theme.Space
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlinx.coroutines.delay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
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

/**
 * Things you press feel like soft rubber. A press squashes them flat, a little more in height
 * than in width, with a light tick under the finger. Letting go throws them past rest, so they
 * stretch tall and thin for a moment, then wobble back, with a second tick.
 */
@Composable
fun Modifier.pressScale(source: InteractionSource, pressed: Float = 0.95f): Modifier {
    val haptic = LocalHapticFeedback.current
    // 1 is fully pressed, 0 is rest, and below 0 is the stretch of the rebound.
    val squash = remember { Animatable(0f) }
    LaunchedEffect(source) {
        source.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                    launch { squash.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 1600f)) }
                }
                is PressInteraction.Release -> {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    launch {
                        // A quick tap lets go before the squash lands, so it finishes the squash first.
                        if (squash.value < 0.8f) squash.animateTo(1f, tween(70))
                        squash.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 480f))
                    }
                }
                is PressInteraction.Cancel -> launch { squash.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 600f)) }
            }
        }
    }
    val depth = 1f - pressed
    return graphicsLayer {
        val s = squash.value
        if (s >= 0f) {
            scaleY = 1f - depth * s * 1.15f
            scaleX = 1f - depth * s * 0.55f
        } else {
            scaleY = 1f - depth * s * 0.9f
            scaleX = 1f + depth * s * 0.7f
        }
        transformOrigin = TransformOrigin(0.5f, 0.6f)
    }
}

/**
 * The 済 mark for a known word, inked like a hanko. Marking a word brings the seal down tall
 * and thin, squashes it flat on impact with a heavy tick, and springs it back while a ring of
 * ink and a few specks and colored dots spray out. A known word keeps the seal's double ring.
 * Unmarking it lifts the seal off with a small quiet wobble.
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
    val stampX = remember { Animatable(1f) }
    val stampY = remember { Animatable(1f) }
    val turn = remember { Animatable(0f) }
    val burst = remember { Animatable(1f) }
    LaunchedEffect(presses) {
        if (presses == 0) return@LaunchedEffect
        coroutineScope {
            if (marking) {
                // The seal falls tall and thin, flattens on the paper at 140 ms, and settles.
                launch {
                    stampY.animateTo(1f, keyframes {
                        durationMillis = 480
                        2.3f at 0 using FastOutLinearInEasing
                        0.74f at 140
                        1.08f at 260
                        0.98f at 370
                    })
                }
                launch {
                    stampX.animateTo(1f, keyframes {
                        durationMillis = 480
                        0.6f at 0 using FastOutLinearInEasing
                        1.14f at 140
                        0.96f at 260
                        1.01f at 370
                    })
                }
                launch {
                    turn.animateTo(0f, keyframes {
                        durationMillis = 480
                        -14f at 0 using FastOutLinearInEasing
                        0f at 140
                        3f at 260
                    })
                }
                launch {
                    burst.snapTo(0f)
                    delay(140)
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    burst.animateTo(1f, tween(560, easing = LinearOutSlowInEasing))
                }
            } else {
                launch {
                    turn.animateTo(0f, keyframes {
                        durationMillis = 320
                        8f at 80
                        -4f at 180
                    })
                }
                launch {
                    stampX.animateTo(1f, keyframes { durationMillis = 320; 0.86f at 90 })
                }
                launch {
                    stampY.animateTo(1f, keyframes { durationMillis = 320; 0.86f at 90 })
                }
            }
        }
    }
    // Known is a solid lime coin, a status rather than one more ring among the actions.
    val fill by animateColorAsState(if (known) palette.lime.strong else Color.Transparent, label = "known-fill")
    val ink by animateColorAsState(
        if (known) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "known-ink",
    )
    val ring by animateColorAsState(if (known) palette.lime.strong else palette.faint, label = "known-ring")
    // The same 48 dp as the other circle buttons; the burst draws past it.
    val dots = listOf(palette.lime, palette.sun, palette.sky, palette.berry, palette.mint, palette.lilac)
    val speck = palette.lime.strong
    Box(modifier.size(Sizes.touch), contentAlignment = Alignment.Center) {
        Canvas(Modifier.requiredSize(52.dp)) {
            val progress = burst.value
            if (progress >= 1f) return@Canvas
            val center = Offset(size.width / 2, size.height / 2)
            // The ink ring that the impact pushes out.
            drawCircle(
                color = speck.copy(alpha = 0.5f * (1f - progress)),
                radius = 23.dp.toPx() + 10.dp.toPx() * progress,
                center = center,
                style = Stroke(width = 3.dp.toPx() * (1f - progress)),
            )
            InkSpecks.forEach { (angle, reach, radius) ->
                val distance = 25.dp.toPx() + reach.dp.toPx() * progress
                drawCircle(
                    color = speck.copy(alpha = (1f - progress * progress)),
                    radius = radius.dp.toPx() * (1f - progress * 0.5f),
                    center = center + Offset(cos(angle) * distance, sin(angle) * distance),
                )
            }
            dots.forEachIndexed { index, hue ->
                val angle = index / dots.size.toFloat() * 2 * Math.PI - Math.PI / 3
                val distance = 20.dp.toPx() + 18.dp.toPx() * progress
                drawCircle(
                    color = hue.strong.copy(alpha = 1f - progress),
                    radius = 2.5.dp.toPx() * (1f - progress * 0.4f),
                    center = center + Offset(cos(angle).toFloat() * distance, sin(angle).toFloat() * distance),
                )
            }
        }
        Box(
            Modifier
                .size(Sizes.touch)
                .graphicsLayer {
                    scaleX = stampX.value
                    scaleY = stampY.value
                    rotationZ = turn.value
                    transformOrigin = TransformOrigin(0.5f, 0.8f)
                }
                .clip(CircleShape)
                .background(fill)
                .border(Sizes.outline, ring, CircleShape)
                .toggleable(value = known, role = Role.Checkbox) {
                    marking = !known
                    if (!marking) haptic.performHapticFeedback(HapticFeedbackType.ToggleOff)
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

/** Where the specks of ink land around the seal: angle in radians, how far they fly in dp, and their radius in dp. */
private val InkSpecks = listOf(
    Triple(0.3f, 7f, 1.6f),
    Triple(1.1f, 4f, 1.1f),
    Triple(1.9f, 9f, 2.1f),
    Triple(2.6f, 5f, 1.2f),
    Triple(3.4f, 8f, 1.8f),
    Triple(4.0f, 3f, 1.0f),
    Triple(4.7f, 10f, 1.5f),
    Triple(5.5f, 6f, 2.2f),
)

/**
 * A jelly wobble each time [key] changes: wide and flat, then tall and thin, then settled.
 * With [appear], it starts from nothing after [delayMillis], so a row of these pops in one
 * after another.
 */
@Composable
fun Modifier.jellyIn(key: Any?, appear: Boolean = false, delayMillis: Int = 0): Modifier {
    val motion = LocalDecorativeMotion.current
    val x = remember { Animatable(if (appear && motion) 0f else 1f) }
    val y = remember { Animatable(if (appear && motion) 0f else 1f) }
    LaunchedEffect(key) {
        if (!motion) return@LaunchedEffect
        delay(delayMillis.toLong())
        val start = if (appear && x.value == 0f) 0.3f else 1f
        coroutineScope {
            launch {
                x.animateTo(1f, keyframes {
                    durationMillis = 380
                    start at 0
                    1.22f at 90
                    0.9f at 190
                    1.04f at 280
                })
            }
            launch {
                y.animateTo(1f, keyframes {
                    durationMillis = 380
                    start at 0
                    0.8f at 90
                    1.12f at 190
                    0.97f at 280
                })
            }
        }
    }
    return graphicsLayer {
        scaleX = x.value
        scaleY = y.value
        transformOrigin = TransformOrigin(0.5f, 1f)
    }
}
