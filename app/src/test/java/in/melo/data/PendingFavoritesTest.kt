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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingFavoritesTest {
    @Test
    fun toggleAddsALikeAndDropsMediaUri() {
        val track = Music(
            "spotify:track:abc", "Night Drive", "Nova", MusicKind.Track,
            mediaUri = "https://example.invalid/stream",
        )
        val next = PendingFavorites.applyToggle(emptyList(), track, currentlySaved = false)
        assertEquals(1, next.size)
        assertTrue(next.single().saved)
        assertEquals("spotify:track:abc", next.single().item.id)
        assertNull(next.single().item.mediaUri)
    }

    @Test
    fun toggleUnlikeRemovesFromLikesBucket() {
        val track = Music("spotify:track:abc", "Night Drive", "Nova", MusicKind.Track)
        val liked = PendingFavorites.applyToggle(emptyList(), track, currentlySaved = false)
        val unliked = PendingFavorites.applyToggle(liked, track, currentlySaved = true)
        assertEquals(1, unliked.size)
        assertFalse(unliked.single().saved)
    }

    @Test
    fun effectiveSavedPrefersPendingOverBaseline() {
        val track = Music("spotify:track:abc", "Night Drive", "Nova", MusicKind.Track)
        val liked = listOf(FavoriteChange(track, saved = true))
        val unliked = listOf(FavoriteChange(track, saved = false))
        assertTrue(PendingFavorites.effectiveSaved(liked, track.id, baselineSaved = false))
        assertFalse(PendingFavorites.effectiveSaved(unliked, track.id, baselineSaved = true))
        assertTrue(PendingFavorites.effectiveSaved(emptyList(), track.id, baselineSaved = true))
        assertFalse(PendingFavorites.effectiveSaved(emptyList(), track.id, baselineSaved = false))
    }

    @Test
    fun likeThenUnlikeLeavesASingleUnlikeEntry() {
        val track = Music("spotify:track:abc", "Night Drive", "Nova", MusicKind.Track)
        val other = Music("spotify:track:other", "Other", "Artist", MusicKind.Track)
        var pending = listOf(FavoriteChange(other, saved = true))
        pending = PendingFavorites.applyToggle(pending, track, currentlySaved = false)
        pending = PendingFavorites.applyToggle(pending, track, currentlySaved = true)
        assertEquals(2, pending.size)
        assertEquals(false, pending.first { it.item.id == track.id }.saved)
        assertEquals(true, pending.first { it.item.id == other.id }.saved)
    }
}
