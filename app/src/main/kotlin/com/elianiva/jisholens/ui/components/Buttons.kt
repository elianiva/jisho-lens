package com.elianiva.jisholens.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.ui.theme.palette

/** The big pill for a screen's one main action: ink, or faint when [tonal]. It gives a little when pressed. */
@Composable
fun LargeActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tonal: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val container = if (tonal) MaterialTheme.palette.faint else MaterialTheme.colorScheme.onSurface
    val content = if (tonal) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface
    Row(
        modifier
            .pressScale(source, pressed = 0.96f)
            .heightIn(min = 60.dp)
            .clip(CircleShape)
            .background(container)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 28.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = content)
        Text(text, style = MaterialTheme.typography.titleMediumEmphasized, color = content)
    }
}
