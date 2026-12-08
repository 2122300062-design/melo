package `in`.melo.sharedui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A compact song row's press: the wash under a finger (and the lift of a held
 * row) is a little wider than the row on each side and rounded, so it has the
 * same margin all round the cover and the words, not edge to edge. The row
 * itself keeps its width and its place. [press] is the row's clickable. One
 * modifier for Home's rows and an artist page's, so the two stay alike.
 */
fun Modifier.compactRowPress(press: Modifier): Modifier = this
    .layout { measurable, constraints ->
        val bleed = COMPACT_ROW_BLEED.roundToPx()
        val width = constraints.maxWidth
        val placeable = measurable.measure(
            constraints.copy(minWidth = width + 2 * bleed, maxWidth = width + 2 * bleed),
        )
        layout(width, placeable.height) { placeable.place(-bleed, 0) }
    }
    .clip(RoundedCornerShape(COMPACT_ROW_CORNER))
    .then(press)
    .padding(horizontal = COMPACT_ROW_BLEED)

/** How far a compact row's press wash runs past the row on each side, and its corners. */
val COMPACT_ROW_BLEED = 8.dp
val COMPACT_ROW_CORNER = 14.dp

/**
 * A card's press (a cover with its words under it, in a row or a grid): the
 * wash under a finger runs [CARD_PRESS_BLEED] past the card on every side and
 * is rounded, rather than a sharp rectangle flush with the cover's edges. The
 * card keeps its size and its place; [press] is its clickable.
 */
fun Modifier.cardPress(press: Modifier, corner: Dp = CARD_PRESS_CORNER): Modifier = this
    .layout { measurable, constraints ->
        val bleed = CARD_PRESS_BLEED.roundToPx()
        val placeable = measurable.measure(constraints.grownBy(bleed, bleed))
        layout(
            (placeable.width - 2 * bleed).coerceAtLeast(0),
            (placeable.height - 2 * bleed).coerceAtLeast(0),
        ) { placeable.place(-bleed, -bleed) }
    }
    .clip(RoundedCornerShape(corner))
    .then(press)
    .padding(CARD_PRESS_BLEED)

/**
 * A row that runs the width of its page: its press wash (and the tint of a row
 * that is playing) inset [ROW_PRESS_INSET] from the page's sides and rounded,
 * as Home's song rows have it. Put in place of the row's own side padding of
 * [gutter] (and [endGutter] at its end): the content stays where it was.
 */
fun Modifier.insetRowPress(
    press: Modifier,
    gutter: Dp,
    endGutter: Dp = gutter,
    top: Dp = 0.dp,
    bottom: Dp = 0.dp,
    background: Modifier = Modifier,
): Modifier = this
    .padding(horizontal = ROW_PRESS_INSET)
    .clip(RoundedCornerShape(COMPACT_ROW_CORNER))
    .then(background)
    .then(press)
    .padding(
        start = (gutter - ROW_PRESS_INSET).coerceAtLeast(0.dp),
        end = (endGutter - ROW_PRESS_INSET).coerceAtLeast(0.dp),
        top = top,
        bottom = bottom,
    )

/** How far a card's press wash runs past the card, and its corners. */
val CARD_PRESS_BLEED = 6.dp
val CARD_PRESS_CORNER = 16.dp

/** How far in from the page's sides a full-width row's press wash is drawn. */
val ROW_PRESS_INSET = 8.dp

private fun androidx.compose.ui.unit.Constraints.grownBy(dx: Int, dy: Int) = androidx.compose.ui.unit.Constraints(
    minWidth = minWidth + 2 * dx,
    maxWidth = if (hasBoundedWidth) maxWidth + 2 * dx else androidx.compose.ui.unit.Constraints.Infinity,
    minHeight = minHeight + 2 * dy,
    maxHeight = if (hasBoundedHeight) maxHeight + 2 * dy else androidx.compose.ui.unit.Constraints.Infinity,
)

/**
 * [insetRowPress] for a row whose content sets its own side padding (rows of
 * several lines, each padded on its own): the wash inset and rounded, and the
 * content laid out across the full width as before, so nothing in it moves.
 */
fun Modifier.insetRowPressKeepingContent(press: Modifier, background: Modifier = Modifier): Modifier = this
    .padding(horizontal = ROW_PRESS_INSET)
    .clip(RoundedCornerShape(COMPACT_ROW_CORNER))
    .then(background)
    .then(press)
    .layout { measurable, constraints ->
        val inset = ROW_PRESS_INSET.roundToPx()
        val placeable = measurable.measure(constraints.grownBy(inset, 0))
        layout((placeable.width - 2 * inset).coerceAtLeast(0), placeable.height) { placeable.place(-inset, 0) }
    }

/**
 * [cardPress]'s wash for a card that keeps its own clickable (and its own
 * clip): a rounded fill [bleed] past the card on every side, faded in while
 * [interactionSource] is pressed. Put it first in the chain, ahead of the
 * card's clip, so the wash can show around the card. Nothing moves or scales.
 */
@Composable
fun Modifier.pressWash(
    interactionSource: InteractionSource,
    bleed: Dp = CARD_PRESS_BLEED,
    corner: Dp = CARD_PRESS_CORNER,
    color: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = PRESS_WASH_ALPHA),
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val shown by animateFloatAsState(
        if (pressed) 1f else 0f,
        tween(if (pressed) PRESS_WASH_IN_MS else PRESS_WASH_OUT_MS),
        label = "pressWash",
    )
    return drawBehind {
        if (shown <= 0f) return@drawBehind
        val b = bleed.toPx()
        drawRoundRect(
            color = color.copy(alpha = color.alpha * shown),
            topLeft = Offset(-b, -b),
            size = Size(size.width + 2 * b, size.height + 2 * b),
            cornerRadius = CornerRadius(corner.toPx()),
        )
    }
}

/** How strong a press wash is, and how fast it comes and goes. */
const val PRESS_WASH_ALPHA = 0.12f
const val PRESS_WASH_IN_MS = 90
const val PRESS_WASH_OUT_MS = 240
