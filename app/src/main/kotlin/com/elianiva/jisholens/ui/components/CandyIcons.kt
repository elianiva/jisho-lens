package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The app's own icons, solid on a 24 by 24 grid. The magnifier and the camera wear the cat's ears. */
enum class CandyGlyph(data: String) {
    Lookup(
        "M4.1 6.2 3.7 1.6c0-.7.6-1 1.1-.6l3 2.2a8.6 8.6 0 0 1 5.4 0l3-2.2c.5-.4 1.1 0 1.1.6l-.4 4.6a8.3 8.3 0 0 1 .5 8.6l4.9 4.9a1.9 1.9 0 0 1-2.7 2.7l-5-5A8.4 8.4 0 0 1 4.1 6.2Z" +
            "M7.4 9.4a1.3 1.3 0 1 0 0 2.6 1.3 1.3 0 0 0 0-2.6ZM13.6 9.4a1.3 1.3 0 1 0 0 2.6 1.3 1.3 0 0 0 0-2.6Z",
    ),
    Scan(
        "M3.4 7.4 4 2.6c.1-.7.8-.9 1.2-.4L9 6h6l3.8-3.8c.4-.5 1.1-.3 1.2.4l.6 4.8A3 3 0 0 1 23 10.3v8.2a3 3 0 0 1-3 3H4a3 3 0 0 1-3-3v-8.2a3 3 0 0 1 2.4-2.9Z" +
            "M12 9a5 5 0 1 0 0 10 5 5 0 0 0 0-10ZM12 11.6a2.4 2.4 0 1 1 0 4.8 2.4 2.4 0 0 1 0-4.8Z",
    ),
    Read(
        "M11 5.2C8.6 3.5 5.3 3 2.2 3.6c-.7.1-1.2.7-1.2 1.4v13.2c0 .9.8 1.5 1.7 1.4 2.9-.5 5.7 0 8.3 1.6V5.2Z" +
            "M13 5.2v16c2.6-1.6 5.4-2.1 8.3-1.6.9.1 1.7-.5 1.7-1.4V5c0-.7-.5-1.3-1.2-1.4C18.7 3 15.4 3.5 13 5.2Z",
    ),
    Settings(
        "M3 5h9.3a3.5 3.5 0 0 1 6.4 0H21a1.5 1.5 0 0 1 0 3h-2.3a3.5 3.5 0 0 1-6.4 0H3a1.5 1.5 0 0 1 0-3Z" +
            "M3 16h2.3a3.5 3.5 0 0 1 6.4 0H21a1.5 1.5 0 0 1 0 3h-9.3a3.5 3.5 0 0 1-6.4 0H3a1.5 1.5 0 0 1 0-3Z",
    ),
    Camera(
        "M8.5 3h7l1.8 3H20a3 3 0 0 1 3 3v9a3 3 0 0 1-3 3H4a3 3 0 0 1-3-3V9a3 3 0 0 1 3-3h2.7l1.8-3Z" +
            "M12 8.5a4.7 4.7 0 1 0 0 9.4 4.7 4.7 0 0 0 0-9.4Z",
    ),
    Gallery(
        "M4 3h16a3 3 0 0 1 3 3v12a3 3 0 0 1-3 3H4a3 3 0 0 1-3-3V6a3 3 0 0 1 3-3Z" +
            "M7.5 6.5a2.2 2.2 0 1 0 0 4.4 2.2 2.2 0 0 0 0-4.4ZM4 18h16v-2.5L15.5 10l-5 6L7.5 13 4 16.5V18Z",
    ),
    ;

    /** Even-odd, so the shapes inside an outline are holes. */
    val path = PathParser().parsePathString(data).toPath().apply { fillType = PathFillType.EvenOdd }
}

/** One of the app's own icons, in the color of the text around it. */
@Composable
fun CandyIcon(glyph: CandyGlyph, modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = LocalContentColor.current) {
    Canvas(modifier.size(size)) {
        val unit = this.size.width / 24f
        scale(unit, unit, pivot = Offset.Zero) { drawPath(glyph.path, tint) }
    }
}
