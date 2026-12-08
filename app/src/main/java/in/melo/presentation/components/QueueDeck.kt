/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue

/**
 * Where the player's scrubber and transport begin, in window pixels (0 while they are not on screen).
 * The queue covers the player above this line and leaves the controls under it in reach.
 */
internal object QueueDeck {
    var topPx by mutableFloatStateOf(0f)

    /** How far the queue is open, 0 to 1; the lyric line over the scrubber fades out with it. */
    var shown by mutableFloatStateOf(0f)
}
