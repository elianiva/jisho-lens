package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.ui.theme.Radius
import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.palette

/** How much of the bottom of a tab the navigation bar covers. Lists end their content above it. */
val LocalBarInset = compositionLocalOf { 0.dp }

/**
 * The top of a page: the colored field, with the round top of the sheet over its lower edge.
 * What follows it on the page continues the sheet. [content] sits on the field; a cat from
 * [RisingCat] stands on the sheet.
 */
@Composable
fun FieldHeader(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxWidth().background(MaterialTheme.palette.field)) {
        content()
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(Radius.xl)
                .clip(RoundedCornerShape(topStart = Radius.xl, topEnd = Radius.xl))
                .background(MaterialTheme.colorScheme.surface),
        )
    }
}

/** The sheet itself, rising into a cat [width] wide. */
@Composable
fun BoxScope.RisingCat(width: Dp, mood: MascotMood, modifier: Modifier = Modifier, alignment: Alignment = Alignment.BottomCenter) {
    Mascot(
        mood = mood,
        // A hair into the sheet, so no line of the field shows between the two.
        modifier = modifier.align(alignment).padding(bottom = Radius.xl - 1.dp).size(width, width * 36 / 44),
        color = MaterialTheme.colorScheme.surface,
        peek = true,
    )
}

/** A tall [FieldHeader] with a big cat, and a Skip button in its corner when there is an [onSkip]. */
@Composable
fun BigCatHeader(mood: MascotMood, onSkip: (() -> Unit)? = null) {
    FieldHeader {
        Spacer(Modifier.statusBarsPadding().height(218.dp))
        RisingCat(236.dp, mood)
        if (onSkip != null) {
            TextButton(
                onClick = onSkip,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(Space.sm),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            ) { Text("Skip") }
        }
    }
}

/** Keeps the clock on the field once the sheet scrolls under it. */
@Composable
fun StatusField(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(MaterialTheme.palette.field))
}

/** The top of a screen opened from another one: the way back, its [title], and the cat. */
@Composable
fun PageHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    FieldHeader(modifier) {
        Row(
            Modifier.statusBarsPadding().padding(start = Space.xs, top = Space.sm, end = Space.screen, bottom = Radius.xl + Space.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
            Text(title, style = MaterialTheme.typography.headlineMediumEmphasized, maxLines = 1)
        }
        RisingCat(76.dp, MascotMood.Idle, Modifier.padding(end = Space.huge), Alignment.BottomEnd)
    }
}
