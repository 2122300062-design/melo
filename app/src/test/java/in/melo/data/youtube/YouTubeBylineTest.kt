/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/** Radio and Mix rows carry "Artist • Album • Year": only the artist belongs in the subtitle. */
class YouTubeBylineTest {

    @Test
    fun queueBylineKeepsTheArtistGroupOnly() {
        val credit = YouTubePages.queueByline(runs("TLC", " • ", "Fanmail", " • ", "1999"))
        assertEquals("TLC", credit.artist)
        assertEquals("Fanmail", credit.album)
        assertEquals("1999", credit.year)
    }

    @Test
    fun queueBylineKeepsJointArtistsInOneCredit() {
        val credit = YouTubePages.queueByline(runs("A", " & ", "B", " • ", "Album", " • ", "2001"))
        assertEquals("A & B", credit.artist)
        assertEquals("Album", credit.album)
        assertEquals("2001", credit.year)
    }

    @Test
    fun queueBylineDropsTypeLabelsAndPlayCounts() {
        val credit = YouTubePages.queueByline(runs("Song", " • ", "TLC", " • ", "1.2M plays", " • ", "1999"))
        assertEquals("TLC", credit.artist)
        assertEquals("", credit.album)
        assertEquals("1999", credit.year)
    }

    @Test
    fun queueBylineWithoutAlbumStillReadsTheArtist() {
        val credit = YouTubePages.queueByline(runs("TLC"))
        assertEquals("TLC", credit.artist)
        assertEquals("", credit.album)
        assertEquals("", credit.year)
    }

    @Test
    fun queueRowsPutAlbumAndYearInTheirOwnFields() {
        val renderer = JSONObject().apply {
            put("videoId", "abc123")
            put("title", JSONObject().put("runs", runs("No Scrubs")))
            put("longBylineText", JSONObject().put("runs", runs("TLC", " • ", "Fanmail", " • ", "1999")))
            put("lengthText", JSONObject().put("simpleText", "3:34"))
        }
        val response = JSONObject().put("contents", JSONObject().put("playlistPanelVideoRenderer", renderer))
        val row = YouTubePages.watchQueueRows(response).single()
        assertEquals("TLC", row.subtitle)
        assertEquals("Fanmail", row.album)
        assertEquals("1999", row.note)
        assertEquals(214_000, row.durationMs)
    }

    private fun runs(vararg texts: String): JSONArray = JSONArray().apply {
        texts.forEach { put(JSONObject().put("text", it)) }
    }
}
