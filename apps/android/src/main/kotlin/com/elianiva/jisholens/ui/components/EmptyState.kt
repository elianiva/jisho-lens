package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import com.elianiva.jisholens.ui.theme.Space
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.ui.theme.palette

/**
 * A screen with nothing to show yet: the cat in the mood that fits, floating a little over
 * its own shadow, then a title, an optional line, and an optional action.
 */
@Composable
fun EmptyState(
    mood: MascotMood,
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val faint = MaterialTheme.palette.faint
    // Read only while drawing, so the float moves the cat and its shadow without recomposing
    // the screen every frame.
    val float = if (LocalDecorativeMotion.current) {
        rememberInfiniteTransition(label = "empty-float").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
            label = "empty-float-y",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    Column(
        modifier = modifier.padding(Space.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Box(Modifier.size(110.dp, 96.dp), contentAlignment = Alignment.TopCenter) {
            Canvas(Modifier.align(Alignment.BottomCenter).size(76.dp, 10.dp)) {
                val shrink = 1f - float.value * 0.18f
                val width = size.width * shrink
                drawOval(faint, Offset((size.width - width) / 2, 0f), Size(width, size.height))
            }
            Mascot(
                mood = mood,
                modifier = Modifier
                    .padding(top = Space.sm)
                    .size(88.dp, 72.dp)
                    .graphicsLayer { translationY = -float.value * 6.dp.toPx() },
            )
        }
        Text(
            text = title,
            modifier = Modifier.padding(top = Space.md),
            style = MaterialTheme.typography.headlineSmallEmphasized,
            textAlign = TextAlign.Center,
        )
        if (body != null) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Column(Modifier.padding(top = Space.md)) { action() }
        }
    }
}

/** Puts [content] about 40% of the way down, with the larger share of the space below, where an empty state reads as centred. */
@Composable
fun TwoFifthsDown(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(2f))
        content()
        Spacer(Modifier.weight(3f))
    }
}
