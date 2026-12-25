package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.compose.ui.graphics.Shape
import com.elianiva.jisholens.ui.theme.Radius

/** Turns off looping decoration, for screenshots and for people who ask the system for less motion. */
val LocalDecorativeMotion = compositionLocalOf { true }

/** A decorative shape cut to one of the Material shape-library polygons. */
@Composable
fun ShapeBadge(
    polygon: RoundedPolygon,
    containerColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
) {
    Box(modifier.size(size).clip(polygon.toShape()).background(containerColor))
}

/** Shapes used to tell dictionaries apart at a glance, in rotation. */
val DictionaryShapes: List<RoundedPolygon>
    get() = listOf(
        MaterialShapes.Cookie9Sided,
        MaterialShapes.Sunny,
        MaterialShapes.Clover4Leaf,
        MaterialShapes.Flower,
        MaterialShapes.SoftBurst,
        MaterialShapes.Pentagon,
    )

@Composable
fun WithoutDecorativeMotion(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDecorativeMotion provides false, content = content)
}

/** How far cards float off what is under them. Flat in the app; the lens lifts its cards off another app's page. */
val LocalCardLift = staticCompositionLocalOf { 0.dp }

/** The card every sheet sits on: big round corners, and no shadow unless it is [lift]ed. */
fun Modifier.sheetCard(
    color: Color,
    shape: Shape = RoundedCornerShape(Radius.xl),
    lift: Dp = 0.dp,
): Modifier {
    return then(
        if (lift > 0.dp) {
            Modifier.dropShadow(shape, Shadow(radius = lift * 2, color = Color.Black, offset = DpOffset(0.dp, lift / 2), alpha = 0.28f))
        } else {
            Modifier
        },
    )
        .clip(shape)
        .background(color)
}
