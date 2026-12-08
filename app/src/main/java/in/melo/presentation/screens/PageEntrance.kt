/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import `in`.melo.presentation.utils.LocalReducedMotion
import java.util.Collections
import java.util.WeakHashMap

/**
 * How an album, playlist or artist page brings in what is under its header: one thing after
 * another from the top down, each easing up into place as it fades in. Only the first [SLOTS]
 * play; whatever is further down is simply there by the time it is scrolled to. It plays once
 * per opening, and not at all with reduced motion on.
 */
internal object PageEntrance {
    const val STEP_MS = 65L
    const val DURATION_MS = 520
    const val SLOTS = 12

    /** How long after the entrance starts a newly drawn item may still join it. */
    const val JOIN_WINDOW_MS = 600L

    fun delayMs(slot: Int): Long = slot.coerceIn(0, SLOTS - 1) * STEP_MS

    fun plays(slot: Int, startedAtMs: Long?, nowMs: Long): Boolean =
        startedAtMs != null && slot in 0 until SLOTS && nowMs - startedAtMs in 0 until JOIN_WINDOW_MS

    /** One playing of the entrance, and when each of its slots sets off. */
    class Run(val startedAtMs: Long) {
        private val starts = HashMap<Int, Long>()
        private var top: Int? = null

        @Synchronized
        fun startOf(slot: Int, nowMs: Long): Long? {
            starts[slot]?.let { return it }
            if (!plays(0, startedAtMs, nowMs)) return null
            val first = top ?: slot.also { top = it }
            val place = (slot - first).coerceAtLeast(0)
            if (!plays(place, startedAtMs, nowMs)) return null
            return (nowMs + delayMs(place)).also { starts[slot] = it }
        }
    }

    fun fraction(startAtMs: Long?, nowMs: Long): Float {
        if (startAtMs == null) return 1f
        return ((nowMs - startAtMs).toFloat() / DURATION_MS).coerceIn(0f, 1f)
    }

    private val shown: MutableSet<Any> = Collections.newSetFromMap(WeakHashMap())

    /** True only the first time [page] (one open page's list state) is asked about. */
    @Synchronized
    fun claim(page: Any): Boolean = shown.add(page)
}

private val EntranceEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val EntranceRise = 28.dp

/** This opening's entrance, or null where it has already played or reduced motion is on. */
@Composable
internal fun rememberEntranceRun(page: Any): PageEntrance.Run? {
    val reduced = LocalReducedMotion.current
    return remember(page) { if (!reduced && PageEntrance.claim(page)) PageEntrance.Run(System.currentTimeMillis()) else null }
}

/** Brings the item in as slot [slot] of [run]; an item drawn after the entrance is simply there. */
@Composable
internal fun Modifier.pageEntrance(slot: Int, run: PageEntrance.Run?): Modifier {
    val progress = rememberEntrance(slot, run)
    val rise = with(LocalDensity.current) { EntranceRise.toPx() }
    return graphicsLayer {
        val shown = progress.value
        if (shown < 1f) {
            alpha = (shown * 1.6f).coerceAtMost(1f)
            translationY = (1f - shown) * rise
        }
    }
}

@Composable
private fun rememberEntrance(slot: Int, run: PageEntrance.Run?): State<Float> {
    val startAt = remember { run?.startOf(slot, System.currentTimeMillis()) }
    fun shown(): Float {
        val fraction = PageEntrance.fraction(startAt, System.currentTimeMillis())
        return if (fraction >= 1f) 1f else EntranceEasing.transform(fraction)
    }
    val progress = remember { mutableFloatStateOf(shown()) }
    LaunchedEffect(progress) {
        while (progress.floatValue < 1f) {
            androidx.compose.runtime.withFrameNanos { }
            progress.floatValue = shown()
        }
    }
    return progress
}
