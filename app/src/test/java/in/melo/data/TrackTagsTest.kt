/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackTagsTest {
    @Test fun plainCreditStaysWhole() =
        assertEquals(TrackTags("Nanku, Lambo Drive", ""), trackTags("Nanku, Lambo Drive", ""))

    @Test fun albumAndYearLeaveTheArtistField() =
        assertEquals(TrackTags("Ikka", "Blood Is Better Than Tears"), trackTags("Ikka · Blood Is Better Than Tears · 2024", ""))

    @Test fun knownAlbumWins() =
        assertEquals(TrackTags("Ikka", "Real Album"), trackTags("Ikka · Blood Is Better Than Tears · 2024", "Real Album"))

    @Test fun cardLabelsAndCountsAreSkipped() =
        assertEquals(TrackTags("A & B", ""), trackTags("Song · A & B · 1.2M plays · 3:41", ""))
}
