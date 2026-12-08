/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

/**
 * How the session facade should report a deck swap to controllers.
 *
 * [AUTO] is a natural track end / crossfade handoff (counts for sleep-timer
 * songs). [SKIP] is a listener Next that must look like a seek, not an
 * auto-advance, so sleep-timer and scrobble paths do not treat it as a song
 * finishing by itself.
 */
enum class HandoffKind {
    AUTO,
    SKIP,
}
