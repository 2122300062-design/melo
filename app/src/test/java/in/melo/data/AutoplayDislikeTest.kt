package `in`.melo.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class AutoplayDislikeTest {
    private fun track(id: String, artist: String) = Music(id = id, title = id, subtitle = artist, kind = MusicKind.Track)

    @After fun reset() { AutoplayQueue.disliked = emptySet() }

    @Test fun `a disliked track is never queued`() {
        AutoplayQueue.disliked = setOf("ytm:track:aaaaaaaaaaa")
        val seed = track("ytm:track:seedseedsee", "One")
        val out = AutoplayQueue.extend(listOf(seed), listOf(track("ytm:track:aaaaaaaaaaa", "Two"), track("ytm:track:bbbbbbbbbbb", "Three")), 5)
        assertEquals(listOf("ytm:track:bbbbbbbbbbb"), out.map { it.id })
    }

    @Test fun `an id with a suffix is still filtered`() {
        AutoplayQueue.disliked = setOf("ytm:track:aaaaaaaaaaa")
        val out = AutoplayQueue.extend(emptyList(), listOf(track("ytm:track:aaaaaaaaaaa?list=x", "Two")), 5)
        assertEquals(emptyList<String>(), out.map { it.id })
    }

    @Test fun `nothing is filtered when nothing is disliked`() {
        val out = AutoplayQueue.extend(emptyList(), listOf(track("ytm:track:aaaaaaaaaaa", "Two")), 5)
        assertEquals(1, out.size)
    }
}
