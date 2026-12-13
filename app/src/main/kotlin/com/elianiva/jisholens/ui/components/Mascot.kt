package com.elianiva.jisholens.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import com.elianiva.jisholens.ui.theme.palette
import com.elianiva.jisholens.ui.theme.JishoPalette
import com.elianiva.jisholens.ui.theme.LocalUnitColor
import com.elianiva.jisholens.data.UnitColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.min
import kotlin.random.Random

/** How the mascot feels. Each one stands in for a state of the app. */
enum class MascotMood {
    /** Blinks now and then. */
    Idle,

    /** The word is known, or the page is. */
    Happy,

    /** Looks from side to side while the page is read. */
    Looking,

    /** Nothing to do yet: no dictionary, or nothing found. Small z's drift up. */
    Sleepy,

    /** Something did not work. */
    Oops,
}

/** What the cat wears this time of year. */
enum class Season {
    /** A sakura blossom on one ear. */
    Spring,

    /** A sky-blue bow on one ear. */
    Summer,

    /** A momiji leaf on one ear. */
    Autumn,

    /** A berry scarf. */
    Winter,
    ;

    companion object {
        fun of(month: Int): Season = when (month) {
            3, 4, 5 -> Spring
            6, 7, 8 -> Summer
            9, 10, 11 -> Autumn
            else -> Winter
        }
    }
}

/**
 * The lens mascot: a line-drawn cat head with blush. It is drawn, not an image, so it
 * follows the theme's ink and card colors and scales to any size. The ears sit at the
 * top of its box, so it can peek over the top edge of a card.
 *
 * It is alive in small ways. Its eyes follow the last touch on the screen and its head
 * tilts after them, an ear flicks now and then, and it dresses for the season, or in the
 * picked unit's costume. A tap pets
 * it: it squints, purrs through the phone, and hearts float up. Pet it five times in a row
 * and it says にゃ.
 */
@Composable
fun Mascot(
    mood: MascotMood,
    modifier: Modifier = Modifier,
    pettable: Boolean = true,
    season: Season = remember { Season.of(LocalDate.now().monthValue) },
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val fill = MaterialTheme.colorScheme.surfaceContainerLow
    val palette = MaterialTheme.palette
    val blush = palette.berry.strong
    // A unit dresses the cat in its costume; Virtual Singer leaves it to the season.
    val costume = LocalUnitColor.current
    val motion = LocalDecorativeMotion.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val transition = rememberInfiniteTransition(label = "mascot")
    // Everything below is read only while drawing, so the cat moves without recomposing,
    // and its fixed paths are built once per size and mood.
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
    val drift = if (motion && mood == MascotMood.Sleepy) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing)),
            label = "z-drift",
        )
    } else {
        remember { mutableFloatStateOf(0.35f) }
    }

    // The eyes and the head turn toward the last touch, then drift back after a while.
    val gaze = LocalGaze.current
    val center = remember { floatArrayOf(0f, 0f) }
    val follow = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    if (gaze != null && motion && mood != MascotMood.Sleepy) {
        LaunchedEffect(gaze) {
            snapshotFlow { gaze.target }.filterNotNull().collectLatest { target ->
                val delta = target - Offset(center[0], center[1])
                val distance = delta.getDistance()
                val toward = if (distance < 1f) Offset.Zero else delta / distance * min(1f, distance / 600f + 0.35f)
                follow.animateTo(toward, spring(dampingRatio = 0.55f, stiffness = 260f))
                delay(2600)
                follow.animateTo(Offset.Zero, spring(dampingRatio = 0.7f, stiffness = 90f))
            }
        }
    }

    // Now and then one ear flicks back.
    val twitch = remember { Animatable(0f) }
    val twitchSide = remember { mutableIntStateOf(0) }
    if (motion && mood != MascotMood.Sleepy) {
        LaunchedEffect(Unit) {
            val random = Random(System.nanoTime())
            while (true) {
                delay(3200L + random.nextLong(4800))
                twitchSide.intValue = random.nextInt(2)
                twitch.animateTo(0f, keyframes {
                    durationMillis = 260
                    1f at 70
                    0.2f at 150
                    0.7f at 200
                })
            }
        }
    }

    // A pet: 0 is the touch, 1 is over. A fifth pet in a row makes it talk.
    val pet = remember { Animatable(1f) }
    val squish = remember { Animatable(0f) }
    val talk = remember { Animatable(1f) }
    val streak = remember { intArrayOf(0, 0) }
    val measurer = rememberTextMeasurer()
    val nya = remember(measurer, ink) {
        measurer.measure(
            "にゃ",
            TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = ink, localeList = JapaneseLocale),
        )
    }

    fun petIt() {
        val now = (System.nanoTime() / 1_000_000).toInt()
        streak[0] = if (now - streak[1] < 1500) streak[0] + 1 else 1
        streak[1] = now
        scope.launch {
            repeat(5) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                delay(55)
            }
        }
        if (!motion) return
        scope.launch {
            pet.snapTo(0f)
            pet.animateTo(1f, tween(1400, easing = LinearEasing))
        }
        scope.launch {
            squish.snapTo(1f)
            squish.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 420f))
        }
        if (streak[0] % 5 == 0) {
            scope.launch {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                talk.snapTo(0f)
                talk.animateTo(1f, tween(1500, easing = LinearEasing))
            }
        }
    }

    Spacer(
        modifier
            .size(44.dp, 36.dp)
            .onGloballyPositioned { coordinates ->
                val position = coordinates.positionInWindow()
                center[0] = position.x + coordinates.size.width / 2f
                center[1] = position.y + coordinates.size.height / 2f
            }
            .then(
                if (pettable) Modifier.pointerInput(Unit) { detectTapGestures(onTap = { petIt() }) } else Modifier,
            )
            .graphicsLayer {
                val s = squish.value
                scaleY = 1f - 0.12f * s
                scaleX = 1f + 0.08f * s
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .drawWithCache {
                val unit = size.width / 44f
                fun p(x: Float, y: Float) = Offset(x * unit, y * unit)
                val head = Path()
                val line = Stroke(width = 2f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val thin = Stroke(width = 1.3f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val happyEyes = listOf(arc(p(15f, 23f), p(17f, 20f), p(19f, 23f)), arc(p(25f, 23f), p(27f, 20f), p(29f, 23f)))
                val mouth = if (mood == MascotMood.Oops) {
                    arc(p(20f, 29f), p(22f, 27.4f), p(24f, 29f))
                } else {
                    arc(p(20f, 27f), p(22f, 28.6f), p(24f, 27f))
                }
                val heart = heartPath(unit)
                val z = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(3f * unit, 0f)
                    lineTo(0f, 3f * unit)
                    lineTo(3f * unit, 3f * unit)
                }
                val accessory = Accessory(unit, ink, palette.berry.strong, palette.berry.wash, palette.sky.wash, palette.sun.strong, thin, palette, fill)
                onDrawBehind {
                    val petting = pet.value < 1f
                    val turn = follow.value
                    // The head tilts toward the touch, pivoting at the bottom of the box.
                    rotate(turn.x * 7f, pivot = p(22f, 36f)) {
                        val flick = twitch.value * 1.8f
                        head.rewind()
                        buildHead(head, unit, left = if (twitchSide.intValue == 0) flick else 0f, right = if (twitchSide.intValue == 1) flick else 0f)
                        drawPath(head, fill)
                        drawPath(head, ink, style = line)
                        when {
                            petting || mood == MascotMood.Happy -> happyEyes.forEach { drawPath(it, ink, style = line) }
                            mood == MascotMood.Sleepy -> {
                                drawLine(ink, p(15f, 23.5f), p(19f, 23.5f), line.width, StrokeCap.Round)
                                drawLine(ink, p(25f, 23.5f), p(29f, 23.5f), line.width, StrokeCap.Round)
                            }
                            else -> {
                                val open = blink.value
                                val eyeX = look.value * 1.6f + turn.x * 1.8f
                                val eyeY = turn.y * 1.3f
                                val eye = Size(3.4f * unit, 3.4f * unit * open)
                                drawOval(ink, topLeft = p(15.3f + eyeX, 23f + eyeY - 1.7f * open), size = eye)
                                drawOval(ink, topLeft = p(25.3f + eyeX, 23f + eyeY - 1.7f * open), size = eye)
                            }
                        }
                        val cheeks = blush.copy(alpha = if (petting) 0.7f else 0.35f)
                        drawOval(cheeks, topLeft = p(10.3f, 25.8f), size = Size(4.4f * unit, 2.4f * unit))
                        drawOval(cheeks, topLeft = p(29.3f, 25.8f), size = Size(4.4f * unit, 2.4f * unit))
                        drawPath(mouth, ink, style = line)
                        with(accessory) { if (costume == UnitColor.VIRTUAL_SINGER) drawFor(season) else drawFor(costume) }
                    }
                    if (mood == MascotMood.Sleepy) {
                        for (index in 0..1) {
                            val t = (drift.value + index * 0.5f) % 1f
                            val scale = 0.7f + t * 0.6f
                            translate(left = (34f + t * 6f) * unit, top = (14f - t * 14f) * unit) {
                                rotate(-12f, pivot = Offset.Zero) {
                                    drawPath(
                                        z,
                                        ink.copy(alpha = (1f - t) * 0.8f),
                                        style = Stroke(width = 1.3f * unit / scale, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                    )
                                }
                            }
                        }
                    }
                    if (petting) {
                        // Three hearts float up and sway, each a little after the one before.
                        for (index in 0..2) {
                            val t = ((pet.value - index * 0.14f) / 0.72f).coerceIn(0f, 1f)
                            if (t <= 0f || t >= 1f) continue
                            val x = 22f + (index - 1) * 11f + kotlin.math.sin(t * 9f + index) * 2f
                            val y = 8f - t * 20f
                            val grow = min(1f, t * 5f)
                            translate(left = x * unit, top = y * unit) {
                                drawPath(heart, blush.copy(alpha = (1f - t) * 0.95f).let { if (grow < 1f) it.copy(alpha = it.alpha * grow) else it })
                            }
                        }
                    }
                    if (talk.value < 1f) {
                        val t = talk.value
                        val pop = if (t < 0.12f) t / 0.12f else 1f
                        val fade = if (t > 0.8f) (1f - t) / 0.2f else 1f
                        val width = nya.size.width + 8f * unit
                        val height = nya.size.height + 3f * unit
                        val left = 30f * unit
                        val top = -6f * unit - height
                        drawBubble(left, top, width, height, pop, fade, fill, ink, thin) {
                            drawText(nya, topLeft = Offset(left + 4f * unit, top + 1.5f * unit), alpha = fade)
                        }
                    }
                }
            },
    )
}

/** The cat's head. [left] and [right] flick each ear tip back by that many units. */
private fun buildHead(path: Path, unit: Float, left: Float, right: Float) = path.apply {
    moveTo(4f * unit, 36f * unit)
    cubicTo(4f * unit, 22f * unit, 7f * unit, 11f * unit, (11f - left) * unit, (8f + left) * unit)
    lineTo(16f * unit, 14f * unit)
    cubicTo(20f * unit, 12.6f * unit, 24f * unit, 12.6f * unit, 28f * unit, 14f * unit)
    lineTo((33f + right) * unit, (8f + right) * unit)
    cubicTo(37f * unit, 11f * unit, 40f * unit, 22f * unit, 40f * unit, 36f * unit)
    close()
}

private fun arc(from: Offset, control: Offset, to: Offset) = Path().apply {
    moveTo(from.x, from.y)
    quadraticTo(control.x, control.y, to.x, to.y)
}

/** A small heart centered on the origin. */
private fun heartPath(unit: Float) = Path().apply {
    moveTo(0f, 2.2f * unit)
    cubicTo(-3.6f * unit, -0.2f * unit, -2.2f * unit, -3.2f * unit, 0f, -1.3f * unit)
    cubicTo(2.2f * unit, -3.2f * unit, 3.6f * unit, -0.2f * unit, 0f, 2.2f * unit)
    close()
}

private fun DrawScope.drawBubble(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    pop: Float,
    fade: Float,
    fill: Color,
    ink: Color,
    line: Stroke,
    text: DrawScope.() -> Unit,
) {
    val grow = 0.4f + 0.6f * pop + kotlin.math.sin(pop * Math.PI.toFloat()) * 0.15f
    scale(grow, grow, Offset(left, top + height)) {
        val radius = androidx.compose.ui.geometry.CornerRadius(height / 2f)
        val bubble = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(left, top, left + width, top + height, radius))
        }
        val tail = Path().apply {
            moveTo(left + height * 0.35f, top + height * 0.8f)
            lineTo(left - height * 0.05f, top + height * 1.3f)
            lineTo(left + height * 0.8f, top + height * 0.85f)
            close()
        }
        drawPath(tail, ink.copy(alpha = fade), style = line)
        drawPath(tail, fill.copy(alpha = fade))
        drawPath(bubble, fill.copy(alpha = fade))
        drawPath(bubble, ink.copy(alpha = fade), style = line)
        // Over the seam, so the tail and the bubble read as one shape.
        drawPath(tail, fill.copy(alpha = fade))
        text()
    }
}

/** Draws the season's accessory on the 44 by 36 grid of the cat. */
private class Accessory(
    val unit: Float,
    val ink: Color,
    val berry: Color,
    val berryWash: Color,
    val skyWash: Color,
    val sun: Color,
    val line: Stroke,
    val palette: JishoPalette,
    val card: Color,
) {
    fun p(x: Float, y: Float) = Offset(x * unit, y * unit)

    private val scarf = Path().apply {
        moveTo(6.4f * unit, 30.6f * unit)
        quadraticTo(22f * unit, 34.4f * unit, 37.6f * unit, 30.6f * unit)
        lineTo(38.6f * unit, 35.4f * unit)
        quadraticTo(22f * unit, 39f * unit, 5.4f * unit, 35.4f * unit)
        close()
    }
    private val scarfTail = Path().apply {
        moveTo(28.4f * unit, 34.6f * unit)
        lineTo(32.6f * unit, 34.2f * unit)
        lineTo(33.6f * unit, 41f * unit)
        lineTo(29.6f * unit, 41.6f * unit)
        close()
    }
    private val leaf = Path().apply {
        // A five-pointed maple leaf around (12, 10).
        val cx = 12f
        val cy = 10f
        for (i in 0 until 10) {
            val angle = -Math.PI / 2 + i * Math.PI / 5
            val r = if (i % 2 == 0) 4.2f else 1.7f
            val x = (cx + kotlin.math.cos(angle) * r).toFloat() * unit
            val y = (cy + kotlin.math.sin(angle) * r).toFloat() * unit
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    private val bowLeft = Path().apply {
        moveTo(32f * unit, 11.4f * unit)
        lineTo(28.6f * unit, 9f * unit)
        lineTo(28.8f * unit, 13.8f * unit)
        close()
    }
    private val bowRight = Path().apply {
        moveTo(32f * unit, 11.4f * unit)
        lineTo(35.4f * unit, 9.2f * unit)
        lineTo(35.2f * unit, 14f * unit)
        close()
    }

    private fun DrawScope.shape(path: Path, color: Color) {
        drawPath(path, color)
        drawPath(path, ink, style = line)
    }

    private val pick = Path().apply {
        // A guitar pick clipped to the right ear, point down.
        moveTo(29.4f * unit, 8.6f * unit)
        quadraticTo(32.6f * unit, 7f * unit, 35.8f * unit, 8.6f * unit)
        quadraticTo(36f * unit, 12f * unit, 32.6f * unit, 15.4f * unit)
        quadraticTo(29.2f * unit, 12f * unit, 29.4f * unit, 8.6f * unit)
        close()
    }
    private val star = Path().apply {
        // A five-pointed idol star on the left ear.
        for (i in 0 until 10) {
            val angle = -Math.PI / 2 + i * Math.PI / 5
            val r = if (i % 2 == 0) 4.6f else 2f
            val x = (12f + kotlin.math.cos(angle) * r).toFloat() * unit
            val y = (10.4f + kotlin.math.sin(angle) * r).toFloat() * unit
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    private val crown = Path().apply {
        // The ringmaster's hat, tilted onto the left ear by drawFor.
        moveTo(8.6f * unit, 9.6f * unit)
        lineTo(9.4f * unit, -1.4f * unit)
        quadraticTo(14f * unit, -2.6f * unit, 18.6f * unit, -1.4f * unit)
        lineTo(19.4f * unit, 9.6f * unit)
        close()
    }

    private fun DrawScope.glint(at: Offset, r: Float, color: Color) {
        drawLine(color, at - Offset(0f, r), at + Offset(0f, r), 0.9f * unit, StrokeCap.Round)
        drawLine(color, at - Offset(r, 0f), at + Offset(r, 0f), 0.9f * unit, StrokeCap.Round)
    }

    /** The unit's costume, in its accent and its members' colors. */
    fun DrawScope.drawFor(costume: UnitColor) {
        val accent = palette.mint
        when (costume) {
            UnitColor.VIRTUAL_SINGER -> Unit
            UnitColor.LEO_NEED -> {
                shape(pick, accent.strong)
                drawLine(card.copy(alpha = 0.7f), p(31.2f, 9.4f), p(32.6f, 9f), 1f * unit, StrokeCap.Round)
            }
            UnitColor.MORE_MORE_JUMP -> {
                shape(star, palette.berry.wash)
                drawCircle(accent.strong, radius = 0.9f * unit, center = p(12f, 10.6f))
                glint(p(4.4f, 6f), 1.6f * unit, palette.sun.strong)
                glint(p(18.6f, 4f), 1.2f * unit, accent.strong)
            }
            UnitColor.VIVID_BAD_SQUAD -> {
                // Shades pushed up on the forehead, with a glare across each lens.
                drawLine(ink, p(19.6f, 15.4f), p(24.4f, 15.4f), line.width, StrokeCap.Round)
                for (x in listOf(13.4f, 24.2f)) {
                    val lens = androidx.compose.ui.geometry.RoundRect(x * unit, 13f * unit, (x + 6.4f) * unit, 17.6f * unit, 2f * unit, 2f * unit)
                    val path = Path().apply { addRoundRect(lens) }
                    drawPath(path, ink)
                    drawLine(accent.strong, p(x + 1.4f, 16.2f), p(x + 3.6f, 14f), 1f * unit, StrokeCap.Round)
                }
            }
            UnitColor.WONDERLANDS_SHOWTIME -> rotate(-14f, pivot = p(14f, 9f)) {
                shape(crown, ink)
                drawRect(accent.strong, topLeft = p(8.9f, 5.6f), size = Size(10.2f * unit, 2.6f * unit))
                drawOval(ink, topLeft = p(5.4f, 8.4f), size = Size(17.2f * unit, 3f * unit))
                drawCircle(palette.berry.strong, radius = 1f * unit, center = p(16.4f, 6.9f))
            }
            UnitColor.NIGHTCORD -> {
                // A headset for the call at 25:00: band, ear cups, and a mic at the mouth.
                val band = Path().apply {
                    moveTo(5.2f * unit, 22f * unit)
                    quadraticTo(22f * unit, -3f * unit, 38.8f * unit, 22f * unit)
                }
                drawPath(band, ink, style = Stroke(3.2f * unit, cap = StrokeCap.Round))
                drawPath(band, accent.strong, style = Stroke(1.1f * unit, cap = StrokeCap.Round))
                for (x in listOf(2.2f, 37.4f)) {
                    val cup = Path().apply {
                        addRoundRect(androidx.compose.ui.geometry.RoundRect(x * unit, 18.4f * unit, (x + 4.4f) * unit, 27.4f * unit, 2.2f * unit, 2.2f * unit))
                    }
                    shape(cup, accent.strong)
                }
                val arm = Path().apply {
                    moveTo(4.4f * unit, 26.6f * unit)
                    quadraticTo(6f * unit, 32.6f * unit, 15.4f * unit, 31f * unit)
                }
                drawPath(arm, ink, style = line)
                drawCircle(accent.strong, radius = 1.5f * unit, center = p(16.2f, 30.8f))
                drawCircle(ink, radius = 1.5f * unit, center = p(16.2f, 30.8f), style = line)
            }
        }
    }

    fun DrawScope.drawFor(season: Season) {
        when (season) {
            Season.Winter -> {
                shape(scarfTail, berry)
                shape(scarf, berry)
                // Knit stripes.
                for (x in listOf(13f, 22f, 31f)) {
                    drawLine(berryWash, p(x, 32.6f), p(x, 35.8f), 1.2f * unit, StrokeCap.Round)
                }
            }
            Season.Spring -> {
                for (i in 0 until 5) {
                    val angle = -Math.PI / 2 + i * 2 * Math.PI / 5
                    val center = p(12f + kotlin.math.cos(angle).toFloat() * 1.9f, 10.6f + kotlin.math.sin(angle).toFloat() * 1.9f)
                    drawCircle(berryWash, radius = 1.6f * unit, center = center)
                    drawCircle(ink, radius = 1.6f * unit, center = center, style = line)
                }
                drawCircle(sun, radius = 1f * unit, center = p(12f, 10.6f))
            }
            Season.Summer -> {
                shape(bowLeft, skyWash)
                shape(bowRight, skyWash)
                drawCircle(skyWash, radius = 1.2f * unit, center = p(32f, 11.4f))
                drawCircle(ink, radius = 1.2f * unit, center = p(32f, 11.4f), style = line)
            }
            Season.Autumn -> {
                drawLine(ink, p(12f, 12f), p(13.4f, 15f), line.width, StrokeCap.Round)
                shape(leaf, berry)
            }
        }
    }
}
