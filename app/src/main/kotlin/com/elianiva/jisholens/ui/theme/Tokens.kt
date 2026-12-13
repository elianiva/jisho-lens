package com.elianiva.jisholens.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Spacing, on a 4 dp grid. Each step is at least 25% larger than the one before, because the
 * eye compares sizes by ratio: 20 dp next to 24 dp reads as a mistake, not a choice. So the scale
 * skips 20, and any value off the scale, such as 6, 14, or 22 dp, is a bug.
 *
 * Two rules decide which step to use:
 * - The space around a group is at least twice the space inside it, so a label sits closer to
 *   its value than to the next row, and a heading closer to its section than to the one above.
 * - Reach for a role below first, and for a raw step only when no role fits.
 */
object Space {
    /** Inside dense pieces only: a chip's vertical inset, a label under a number. */
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    val huge = 48.dp
    val giant = 64.dp

    // The steps below are on their way out; screens move to the roles as they are respaced.
    val xl = 20.dp
    val cardX = xxl
    val cardY = xl

    /** From the edge of the screen to its content and its cards: Material's phone margin. */
    val screen = lg

    /** From a card's edge to its content, on every side. */
    val card = xxl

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

    /** Between sections of a screen, and above a section's heading. */
    val section = xxxl
}

/**
 * Corner radii. Pills and coins use `CircleShape`; everything with corners uses one of these.
 * A shape inside another takes the outer radius less the padding between them, so the two
 * curves run parallel; the same radius on both makes the inner corners look too round.
 */
object Radius {
    /** Thumbnails and small marks. */
    val xs = 8.dp

    /** Images and small tiles. */
    val sm = 12.dp

    /** Rows and small cards that sit on the screen. */
    val md = 20.dp

    /** Standalone tiles and dialogs. */
    val lg = 28.dp

    /** The sheets that hold a whole entry or screen section. */
    val xl = 36.dp

    /** A card inside a sheet, such as an example or a note: the sheet's radius less its padding. */
    val nested = xl - Space.card
}

/** Sizes that recur: icons, the coins and circles that hold them, touch targets, and lines. */
object Sizes {
    val iconSm = 16.dp
    val icon = 20.dp
    val iconLg = 24.dp

    /** Every chip, pill, and tag: one height, so chips in a row line up. */
    val chip = 28.dp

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
