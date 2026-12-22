package com.elianiva.jisholens.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.ui.theme.palette
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class StampKind { Paw, Sparkle, Heart, Flower }

private class Stamp(val id: Long, val at: Offset, val kind: StampKind, val hue: Int, val turn: Float)

/**
 * A tap on an empty part of [content] leaves a small stamp where the finger was: a paw
 * print, a sparkle, a heart, then a flower, each in the next candy. A stamp lands with a
 * jelly squash and fades after a moment. Taps that a button or a tile takes leave nothing,
 * and the stamps are decoration, so screen readers do not see them.
 */
@Composable
fun TapStamps(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val stamps = remember { mutableStateListOf<Stamp>() }
    val haptic = LocalHapticFeedback.current
    val motion = LocalDecorativeMotion.current
    val count = remember { longArrayOf(0) }
    Box(
        modifier.then(
            if (motion) {
                Modifier.pointerInput(Unit) {
                    detectTapGestures { at ->
                        val n = count[0]++
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        stamps += Stamp(
                            id = n,
                            at = at,
                            // A round of the candies is as long as a round of the shapes, so each round shifts by one.
                            kind = StampKind.entries[((n + n / 4) % StampKind.entries.size).toInt()],
                            hue = (n % 4).toInt(),
                            turn = ((n * 37) % 31 - 15).toFloat(),
                        )
                        if (stamps.size > 12) stamps.removeAt(0)
                    }
                }
            } else {
                Modifier
            },
        ),
    ) {
        content()
        stamps.forEach { stamp ->
            key(stamp.id) { StampMark(stamp, onDone = { stamps.remove(stamp) }) }
        }
    }
}

@Composable
private fun StampMark(stamp: Stamp, onDone: () -> Unit) {
    val palette = MaterialTheme.palette
    val color = listOf(palette.pink, palette.lemon, palette.soda, palette.melon)[stamp.hue]
    val wash = MaterialTheme.colorScheme.surface
    val scaleX = remember { Animatable(0f) }
    val scaleY = remember { Animatable(0f) }
    val life = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        // The jelly landing from yuidot: wide and flat, tall and thin, then settled.
        launch {
            scaleX.animateTo(1f, keyframes {
                durationMillis = 420
                1.5f at 90
                0.8f at 190
                1.1f at 290
            })
        }
        launch {
            scaleY.animateTo(1f, keyframes {
                durationMillis = 420
                0.7f at 90
                1.4f at 190
                0.92f at 290
            })
        }
        life.animateTo(1f, tween(1500, easing = LinearEasing))
        onDone()
    }
    val size = 40.dp
    Canvas(
        Modifier
            .offset { IntOffset((stamp.at.x - size.toPx() / 2).roundToInt(), (stamp.at.y - size.toPx() / 2).roundToInt()) }
            .size(size)
            .graphicsLayer {
                this.scaleX = scaleX.value
                this.scaleY = scaleY.value
                rotationZ = stamp.turn
                transformOrigin = TransformOrigin(0.5f, 0.8f)
                // It holds for most of its life, then fades and drifts up a little.
                val fade = ((life.value - 0.6f) / 0.4f).coerceIn(0f, 1f)
                alpha = 1f - fade
                translationY = -fade * 10.dp.toPx()
            },
    ) {
        when (stamp.kind) {
            StampKind.Paw -> paw(color)
            StampKind.Sparkle -> sparkle(color, wash)
            StampKind.Heart -> heart(color)
            StampKind.Flower -> flower(color, wash)
        }
    }
}

private fun DrawScope.paw(color: Color) = pawAt(color, size.width)

private fun DrawScope.sparkle(color: Color, wash: Color) {
    val u = size.width / 40f
    fun star(cx: Float, cy: Float, r: Float, fill: Color) {
        val path = Path().apply {
            moveTo(cx * u, (cy - r) * u)
            quadraticTo(cx * u, cy * u, (cx + r) * u, cy * u)
            quadraticTo(cx * u, cy * u, cx * u, (cy + r) * u)
            quadraticTo(cx * u, cy * u, (cx - r) * u, cy * u)
            quadraticTo(cx * u, cy * u, cx * u, (cy - r) * u)
            close()
        }
        drawPath(path, fill)
    }
    star(18f, 21f, 15f, color)
    star(31f, 9f, 6f, color)
    star(18f, 21f, 5f, wash)
}

private fun DrawScope.heart(color: Color) {
    val u = size.width / 40f
    val path = Path().apply {
        moveTo(20f * u, 33f * u)
        cubicTo(2f * u, 21f * u, 8f * u, 4f * u, 20f * u, 13f * u)
        cubicTo(32f * u, 4f * u, 38f * u, 21f * u, 20f * u, 33f * u)
        close()
    }
    drawPath(path, color)
    drawOval(Color.White.copy(alpha = 0.55f), topLeft = Offset(10f * u, 12f * u), size = androidx.compose.ui.geometry.Size(5f * u, 3.4f * u))
}

private fun DrawScope.flower(color: Color, wash: Color) {
    val u = size.width / 40f
    val c = Offset(20f * u, 20f * u)
    for (i in 0 until 5) {
        val angle = -Math.PI / 2 + i * 2 * Math.PI / 5
        drawCircle(
            color,
            radius = 7.5f * u,
            center = c + Offset(cos(angle).toFloat() * 9f * u, sin(angle).toFloat() * 9f * u),
        )
    }
    drawCircle(wash, radius = 5f * u, center = c)
}

/**
 * The loading mark: four paw prints walk across in a zigzag, each pressing in with a small
 * squash and fading as the next one lands, as if the cat were crossing the page. It stands
 * in for a spinner. With decorative motion off, it shows the four prints still.
 */
@Composable
fun PawLoader(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    contentDescription: String = "Loading",
) {
    val motion = LocalDecorativeMotion.current
    val walk = if (motion) {
        androidx.compose.animation.core.rememberInfiniteTransition(label = "paws").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(tween(1600, easing = LinearEasing)),
            label = "paw-walk",
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0.5f) }
    }
    Canvas(
        modifier
            .size(76.dp, 36.dp)
            .semantics { this.contentDescription = contentDescription },
    ) {
        val step = size.width / 4f
        for (index in 0 until 4) {
            // Each print lives for half the loop, starting a quarter step after the last.
            val t = ((walk.value - index * 0.15f + 1f) % 1f) / 0.55f
            if (t >= 1f) continue
            val press = when {
                t < 0.12f -> t / 0.12f * 1.25f
                t < 0.22f -> 1.25f - (t - 0.12f) / 0.1f * 0.25f
                else -> 1f
            }
            val alpha = if (t > 0.6f) 1f - (t - 0.6f) / 0.4f else 1f
            val x = step * index + step / 2f
            val y = if (index % 2 == 0) size.height * 0.62f else size.height * 0.36f
            translate(left = x - 10.dp.toPx(), top = y - 10.dp.toPx()) {
                rotate(80f + if (index % 2 == 0) 8f else -8f, pivot = Offset(10.dp.toPx(), 10.dp.toPx())) {
                    scale(press, press, pivot = Offset(10.dp.toPx(), 10.dp.toPx())) {
                        pawAt(color.copy(alpha = color.alpha * alpha), 20.dp.toPx())
                    }
                }
            }
        }
    }
}

/** A paw print in a [side] by [side] square at the origin. */
private fun DrawScope.pawAt(color: Color, side: Float) {
    val u = side / 40f
    val c = Offset(20f * u, 24f * u)
    drawOval(color, topLeft = Offset(c.x - 8f * u, c.y - 4f * u), size = androidx.compose.ui.geometry.Size(16f * u, 13f * u))
    listOf(-11f to -6f, -4.5f to -12f, 4.5f to -12f, 11f to -6f).forEach { (dx, dy) ->
        drawOval(
            color,
            topLeft = Offset(c.x + dx * u - 3f * u, c.y + dy * u - 3.6f * u),
            size = androidx.compose.ui.geometry.Size(6f * u, 7.2f * u),
        )
    }
}
