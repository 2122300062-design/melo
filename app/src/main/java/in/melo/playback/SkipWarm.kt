/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi

/**
 * Pure checks for a standby deck that was prepared ahead of a manual Next so the
 * session can hand off without seeking the active deck.
 */
@UnstableApi
internal object SkipWarm {
    /** Standby may sit slightly past 0 after prepare; further means it is not a skip arm. */
    const val MAX_POSITION_MS = 1_500L

    fun ready(
        recordedIndex: Int,
        expectedIndex: Int,
        expectedMediaId: String,
        standbyIndex: Int,
        standbyMediaId: String?,
        standbyState: Int,
        standbyPositionMs: Long,
        queueMatches: Boolean,
    ): Boolean {
        if (expectedIndex == C.INDEX_UNSET || recordedIndex != expectedIndex) return false
        if (!queueMatches) return false
        if (standbyIndex != expectedIndex) return false
        if (standbyMediaId != expectedMediaId) return false
        if (standbyState != Player.STATE_READY) return false
        if (standbyPositionMs > MAX_POSITION_MS) return false
        return true
    }
}
