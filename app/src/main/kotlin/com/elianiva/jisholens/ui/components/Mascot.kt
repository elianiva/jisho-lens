package com.elianiva.jisholens.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.ui.theme.palette

/** How the mascot feels. Each one stands in for a state of the app. */
enum class MascotMood {
    /** Blinks now and then. */
    Idle,

    /** The word is known, or the page is. */
    Happy,

    /** Looks from side to side while the page is read. */
    Looking,

    /** Nothing to do yet: no dictionary, or nothing found. */
    Sleepy,

    /** Something did not work. */
    Oops,
}

/**
 * The lens mascot: a line-drawn cat head with blush. It is drawn, not an image, so it
 * follows the theme's ink and card colors and scales to any size. The ears sit at the
 * top of its box, so it can peek over the top edge of a card.
 */
@Composable
fun Mascot(
    mood: MascotMood,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val fill = MaterialTheme.colorScheme.surfaceContainerLow
    val blush = MaterialTheme.palette.berry.strong
    val motion = LocalDecorativeMotion.current
    val transition = rememberInfiniteTransition(label = "mascot")
    // Both are read only while drawing, so the cat blinks and looks around without
    // recomposing, and its paths are built once per size and mood.
    val blink = if (motion && mood == MascotMood.Idle) {
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                keyframes {
                    durationMillis = 4200
                    1f at 3900
                    0.1f at 4020
                    1f at 4140
                },
            ),
            label = "blink",
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }
    val look = if (motion && mood == MascotMood.Looking) {
        transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
            label = "look",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    Spacer(
        modifier.size(44.dp, 36.dp).drawWithCache {
            val unit = size.width / 44f
            fun p(x: Float, y: Float) = Offset(x * unit, y * unit)
            val head = Path().apply {
                moveTo(4f * unit, 36f * unit)
                cubicTo(4f * unit, 22f * unit, 7f * unit, 11f * unit, 11f * unit, 8f * unit)
                lineTo(16f * unit, 14f * unit)
                cubicTo(20f * unit, 12.6f * unit, 24f * unit, 12.6f * unit, 28f * unit, 14f * unit)
                lineTo(33f * unit, 8f * unit)
                cubicTo(37f * unit, 11f * unit, 40f * unit, 22f * unit, 40f * unit, 36f * unit)
                close()
            }
            val line = Stroke(width = 2f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val happyEyes = if (mood == MascotMood.Happy) {
                listOf(arc(p(15f, 23f), p(17f, 20f), p(19f, 23f)), arc(p(25f, 23f), p(27f, 20f), p(29f, 23f)))
            } else {
                emptyList()
            }
            val mouth = if (mood == MascotMood.Oops) {
                arc(p(20f, 29f), p(22f, 27.4f), p(24f, 29f))
            } else {
                arc(p(20f, 27f), p(22f, 28.6f), p(24f, 27f))
            }
            onDrawBehind {
                drawPath(head, fill)
                drawPath(head, ink, style = line)
                when (mood) {
                    MascotMood.Happy -> happyEyes.forEach { drawPath(it, ink, style = line) }
                    MascotMood.Sleepy -> {
                        drawLine(ink, p(15f, 23.5f), p(19f, 23.5f), line.width, StrokeCap.Round)
                        drawLine(ink, p(25f, 23.5f), p(29f, 23.5f), line.width, StrokeCap.Round)
                    }
                    else -> {
                        val open = blink.value
                        val eyeShift = look.value * 1.6f
                        val eye = Size(3.4f * unit, 3.4f * unit * open)
                        drawOval(ink, topLeft = p(15.3f + eyeShift, 23f - 1.7f * open), size = eye)
                        drawOval(ink, topLeft = p(25.3f + eyeShift, 23f - 1.7f * open), size = eye)
                    }
                }
                drawOval(blush.copy(alpha = 0.35f), topLeft = p(10.3f, 25.8f), size = Size(4.4f * unit, 2.4f * unit))
                drawOval(blush.copy(alpha = 0.35f), topLeft = p(29.3f, 25.8f), size = Size(4.4f * unit, 2.4f * unit))
                drawPath(mouth, ink, style = line)
            }
        },
    )
}

private fun arc(from: Offset, control: Offset, to: Offset) = Path().apply {
    moveTo(from.x, from.y)
    quadraticTo(control.x, control.y, to.x, to.y)
}
