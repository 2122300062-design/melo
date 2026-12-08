package `in`.melo.sharedui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Material 3's segmented list, as the Google theme and the Material You player
 * draw a menu's options: each row its own container a tone off the panel,
 * close together within a group, a wider gap between groups. A group's first
 * row has large top corners and small bottom ones, its last the other way
 * round, the rows between small all round; a group of one is round all round.
 *
 * The rows find their place by telling a [SegmentGroups] where they are, as
 * the group breaks do: so a menu's rows can sit in any columns and pages of
 * their own, and still be grouped as they show.
 */

/** A group's outer corners, and the corners between its rows. */
val SEGMENT_OUTER_CORNER: Dp = 20.dp
val SEGMENT_INNER_CORNER: Dp = 4.dp

/** The gap between rows of a group (half of it above a row, half below), and the break between groups. */
val SEGMENT_ROW_GAP: Dp = 2.dp
val SEGMENT_GROUP_GAP: Dp = 12.dp

/** Where a row falls in its group. */
enum class SegmentPlace { ONLY, FIRST, MIDDLE, LAST }

/** The place of row [index] of a group of [count]. Pure, for the tests. */
fun segmentPlace(index: Int, count: Int): SegmentPlace = when {
    count <= 1 -> SegmentPlace.ONLY
    index <= 0 -> SegmentPlace.FIRST
    index >= count - 1 -> SegmentPlace.LAST
    else -> SegmentPlace.MIDDLE
}

/** The top and bottom corners of a row at [place]. */
fun <T> segmentCorners(place: SegmentPlace, outer: T, inner: T): Pair<T, T> = when (place) {
    SegmentPlace.ONLY -> outer to outer
    SegmentPlace.FIRST -> outer to inner
    SegmentPlace.MIDDLE -> inner to inner
    SegmentPlace.LAST -> inner to outer
}

/** The shape of a row at [place]. */
fun segmentShape(place: SegmentPlace, outer: Dp = SEGMENT_OUTER_CORNER, inner: Dp = SEGMENT_INNER_CORNER): Shape {
    val (top, bottom) = segmentCorners(place, outer, inner)
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** The shape of row [index] of a group of [count]. */
fun segmentShape(index: Int, count: Int): Shape = segmentShape(segmentPlace(index, count))

/**
 * Where a row of [rows] (the tops of every row shown, by id) falls, given the
 * group breaks at [breaks]: in a group with the rows that have no break
 * between them and it. Pure, for the tests.
 */
fun <K> segmentPlaceOf(id: K, rows: Map<K, Float>, breaks: Collection<Float>): SegmentPlace {
    val y = rows[id] ?: return SegmentPlace.ONLY
    val above = breaks.filter { it <= y }.maxOrNull() ?: Float.NEGATIVE_INFINITY
    val below = breaks.filter { it > y }.minOrNull() ?: Float.POSITIVE_INFINITY
    val group = rows.values.filter { it > above && it < below }.sorted()
    return segmentPlace(group.indexOf(y), group.size)
}

/**
 * The rows and breaks of one menu panel, by where they sit in it. Given out by
 * the panel ([LocalSegmentGroups]); rows read their place from it while they
 * are drawn, so a row coming or going reshapes its neighbours without
 * measuring anything again.
 */
@Stable
class SegmentGroups(
    /** The rows' container colour. */
    val fill: Color,
) {
    internal var panel: LayoutCoordinates? = null
    private val rows = mutableStateMapOf<Any, Float>()
    private val breaks = mutableStateMapOf<Any, Float>()

    internal fun row(id: Any, at: LayoutCoordinates) = put(rows, id, at)
    internal fun breakAt(id: Any, at: LayoutCoordinates) = put(breaks, id, at)
    internal fun forget(id: Any) {
        rows.remove(id)
        breaks.remove(id)
    }

    private fun put(into: MutableMap<Any, Float>, id: Any, at: LayoutCoordinates) {
        val panel = panel?.takeIf { it.isAttached } ?: return
        if (!at.isAttached) return
        val y = panel.localPositionOf(at, Offset.Zero).y
        if (into[id] != y) into[id] = y
    }

    fun placeOf(id: Any): SegmentPlace = segmentPlaceOf(id, rows, breaks.values)
}

/**
 * A container's tone on a solid panel of [panel] (a menu's grouped rows, a
 * comment's box, a field on a menu's page): a step darker than the panel, on
 * a dark panel and a light one alike, so what is in it sits in the panel
 * rather than lifting off it. A dark panel takes the larger share toward
 * black ([CONTAINER_DARKEN_ON_DARK]) for the step to show as plainly as the
 * light one's ([CONTAINER_DARKEN_ON_LIGHT]). Pure.
 */
fun segmentContainerTone(panel: Color): Color {
    val solid = panel.copy(alpha = 1f)
    val step = if (solid.luminance() < 0.5f) CONTAINER_DARKEN_ON_DARK else CONTAINER_DARKEN_ON_LIGHT
    return androidx.compose.ui.graphics.lerp(solid, Color.Black, step)
}

/** How far toward black a container is from a dark panel, and from a light one. */
const val CONTAINER_DARKEN_ON_DARK = 0.22f
const val CONTAINER_DARKEN_ON_LIGHT = 0.06f

/** The segmented groups of the menu panel this is in; null where its options are drawn as they always were. */
val LocalSegmentGroups = staticCompositionLocalOf<SegmentGroups?> { null }

/** Marks the panel the rows' places are measured against. */
fun Modifier.segmentPanel(groups: SegmentGroups?): Modifier =
    if (groups == null) this else onPlaced { groups.panel = it }

/**
 * A menu row's own container, in a segmented panel (see [LocalSegmentGroups]):
 * the gap around it, the container in [SegmentGroups.fill] shaped by its
 * place in its group, and the row clipped to it, so its press fill takes the
 * same shape. Nothing elsewhere.
 */
@Composable
fun Modifier.menuSegment(): Modifier {
    val groups = LocalSegmentGroups.current ?: return this
    val id = remember { Any() }
    DisposableEffect(groups, id) { onDispose { groups.forget(id) } }
    return this
        .padding(vertical = SEGMENT_ROW_GAP / 2)
        .onGloballyPositioned { groups.row(id, it) }
        .graphicsLayer {
            shape = segmentShape(groups.placeOf(id))
            clip = true
        }
        .drawBehind {
            val outline: Outline = segmentShape(groups.placeOf(id)).createOutline(size, layoutDirection, this)
            drawOutline(outline, groups.fill)
        }
}

/** A break between groups in a segmented panel: tells the panel a group ends here. */
@Composable
fun Modifier.menuSegmentBreak(): Modifier {
    val groups = LocalSegmentGroups.current ?: return this
    val id = remember { Any() }
    DisposableEffect(groups, id) { onDispose { groups.forget(id) } }
    return onGloballyPositioned { groups.breakAt(id, it) }
}
