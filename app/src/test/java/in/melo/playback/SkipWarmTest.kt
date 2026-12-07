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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkipWarmTest {
    @Test fun readyWhenStandbyMatchesNextAtStart() {
        assertTrue(
            SkipWarm.ready(
                recordedIndex = 2,
                expectedIndex = 2,
                expectedMediaId = "track-b",
                standbyIndex = 2,
                standbyMediaId = "track-b",
                standbyState = Player.STATE_READY,
                standbyPositionMs = 0L,
                queueMatches = true,
            ),
        )
    }

    @Test fun readyAllowsSmallPrepareDrift() {
        assertTrue(
            SkipWarm.ready(
                recordedIndex = 1,
                expectedIndex = 1,
                expectedMediaId = "a",
                standbyIndex = 1,
                standbyMediaId = "a",
                standbyState = Player.STATE_READY,
                standbyPositionMs = SkipWarm.MAX_POSITION_MS,
                queueMatches = true,
            ),
        )
    }

    @Test fun rejectsBufferingOrWrongIndexOrQueueDrift() {
        assertFalse(
            SkipWarm.ready(
                recordedIndex = 1,
                expectedIndex = 1,
                expectedMediaId = "a",
                standbyIndex = 1,
                standbyMediaId = "a",
                standbyState = Player.STATE_BUFFERING,
                standbyPositionMs = 0L,
                queueMatches = true,
            ),
        )
        assertFalse(
            SkipWarm.ready(
                recordedIndex = 1,
                expectedIndex = 2,
                expectedMediaId = "a",
                standbyIndex = 2,
                standbyMediaId = "a",
                standbyState = Player.STATE_READY,
                standbyPositionMs = 0L,
                queueMatches = true,
            ),
        )
        assertFalse(
            SkipWarm.ready(
                recordedIndex = 1,
                expectedIndex = 1,
                expectedMediaId = "a",
                standbyIndex = 1,
                standbyMediaId = "a",
                standbyState = Player.STATE_READY,
                standbyPositionMs = 0L,
                queueMatches = false,
            ),
        )
        assertFalse(
            SkipWarm.ready(
                recordedIndex = C.INDEX_UNSET,
                expectedIndex = 1,
                expectedMediaId = "a",
                standbyIndex = 1,
                standbyMediaId = "a",
                standbyState = Player.STATE_READY,
                standbyPositionMs = 0L,
                queueMatches = true,
            ),
        )
    }

    @Test fun rejectsCuePastSkipWarmWindow() {
        assertFalse(
            SkipWarm.ready(
                recordedIndex = 1,
                expectedIndex = 1,
                expectedMediaId = "a",
                standbyIndex = 1,
                standbyMediaId = "a",
                standbyState = Player.STATE_READY,
                standbyPositionMs = SkipWarm.MAX_POSITION_MS + 1,
                queueMatches = true,
            ),
        )
    }

    @Test fun rejectsMediaIdMismatch() {
        assertFalse(
            SkipWarm.ready(
                recordedIndex = 1,
                expectedIndex = 1,
                expectedMediaId = "expected",
                standbyIndex = 1,
                standbyMediaId = "other",
                standbyState = Player.STATE_READY,
                standbyPositionMs = 0L,
                queueMatches = true,
            ),
        )
    }
}
