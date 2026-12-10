@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.elianiva.jisholens.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.elianiva.jisholens.domain.Entry

/**
 * The compact card and the full entry share their card and headword, so opening an entry
 * grows the card into the page and closing it shrinks the page back into the card.
 *
 * A screen that wants the transition provides both locals: the shared layout, and the
 * visibility scope the card is entering or leaving in. Without them the modifiers do nothing,
 * so the same cards work in lists that do not animate.
 */
val LocalSharedEntryLayout = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalSharedEntryVisibility = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** A soft spring with almost no overshoot: big shapes that bounce look sloppy. */
private val EntryBounds = BoundsTransform { _, _ -> spring(dampingRatio = 0.86f, stiffness = 420f) }

/** The card's box grows or shrinks between the two entries, and its contents crossfade. */
@Composable
fun Modifier.sharedEntryCard(entry: Entry): Modifier = shared("card", entry)

/**
 * The headword flies on its own, above the card. The full entry adds furigana over it, so the
 * two words crossfade while the box moves instead of one being stretched into the other.
 */
@Composable
fun Modifier.sharedEntryWord(entry: Entry): Modifier = shared("word", entry)

@Composable
private fun Modifier.shared(part: String, entry: Entry): Modifier {
    val layout = LocalSharedEntryLayout.current ?: return this
    val visibility = LocalSharedEntryVisibility.current ?: return this
    return with(layout) {
        val state = rememberSharedContentState("entry-$part:${entry.termId}:${entry.dictionaryId}")
        this@shared.sharedBounds(state, visibility, boundsTransform = EntryBounds)
    }
}
