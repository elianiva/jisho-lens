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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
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

    /** A lemon bow on one ear. */
    Summer,

    /** A momiji leaf on one ear. */
    Autumn,

    /** A pink scarf. */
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
 * The mascot: a flat cat with no outline, in one [color] with pink ears and cheeks. It is
 * drawn, not an image, so it follows the theme and scales to any size. With [peek] its body
 * flares out at the bottom, so on a sheet or a card of the same color it reads as the sheet
 * itself rising into a cat.
 *
 * It is alive in small ways. Its face follows the last touch on the screen, an ear flicks now
 * and then, and it dresses in the picked unit's costume, or for the season unless it peeks.
 * A tap pets it: it squints, purrs through the phone, and hearts float up. Pet it five times in a row
 * and it says にゃ.
 */
@Composable
fun Mascot(
    mood: MascotMood,
    modifier: Modifier = Modifier,
    pettable: Boolean = true,
    season: Season = remember { Season.of(LocalDate.now().monthValue) },
    color: Color = MaterialTheme.palette.field,
    peek: Boolean = false,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val palette = MaterialTheme.palette
    // On a body in the field's color the pink pales, so it shows on a pink field too.
    val blush = if (color == palette.field && color.luminance() > 0.4f) lerp(palette.pink, Color.White, 0.5f) else palette.pink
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
    val nya = remember(measurer, palette) {
        measurer.measure(
            "にゃ",
            TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = palette.onCandy, localeList = JapaneseLocale),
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
                val heart = heartPath(unit)
                val z = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(3f * unit, 0f)
                    lineTo(0f, 3f * unit)
                    lineTo(3f * unit, 3f * unit)
                }
                val body = if (peek) CatShapes.rising else CatShapes.loaf
                val mouth = if (mood == MascotMood.Oops) CatShapes.frown else CatShapes.mouth
                val eyes = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind {
                    val petting = pet.value < 1f
                    val turn = follow.value
                    // The head tilts toward the touch, unless it is joined to a sheet.
                    rotate(if (peek) 0f else turn.x * 5f, pivot = p(22f, 36f)) {
                        withTransform({
                            translate(top = 7.4f * unit)
                            scale(0.22f * unit, 0.22f * unit, pivot = Offset.Zero)
                        }) {
                            with(CatDress) { drawBehind(costume, palette) }
                            for (side in 0..1) {
                                val flick = if (twitchSide.intValue == side) twitch.value * -9f else 0f
                                scale(if (side == 0) 1f else -1f, 1f, pivot = Offset(100f, 0f)) {
                                    rotate(flick, pivot = Offset(48f, 60f)) {
                                        drawPath(CatShapes.ear, color)
                                        drawPath(CatShapes.earInside, blush)
                                    }
                                }
                            }
                            drawPath(body, color)
                            translate(left = turn.x * 5f + look.value * 7f, top = turn.y * 3f) {
                                when {
                                    petting || mood == MascotMood.Happy -> drawPath(CatShapes.smiling, ink, style = eyes)
                                    mood == MascotMood.Sleepy -> drawPath(CatShapes.asleep, ink, style = eyes)
                                    else -> for (x in listOf(64f, 136f)) {
                                        val open = 9f * blink.value
                                        drawOval(ink, topLeft = Offset(x - 7.5f, 82f - open), size = Size(15f, open * 2))
                                        if (blink.value > 0.6f) drawCircle(color, radius = 2.6f, center = Offset(x + 2.5f, 78.5f))
                                    }
                                }
                                for (x in listOf(43f, 157f)) {
                                    val puff = if (petting) 1.25f else 1f
                                    drawOval(blush, topLeft = Offset(x - 10f * puff, 99f - 6f * puff), size = Size(20f * puff, 12f * puff))
                                }
                                drawPath(mouth, ink, style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                            with(CatDress) {
                                if (costume != UnitColor.VIRTUAL_SINGER) drawFor(costume, ink, color, palette) else if (!peek) drawFor(season, palette)
                            }
                        }
                    }
                    if (mood == MascotMood.Sleepy) {
                        for (index in 0..1) {
                            val t = (drift.value + index * 0.5f) % 1f
                            val scale = 0.7f + t * 0.6f
                            translate(left = (39f + t * 5f) * unit, top = (14f - t * 14f) * unit) {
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
                                drawPath(heart, palette.pink.copy(alpha = (1f - t) * 0.95f).let { if (grow < 1f) it.copy(alpha = it.alpha * grow) else it })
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
                        drawBubble(left, top, width, height, pop, fade, palette.lemon) {
                            drawText(nya, topLeft = Offset(left + 4f * unit, top + 1.5f * unit), alpha = fade)
                        }
                    }
                }
            },
    )
}

/** The cat on a 200 by 131 grid, facing the reader. The right ear is the left one mirrored. */
private object CatShapes {
    val ear = path("M22 84 29 15c1-8 8-10 14-5l36 29 6 40Z")
    val earInside = path("M35 45 39 25q1-3 3.5-1L60 38q-14 1-25 7Z")

    /** The body on its own, with a round bottom. */
    val loaf = path("M100 131C40 131 9 130 9 101 9 57 46 32 100 32s91 25 91 69c0 29-31 30-91 30Z")

    /** The body joined to what is under it. */
    val rising = path("M-14 131C2 131 9 122 9 106 9 58 46 32 100 32s91 26 91 74c0 16 7 25 23 25Z")
    val smiling = path("M56 84q8-10 16 0M128 84q8-10 16 0")
    val asleep = path("M56 81q8 8 16 0M128 81q8 8 16 0")
    val mouth = path("M90 93q5 7 10 0 5 7 10 0")
    val frown = path("M92 98q8-7 16 0")

    fun path(data: String) = PathParser().parsePathString(data).toPath()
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
        drawPath(tail, fill.copy(alpha = fade))
        drawPath(bubble, fill.copy(alpha = fade))
        text()
    }
}

/**
 * What the cat wears, on the grid of [CatShapes]: the season's accessory or a unit's costume.
 * Small pieces are drawn around the origin, and [clip] pins them where an ear meets the head.
 * The website draws the costumes with the same paths, in CatArt.astro.
 */
private object CatDress {
    private val beret = CatShapes.path("M-36 1C-60 -8 -50 -37 0 -38C50 -38 62 -12 38 2Q0 -11 -36 1Z")
    private val beretStem = CatShapes.path("M2 -36Q3 -43 9 -46")
    private val beretGlint = CatShapes.path("M-30 -20Q-22 -28 -10 -29")
    private val beretBand = CatShapes.path("M-34 1Q0 -10 36 1")
    private val beretStuds = CatShapes.path("M-27 -2h.1M-16 -4h.1M-5 -5h.1M7 -5h.1M18 -4h.1")
    private val beretChain = CatShapes.path("M32 2h.1M31 6h.1M32 10h.1M34 14h.1")

    private val star = CatShapes.path(
        "M-1.7 -16.8Q0 -20 1.7 -16.8L6.2 -8.5L15.4 -6.8Q19 -6.2 16.5 -3.5L10 3.2L11.3 12.6" +
            "Q11.8 16.2 8.5 14.6L0 10.5L-8.5 14.6Q-11.8 16.2 -11.3 12.6L-10 3.2L-16.5 -3.5Q-19 -6.2 -15.4 -6.8L-6.2 -8.5Z",
    )
    private val starGlint = CatShapes.path("M-6.5 -3.5L-2 -9")

    private val heartArms = CatShapes.path("M52 40L36 50M148 40L164 50M92 38Q100 33 108 38")
    private val heartLens = CatShapes.path("M0 14C-22 0 -20 -16 -9 -16Q-3 -16 0 -10Q3 -16 9 -16C20 -16 22 0 0 14Z")
    private val heartGlint = CatShapes.path("M-9 -7L-5 -10")

    private val capBrim = CatShapes.path("M36 -20Q78 -22 84 -2Q84 6 74 4L36 6Z")
    private val capLeft = CatShapes.path("M-42 4C-46 -30 -24 -48 0 -48V-9Q-22 -7 -42 4Z")
    private val capRight = CatShapes.path("M42 4C46 -30 24 -48 0 -48V-9Q22 -7 42 4Z")
    private val capEdge = CatShapes.path("M-42 4C-46 -30 -24 -48 0 -48S46 -30 42 4")
    private val capButton = CatShapes.path("M-4.5 -48a4.5 4.5 0 1 0 9 0a4.5 4.5 0 1 0 -9 0Z")
    private val capOpening = CatShapes.path("M-17 -7C-17 -27 17 -27 17 -7Q0 -10 -17 -7Z")
    private val capOpeningEdge = CatShapes.path("M-17 -7C-17 -27 17 -27 17 -7")
    private val capStrap = CatShapes.path("M-41 3Q0 -15 41 3")
    private val capHoles = CatShapes.path("M-7 -6.5h.1M0 -7h.1M7 -6.5h.1")

    private val crown = CatShapes.path("M-19 1L-24 -38Q-24 -42 -20 -43Q0 -48 20 -43Q24 -42 24 -38L19 1Z")
    private val hatStripes = CatShapes.path("M-15 2L-19 -43.2L-9.6 -45L-7.5 3ZM0 3.5V-45.5L9.6 -45L7.5 3ZM15 2L19 -43.2L20 -43Q24 -42 24 -38L19 1Z")
    private val hatBand = CatShapes.path("M-20.5 -12Q0 -7 20.5 -12L19 1Q0 6 -19 1Z")
    private val brim = CatShapes.path("M-34 0Q0 12 34 0")

    private val moon = CatShapes.path("M5 -15A15 15 0 1 0 14 7A12 12 0 0 1 5 -15Z")
    private val headband = CatShapes.path("M12 84C16 52 50 32 100 32s84 20 88 52")
    private val headbandPad = CatShapes.path("M78 32.5Q100 30 122 32.5")
    private val micArm = CatShapes.path("M12 100Q18 121 58 118")
    private val mic = CatShapes.path("M54 118a7 5.5 0 1 0 14 0a7 5.5 0 1 0 -14 0Z")
    private val earCups = CatShapes.path("M3 74h8q12 0 12 12v10q0 12 -12 12h-8q-10 0 -10 -10v-14q0 -10 10 -10ZM197 74h-8q-12 0 -12 12v10q0 12 12 12h8q10 0 10 -10v-14q0 -10 -10 -10Z")
    private val earCupBacks = CatShapes.path("M3 74h1v34h-1q-10 0 -10 -10v-14q0 -10 10 -10ZM197 74h-1v34h1q10 0 10 -10v-14q0 -10 -10 -10Z")

    private val petal = CatShapes.path("M0 -1C-7 -5 -10 -13 -6 -18Q-3.5 -20.5 0 -17.5Q3.5 -20.5 6 -18C10 -13 7 -5 0 -1Z")
    private val blossomHeart = CatShapes.path("M-4 0a4 4 0 1 0 8 0a4 4 0 1 0 -8 0Z")

    private val bowTails = CatShapes.path("M-2 2L-12 20L-5 18L-1 22L2 4ZM2 2L12 20L5 18L1 22L-2 4Z")
    private val bowLoops = CatShapes.path("M0 0C-6 -11 -18 -16 -23 -12C-27 -8 -27 8 -23 12C-18 15 -6 10 0 0ZC6 -11 18 -16 23 -12C27 -8 27 8 23 12C18 15 6 10 0 0Z")
    private val bowKnot = CatShapes.path("M-6 0a6 6.5 0 1 0 12 0a6 6.5 0 1 0 -12 0Z")

    private val leafStem = CatShapes.path("M0 4Q0 12 3 18")
    private val leaf = CatShapes.path(
        "M0 8Q-7.6 10 -15 8Q-12.6 0.7 -9.5 -0.2Q-15.5 -1.4 -18.2 -10.5Q-8.9 -12.7 -4.7 -8.2Q-7.5 -16.1 0 -24" +
            "Q7.5 -16.1 4.7 -8.2Q8.9 -12.7 18.2 -10.5Q15.5 -1.4 9.5 -0.2Q12.6 0.7 15 8Q7.6 10 0 8Z",
    )

    private val scarfTail = CatShapes.path("M134 124L154 121Q158 136 160 151Q160 154 157 154.5L143 156.5Q140 157 139.5 154Q138 138 134 124Z")
    private val scarfTailStripe = CatShapes.path("M141 145L155.5 143")
    private val scarf = CatShapes.path("M14 106Q100 124 186 106Q193 105 194 112L195 121Q195 127 189 128Q100 146 11 128Q5 127 5 121L6 112Q7 105 14 106Z")
    private val scarfStripes = CatShapes.path("M34 114.2L37.3 127.7M60 117.6L62 131.1M86 119.3L86.7 132.8M112 119.3L111.4 132.8M174 112.8L170.3 126.3")
    private val scarfKnot = CatShapes.path("M137 111L149 109Q156 108 157 115L159 127Q160 134 153 135L141 137Q134 138 133 131L131 119Q130 112 137 111Z")

    private fun DrawScope.clip(x: Float, y: Float, tilt: Float, size: Float = 1f, draw: DrawScope.() -> Unit) =
        withTransform({
            translate(x, y)
            rotate(tilt, Offset.Zero)
            scale(size, size, Offset.Zero)
        }, draw)

    private fun DrawScope.line(path: Path, color: Color, width: Float) =
        drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

    private fun DrawScope.drawStar(palette: JishoPalette) {
        drawPath(star, palette.lemon)
        line(starGlint, Color.White, 3f)
    }

    /** The part of the unit's costume that is behind the cat: the brim of the backwards cap. */
    fun DrawScope.drawBehind(costume: UnitColor, palette: JishoPalette) {
        if (costume == UnitColor.VIVID_BAD_SQUAD) clip(100f, 33f, -7f) { drawPath(capBrim, palette.rose) }
    }

    /** The unit's costume, as one thing to wear that hints at it. */
    fun DrawScope.drawFor(costume: UnitColor, ink: Color, body: Color, palette: JishoPalette) {
        when (costume) {
            UnitColor.VIRTUAL_SINGER -> Unit
            // A beret with a studded leather band and a star on a chain.
            UnitColor.LEO_NEED -> clip(100f, 35f, -8f) {
                line(beretStem, palette.rose, 6f)
                drawPath(beret, palette.pink)
                line(beretGlint, Color.White, 4f)
                line(beretBand, palette.onCandy, 10f)
                line(beretStuds, palette.lemon, 5f)
                line(beretChain, palette.lemon, 2.6f)
                clip(36f, 24f, 10f, size = 0.55f) { drawStar(palette) }
                clip(32f, -6f, 14f, size = 0.7f) { drawStar(palette) }
            }
            // An idol's heart glasses, pushed up on the forehead.
            UnitColor.MORE_MORE_JUMP -> {
                line(heartArms, palette.rose, 5f)
                for (side in listOf(-1f, 1f)) clip(100f + side * 28f, 43f, side * 6f, size = 1.25f) {
                    drawPath(heartLens, palette.pink)
                    line(heartLens, palette.rose, 4.5f)
                    line(heartGlint, Color.White, 3f)
                }
            }
            // A two-tone cap worn backwards, with its opening over the forehead.
            UnitColor.VIVID_BAD_SQUAD -> clip(100f, 36f, -7f) {
                drawPath(capLeft, Color.White)
                drawPath(capRight, palette.onCandy)
                line(capEdge, ink, 3f)
                drawPath(capButton, palette.rose)
                drawPath(capOpening, body)
                line(capOpeningEdge, palette.rose, 3.4f)
                line(capStrap, palette.rose, 9f)
                line(capHoles, Color.White, 2.2f)
                clip(25f, -25f, 10f, size = 0.5f) { line(star, palette.lemon, 5f) }
            }
            // A theme park showman's hat in circus stripes, with a star.
            UnitColor.WONDERLANDS_SHOWTIME -> clip(100f, 33f, -7f) {
                drawPath(crown, palette.lemon)
                drawPath(hatStripes, palette.pink)
                drawPath(hatBand, ink)
                line(brim, ink, 8f)
                clip(0f, -6f, 0f, size = 0.62f) { drawStar(palette) }
            }
            // A headset for the call at 25:00. A crescent moon sits on its band.
            UnitColor.NIGHTCORD -> {
                line(headband, ink, 9f)
                line(headbandPad, palette.lilac.strong, 13f)
                line(micArm, ink, 5f)
                drawPath(mic, palette.lilac.strong)
                drawPath(earCups, palette.lilac.strong)
                drawPath(earCupBacks, ink)
                clip(100f, 21f, -12f) { drawPath(moon, palette.lemon) }
            }
        }
    }

    fun DrawScope.drawFor(season: Season, palette: JishoPalette) {
        when (season) {
            Season.Spring -> clip(72f, 42f, -10f) {
                for (i in 0 until 5) rotate(i * 72f, pivot = Offset.Zero) { drawPath(petal, palette.pink) }
                drawPath(blossomHeart, palette.lemon)
            }
            Season.Summer -> clip(128f, 43f, 14f) {
                drawPath(bowTails, palette.lemon)
                drawPath(bowLoops, palette.lemon)
                drawPath(bowKnot, palette.pink)
            }
            Season.Autumn -> clip(72f, 44f, -16f) {
                line(leafStem, palette.rose, 3.5f)
                drawPath(leaf, palette.rose)
            }
            Season.Winter -> {
                drawPath(scarfTail, palette.pink)
                line(scarfTailStripe, palette.lemon, 4f)
                drawPath(scarf, palette.pink)
                line(scarfStripes, palette.lemon, 4f)
                drawPath(scarfKnot, palette.rose)
            }
        }
    }
}
