package com.elianiva.jisholens.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** The choices under the two ends of a selection mark, counted from 0. They differ only while it moves. */
class StretchEnds(start: Float) {
    internal val left = Animatable(start)
    internal val right = Animatable(start)

    /** How far the mark is pulled, from 0 to 1. Read it only in draw. */
    val stretch: Float get() = (right.value - left.value).coerceIn(0f, 1f)
}

/** The ends of a mark that moves to [target]: the leading end runs ahead, and the trailing end catches up. */
@Composable
fun rememberStretchEnds(target: Int?): StretchEnds {
    val ends = remember { StretchEnds((target ?: 0).toFloat()) }
    val motion = LocalDecorativeMotion.current
    LaunchedEffect(target) {
        val to = target?.toFloat() ?: return@LaunchedEffect
        if (!motion) {
            ends.left.snapTo(to)
            ends.right.snapTo(to)
            return@LaunchedEffect
        }
        val forward = to > ends.left.value
        val lead = spring<Float>(dampingRatio = 0.55f, stiffness = 900f)
        val lag = spring<Float>(dampingRatio = 0.8f, stiffness = 260f)
        coroutineScope {
            launch { ends.left.animateTo(to, if (forward) lag else lead) }
            launch { ends.right.animateTo(to, if (forward) lead else lag) }
        }
    }
    return ends
}

/**
 * Where the mark is, over one of [count] equal cells, when it is [size] at rest with its top at 0.
 * A stretched mark gets flatter, as if pulled.
 */
fun DrawScope.stretchedMark(ends: StretchEnds, count: Int, size: Size): Rect {
    val cell = this.size.width / count
    val l = cell * (ends.left.value + 0.5f) - size.width / 2
    val r = cell * (ends.right.value + 0.5f) + size.width / 2
    val height = size.height * (1f - 0.18f * ends.stretch)
    val x = if (layoutDirection == LayoutDirection.Ltr) l else this.size.width - r
    return Rect(Offset(x, (size.height - height) / 2), Size(r - l, height))
}
