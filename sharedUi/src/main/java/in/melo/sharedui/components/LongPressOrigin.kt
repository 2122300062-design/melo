/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.sharedui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.launch

/**
 * One held tile or row: where it sat on screen, and what it looked like.
 *
 * The picture is recorded from the item's own drawing, so the menu it lifts into shows
 * exactly what was held. It arrives a frame after the hold, which is why it is state.
 */
@Stable
class HeldItem internal constructor(
    /** The item's bounds in window coordinates. */
    val bounds: Rect,
) {
    var image: ImageBitmap? by mutableStateOf(null)
        internal set
}

/**
 * The last hold, for a menu that lifts the held item out of its page rather than
 * sliding a sheet up.
 *
 * Only a hold records anything: the menu's host asks [consume] whether this opening came
 * from a finger held on an item, and gets null otherwise. One slot is enough, since only
 * one item can be held at a time; the timestamp stops an unclaimed hold being taken by a
 * later, unrelated opening.
 */
object LongPressOrigin {
    private var held: HeldItem? = null
    private var recordedAt = 0L

    /**
     * True while a held item's picture is being recorded. Lines that belong to the list
     * around an item, not to the item (a row's hairline), skip drawing while it is set.
     */
    var recording = false
        private set

    internal fun recordingPicture(block: () -> Unit) {
        recording = true
        try { block() } finally { recording = false }
    }

    internal fun record(item: HeldItem) {
        held = item
        recordedAt = System.nanoTime()
    }

    /** The item this opening was a hold on, or null when it wasn't a hold. */
    fun consume(): HeldItem? {
        val item = held?.takeIf { System.nanoTime() - recordedAt < FRESH_NANOS }
        held = null
        return item
    }

    private const val FRESH_NANOS = 500_000_000L
}

/**
 * [combinedClickable] that also tells [LongPressOrigin] what was held.
 *
 * Nothing is paid until a hold lands: the coordinates are kept by reference, and the
 * item's drawing is recorded once, on the frame after the hold, into a layer that is
 * turned into a bitmap and released.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.longPressMenuClickable(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    /** Given by a caller that draws its own press, and so wants no ripple. */
    interactionSource: MutableInteractionSource? = null,
): Modifier {
    val capture = remember { HoldCapture() }
    val graphicsContext = LocalGraphicsContext.current
    val scope = rememberCoroutineScope()
    val longClick = onLongClick?.let { open ->
        {
            capture.coordinates?.takeIf { it.isAttached }?.let { coordinates ->
                val item = HeldItem(coordinates.boundsInWindow())
                LongPressOrigin.record(item)
                capture.pending = item
                capture.requests++
            }
            open()
        }
    }
    return this
        .onPlaced { capture.coordinates = it }
        .then(
            if (interactionSource != null) {
                Modifier.combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = role,
                    onClick = onClick,
                    onLongClick = longClick,
                )
            } else {
                Modifier.combinedClickable(enabled = enabled, role = role, onClick = onClick, onLongClick = longClick)
            },
        )
        .drawWithContent {
            drawContent()
            // Reading the counter subscribes this draw to a hold.
            val request = capture.requests
            if (request == capture.handled) return@drawWithContent
            capture.handled = request
            val item = capture.pending ?: return@drawWithContent
            capture.pending = null
            val layer = graphicsContext.createGraphicsLayer()
            layer.record { LongPressOrigin.recordingPicture { this@drawWithContent.drawContent() } }
            scope.launch {
                try {
                    item.image = layer.toImageBitmap()
                } finally {
                    graphicsContext.releaseGraphicsLayer(layer)
                }
            }
        }
}

private class HoldCapture {
    var coordinates: LayoutCoordinates? = null
    var pending: HeldItem? = null
    /** Read while drawing, so bumping it is what asks for a frame to record. */
    var requests by mutableIntStateOf(0)
    var handled = 0
}
