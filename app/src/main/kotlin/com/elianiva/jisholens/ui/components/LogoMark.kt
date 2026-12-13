package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import com.elianiva.jisholens.R
import com.elianiva.jisholens.ui.theme.palette

/**
 * The Jisho Lens mark: the launcher icon's foreground on a tile in the unit's color. The
 * foreground's canvas is 108 dp, of which a launcher shows the middle 72, so it is drawn
 * at 1.5 times the tile and cut to it.
 */
@Composable
fun LogoMark(modifier: Modifier = Modifier, contentDescription: String? = null) {
    val image = MaterialTheme.palette.logo
    Box(
        modifier
            .clip(RoundedCornerShape(percent = 30))
            .background(Brush.verticalGradient(listOf(lerp(image, Color.White, 0.25f), image))),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize().scale(1.5f),
        )
    }
}
