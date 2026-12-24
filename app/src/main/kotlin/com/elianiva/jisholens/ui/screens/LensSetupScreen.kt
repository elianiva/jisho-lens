package com.elianiva.jisholens.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.elianiva.jisholens.R
import com.elianiva.jisholens.dictionary.Furigana
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.PitchAccent
import com.elianiva.jisholens.lens.LensActivity
import com.elianiva.jisholens.lens.StatusPill
import com.elianiva.jisholens.lens.VeilBrush
import com.elianiva.jisholens.lens.isLensAssistant
import com.elianiva.jisholens.lens.openAssistantSettings
import com.elianiva.jisholens.ui.components.CompactEntryCard
import com.elianiva.jisholens.ui.components.FieldHeader
import com.elianiva.jisholens.ui.components.LocalCardLift
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion
import com.elianiva.jisholens.ui.components.LocalWordStudy
import com.elianiva.jisholens.ui.components.LogoMark
import com.elianiva.jisholens.ui.components.MascotMood
import com.elianiva.jisholens.ui.components.PageDots
import com.elianiva.jisholens.ui.components.PeekingMascot
import com.elianiva.jisholens.ui.components.PillButton
import com.elianiva.jisholens.ui.components.RisingCat
import com.elianiva.jisholens.ui.components.StatusField
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.ScanColors
import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.headword
import com.elianiva.jisholens.ui.theme.palette
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

/** Where the reader is in the setup. Steps on the same [page] change it in place. */
enum class LensSetupStep(val page: Int) {
    /** A drawn message under the lens, with one word to tap. */
    Try(0),

    /** The word's entry is open. */
    Word(0),

    /** What to choose in Android's settings. */
    Choose(1),

    /** Back from the settings with another assistant still chosen. */
    Missed(1),

    /** The same message without the lens, to call the real one over. */
    Practice(2),
}

/**
 * Teaches the screen lens and turns it on. Android has no dialog that makes an app the
 * assistant, so the reader has to find it in the settings, and tries a word first to know why.
 */
@Composable
fun LensSetupScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableStateOf(LensSetupStep.Try) }
    var asked by rememberSaveable { mutableStateOf(false) }
    var readBefore by rememberSaveable { mutableIntStateOf(0) }

    fun practice() {
        readBefore = LensActivity.pagesRead
        step = LensSetupStep.Practice
    }

    LifecycleResumeEffect(step) {
        when {
            step.page == LensSetupStep.Choose.page && asked ->
                if (context.isLensAssistant()) practice() else step = LensSetupStep.Missed
            // The lens opened over the practice page and closed again, so the gesture works.
            step == LensSetupStep.Practice && LensActivity.pagesRead > readBefore -> onDone()
        }
        onPauseOrDispose {}
    }

    LensSetupContent(
        step = step,
        onTapWord = { step = LensSetupStep.Word },
        onUseAnywhere = { if (context.isLensAssistant()) practice() else step = LensSetupStep.Choose },
        onOpenSettings = {
            asked = true
            context.openAssistantSettings()
        },
        onSkip = onDone,
        // A button bar takes taps, and the bar of gesture navigation lets them through.
        homeButton = WindowInsets.tappableElement.getBottom(LocalDensity.current) > 0,
        // One UI 7, on Android 15, is the first whose Side button can open the digital assistant.
        sideButton = Build.MANUFACTURER.equals("samsung", ignoreCase = true) && Build.VERSION.SDK_INT >= 35,
    )
}

@Composable
fun LensSetupContent(
    step: LensSetupStep,
    onTapWord: () -> Unit,
    onUseAnywhere: () -> Unit,
    onOpenSettings: () -> Unit,
    onSkip: () -> Unit,
    homeButton: Boolean = false,
    sideButton: Boolean = false,
) {
    AnimatedContent(
        targetState = step,
        contentKey = { it.page },
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
        label = "lens-setup",
    ) { shown ->
        when (shown.page) {
            LensSetupStep.Try.page -> TryPage(open = shown == LensSetupStep.Word, onTapWord, onUseAnywhere, onSkip)
            LensSetupStep.Choose.page -> ChoosePage(missed = shown == LensSetupStep.Missed, onOpenSettings, onSkip)
            else -> PracticePage(homeButton, sideButton, onSkip)
        }
    }
}

@Composable
private fun TryPage(open: Boolean, onTapWord: () -> Unit, onUseAnywhere: () -> Unit, onSkip: () -> Unit) = MessagePage(onTapWord, onSkip) {
    // Cards float over the page, as they do in the lens. The sample entry leaves out the reader's own history.
    CompositionLocalProvider(LocalCardLift provides 10.dp, LocalWordStudy provides null) {
        AnimatedContent(
            targetState = open,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(Space.lg),
            transitionSpec = { (slideInVertically { it / 3 } + fadeIn()) togetherWith fadeOut(tween(120)) using null },
            contentAlignment = Alignment.BottomCenter,
            label = "lens-setup-card",
        ) { entry ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                if (entry) {
                    PeekingMascot(
                        key = Taberu.expression,
                        mood = MascotMood.Happy,
                        modifier = Modifier.align(Alignment.TopEnd).offset(x = (-26).dp, y = (-31).dp),
                    )
                    CompactEntryCard(Taberu, onExpand = null) {
                        PillButton("Use it in any app", onClick = onUseAnywhere, modifier = Modifier.fillMaxWidth(), main = true)
                    }
                } else {
                    StatusPill("Tap $TARGET", MascotMood.Idle)
                }
            }
        }
    }
}

@Composable
private fun ChoosePage(missed: Boolean, onOpenSettings: () -> Unit, onSkip: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            // Only this part scrolls, so the button is in sight on a short screen too.
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                FieldHeader {
                    Spacer(Modifier.statusBarsPadding().height(218.dp))
                    RisingCat(236.dp, if (missed) MascotMood.Oops else MascotMood.Idle)
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(Space.sm),
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    ) { Text("Skip") }
                }
                Column(
                    Modifier.offset(y = -Space.md).padding(horizontal = Space.screen),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Space.xxl),
                ) {
                    Text(
                        text = if (missed) "Jisho Lens is\nnot chosen yet" else "Make Jisho Lens\nyour assistant",
                        style = MaterialTheme.typography.displaySmallEmphasized,
                        textAlign = TextAlign.Center,
                    )
                    AssistantList()
                }
            }
            PillButton("Open settings", onClick = onOpenSettings, modifier = Modifier.padding(horizontal = Space.screen, vertical = Space.md).fillMaxWidth(), main = true)
            PageDots(count = 3, selected = LensSetupStep.Choose.page, Modifier.padding(bottom = Space.md))
        }
        StatusField()
    }
}

/** A picture of the list in Android's settings, with the right choice made. */
@Composable
private fun AssistantList() {
    val name = stringResource(R.string.app_name)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(Space.md)
            .clearAndSetSemantics { contentDescription = "In the list of assistants, choose $name" },
    ) {
        for (other in listOf("None", "Google")) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                AssistantRow(selected = false) { Text(other, style = MaterialTheme.typography.titleMedium) }
            }
        }
        AssistantRow(
            selected = true,
            Modifier.clip(RoundedCornerShape(Radius.lg - Space.md)).background(MaterialTheme.colorScheme.surface),
        ) {
            LogoMark(Modifier.size(32.dp))
            Text(name, style = MaterialTheme.typography.titleMediumEmphasized)
        }
    }
}

@Composable
private fun AssistantRow(selected: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Space.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.palette.rose, unselectedColor = LocalContentColor.current),
        )
        content()
    }
}

@Composable
private fun PracticePage(homeButton: Boolean, sideButton: Boolean, onSkip: () -> Unit) = MessagePage(onTapWord = null, onSkip) {
    val rose = MaterialTheme.palette.rose
    val drawn = if (LocalDecorativeMotion.current) {
        rememberInfiniteTransition(label = "gesture").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                keyframes {
                    durationMillis = 1800
                    0f at 0 using FastOutSlowInEasing
                    1f at 900
                    1f at 1800
                },
            ),
            label = "gesture-arrow",
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }
    // Below the middle, to stay clear of the message on a short screen.
    Column(
        Modifier.align(BiasAlignment(0f, 0.2f)).padding(horizontal = Space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Text(
            text = if (homeButton) "Hold the\nhome button" else "Swipe up\nfrom a corner",
            style = MaterialTheme.typography.displaySmallEmphasized,
            textAlign = TextAlign.Center,
        )
        // Android does not say which gesture a phone uses, so the reader has to know there are others.
        Text(
            text = "Every phone is different.\n" + if (sideButton) {
                "To use the Side button, set its long press to Digital assistant in Settings."
            } else {
                "On some, hold the power button."
            },
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
    }
    if (homeButton) {
        Canvas(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = Space.lg).size(ARROW.dp)) {
            arrow(DownArrow, rose, drawn.value)
        }
    } else {
        Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(148.dp)) {
            for (side in listOf(1f, -1f)) scale(side, 1f) {
                drawCircle(rose, 44.dp.toPx(), Offset(0f, size.height))
                translate(36.dp.toPx(), size.height - (36 + ARROW).dp.toPx()) { arrow(CornerArrow, rose, drawn.value) }
            }
        }
    }
}

/**
 * A chat in some other app. Under the lens its words are marked and [TARGET] can be tapped;
 * without [onTapWord] it is the plain page.
 */
@Composable
private fun MessagePage(onTapWord: (() -> Unit)?, onSkip: () -> Unit, content: @Composable BoxScope.() -> Unit) = ScanColors {
    val colors = MaterialTheme.colorScheme
    val lens = onTapWord != null
    CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
        Box(Modifier.fillMaxSize().background(colors.surface)) {
            Row(
                Modifier.fillMaxWidth().background(colors.surfaceContainerLow).statusBarsPadding().height(CHAT_BAR).padding(horizontal = Space.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.palette.lilac.wash))
                Text("ゆき", style = MaterialTheme.typography.titleMediumEmphasized.headword)
            }
            // Under the message, which stays bright because it is what to tap.
            if (lens) Spacer(Modifier.fillMaxSize().background(VeilBrush))
            Column(
                Modifier
                    .statusBarsPadding()
                    .padding(start = Space.lg, top = CHAT_BAR + Space.xxxl, end = Space.lg)
                    .clip(RoundedCornerShape(Radius.lg))
                    .background(colors.surfaceContainerLow)
                    .padding(Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Message.forEach { line -> FlowRow { line.forEach { Word(it, lens, onTapWord) } } }
            }
            PillButton(
                "Skip",
                onClick = onSkip,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(Space.lg),
                quiet = if (lens) colors.surfaceContainerLow else MaterialTheme.palette.faint,
            )
            content()
        }
    }
}

/** A piece of the message, with the lens's wash behind it when it is a word. */
@Composable
private fun Word(text: String, lens: Boolean, onTap: (() -> Unit)?) {
    val palette = MaterialTheme.palette
    val style = MaterialTheme.typography.headlineSmallEmphasized.headword
    val shape = RoundedCornerShape(Radius.xs)
    when {
        text == TARGET && onTap != null -> {
            val wash = if (LocalDecorativeMotion.current) {
                rememberInfiniteTransition(label = "target").animateColor(
                    initialValue = palette.soda,
                    targetValue = palette.pink,
                    animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
                    label = "target-wash",
                ).value
            } else {
                palette.soda
            }
            Text(
                text,
                Modifier.clip(shape).background(wash).clickable(onClickLabel = "Look it up", role = Role.Button, onClick = onTap),
                style = style,
                color = palette.onCandy,
            )
        }
        lens && text.length > 1 -> Text(text, Modifier.clip(shape).background(palette.sky.strong.copy(alpha = 0.12f)), style = style)
        else -> Text(text, style = style)
    }
}

/** Draws [path], from its [ARROW] grid in dp, up to the [drawn] share of each stroke. */
private fun DrawScope.arrow(path: Path, color: Color, drawn: Float) {
    if (drawn <= 0f) return
    val dash = 150f
    scale(density, density, pivot = Offset.Zero) {
        drawPath(
            path,
            color,
            style = Stroke(
                width = 9f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash), dash * (1f - drawn)),
            ),
        )
    }
}

private val CHAT_BAR = 84.dp
private const val ARROW = 96
private val CornerArrow = PathParser().parsePathString("M10 86Q62 78 78 22M58 38 78 20 92 44").toPath()
private val DownArrow = PathParser().parsePathString("M48 8V84M26 62 48 86 70 62").toPath()

private const val TARGET = "食べた"
private val Message = listOf(listOf("昨日", "、", "友達", "と"), listOf("ラーメン", "を", TARGET, "。"))

/** The entry for [TARGET], fixed so that the try works with any dictionary. */
private val Taberu = Entry(
    termId = 0,
    dictionaryId = 0,
    dictionaryTitle = "",
    expression = "食べる",
    reading = "たべる",
    ruby = Furigana.align("食べる", "たべる"),
    tags = emptyList(),
    glossary = JsonArray(listOf(JsonPrimitive("to eat"))),
    frequency = null,
    score = 0.0,
    deinflection = TARGET,
    deinflectionReasons = listOf("past"),
    deinflectionForms = listOf(TARGET, "食べる"),
    pitch = listOf(PitchAccent(reading = "たべる", position = 2)),
)
