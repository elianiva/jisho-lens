package com.elianiva.jisholens.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.semantics.semantics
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
import com.elianiva.jisholens.ui.theme.headword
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

/** Makes an Anki note. It turns into a mint In Anki with a check once it is sent. */
@Composable
fun AnkiButton(
    sentKey: Any,
    onMine: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val palette = MaterialTheme.palette
    val haptic = LocalHapticFeedback.current
    var sent by remember(sentKey) { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val container by animateColorAsState(
        if (sent) palette.mint.wash else MaterialTheme.colorScheme.onSurface,
        label = "anki-container",
    )
    val content by animateColorAsState(
        if (sent) palette.mint.strong else MaterialTheme.colorScheme.surface,
        label = "anki-content",
    )
    Box(
        modifier
            .pressScale(source)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(container)
            .clickable(interactionSource = source, indication = null, role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onMine()
                sent = true
            }
            .clearAndSetSemantics {
                this.contentDescription = contentDescription
                if (sent) stateDescription = "In Anki"
                role = Role.Button
                onClick { haptic.performHapticFeedback(HapticFeedbackType.Confirm); onMine(); sent = true; true }
            }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = sent,
            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith fadeOut() },
            label = "anki-label",
        ) { done ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (done) Icon(Icons.Rounded.Check, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
                Text(
                    text = if (done) "In Anki" else "Add to Anki",
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = content,
                )
            }
        }
    }
}

/** A round quiet button: a tap does one thing, and a long press can do a second. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SoftCircleButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    container: Color = MaterialTheme.palette.faint,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    Box(
        modifier
            .pressScale(source, pressed = 0.9f)
            .size(48.dp)
            .clip(CircleShape)
            .background(container)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onLongClickLabel = longClickLabel,
                onLongClick = onLongClick?.let { long ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        long()
                    }
                },
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides tint,
            content = content,
        )
    }
}

/** A round-ended text button. The ink one is the main action; the faint one is the rest. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ink: Boolean = false,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    val container = if (ink) MaterialTheme.colorScheme.onSurface else MaterialTheme.palette.faint
    val content = if (ink) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface
    Row(
        modifier
            .pressScale(source)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(container)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clickable(interactionSource = source, indication = null, role = Role.Button, enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides content,
                content = icon,
            )
        }
        Text(text, style = MaterialTheme.typography.labelLargeEmphasized, color = content)
    }
}

/** A Japanese word on a small white pill that gives when pressed, for recent words. */
@Composable
fun WordPill(word: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    Text(
        text = word,
        modifier = modifier
            .pressScale(source)
            .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, radius = 50)
            .clickable(interactionSource = source, indication = null, onClickLabel = "Look up $word", onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        style = MaterialTheme.typography.titleMediumEmphasized.headword,
    )
}
