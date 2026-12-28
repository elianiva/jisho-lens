package com.elianiva.jisholens.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow

/** Where the last finger touched the window. Every cat on screen looks at it. */
@Stable
class Gaze {
    var target by mutableStateOf<Offset?>(null)
}

val LocalGaze = staticCompositionLocalOf<Gaze?> { null }

/**
 * Reports every touch inside this node to [gaze], in window coordinates. It only watches:
 * it reads the early pass and consumes nothing, so taps and scrolls below work as before.
 */
@Composable
fun Modifier.gazeSource(gaze: Gaze): Modifier {
    val origin = remember { floatArrayOf(0f, 0f) }
    return onGloballyPositioned { coordinates ->
        val position = coordinates.positionInWindow()
        origin[0] = position.x
        origin[1] = position.y
    }.pointerInput(gaze) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.pressed } ?: continue
                gaze.target = Offset(origin[0] + change.position.x, origin[1] + change.position.y)
            }
        }
    }
}
