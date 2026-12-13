package com.elianiva.jisholens.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Spacing on a 4 dp grid. Every gap, inset, and margin in the app is one of these steps, so
 * an odd value such as 6, 14, or 22 dp is a bug. The role names below the scale say which
 * step a recurring job uses; reach for a role first and a raw step only when no role fits.
 */
object Space {
    /** Inside dense pieces only: a chip's vertical inset, a label under a number. */
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    val huge = 48.dp
    val giant = 64.dp

    /** From the edge of the screen to its content and its cards. */
    val screen = xl

    /** From a card's edge to its content, left and right. */
    val cardX = xxl

    /** From a card's edge to its content, top and bottom. */
    val cardY = xl

    /** Between cards in a list. */
    val cardGap = md

    /** Between chips, pills, and tags in a row, both ways when they wrap. */
    val chipGap = sm

    /** Between an icon and its label. */
    val iconGap = sm

    /** Between related lines in one block, such as a title and its subtitle. */
    val stack = xs

    /** Between blocks of one card, such as the header and the meanings. */
    val block = lg

    /** Between sections of a screen. */
    val section = xxl
}

/**
 * Corner radii. Pills and coins use `CircleShape`; everything with corners uses one of these,
 * smaller for smaller things, so a card inside a card always has the smaller radius.
 */
object Radius {
    /** Thumbnails and small marks. */
    val xs = 8.dp

    /** Images and small tiles. */
    val sm = 12.dp

    /** Cards inside cards: examples, notes, list rows. */
    val md = 20.dp

    /** Standalone tiles and dialogs. */
    val lg = 28.dp

    /** The sheets that hold a whole entry or screen section. */
    val xl = 36.dp
}

/** Sizes that recur: icons, the coins and circles that hold them, touch targets, and lines. */
object Sizes {
    val iconSm = 16.dp
    val icon = 20.dp
    val iconLg = 24.dp

    /** A sense number or a small icon on a round wash. */
    val coin = 24.dp

    /** The smallest touch target Android allows. */
    val touch = 48.dp

    /** A circle button that leads a toolbar or ends a card's actions. */
    val circleButton = 52.dp

    /** A divider. */
    val hairline = 1.dp

    /** The ring around a card or a control. */
    val outline = 1.5.dp
}

/** Material's shape slots, read from [Radius], so stock components round like ours. */
internal val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.xs),
    small = RoundedCornerShape(Radius.sm),
    medium = RoundedCornerShape(Radius.md),
    large = RoundedCornerShape(Radius.lg),
    extraLarge = RoundedCornerShape(Radius.xl),
)
