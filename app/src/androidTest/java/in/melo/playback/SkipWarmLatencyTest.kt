/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.SpotifyAccount
import `in`.melo.data.SpotifyCatalog
import `in`.melo.data.SpotifyLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

/**
 * Device measurement of skip-to-first-decoded-signal.
 *
 * - Local WAV tones: decoder / AudioTrack baseline.
 * - Real playlist: Spotify library playlist when signed in, otherwise the device
 *   [LastQueue], otherwise a fixed YouTube Music playlist. Tracks are prefilled
 *   into the recent cache first (the case [SkipWarm] arms for).
 *
 * Playlist / streaming case: `-e youtubeAudio true` and/or `-e spotifyIntegration true`.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class SkipWarmLatencyTest {
    @Test fun localTonesBaseline(): Unit = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(app.cacheDir, "skip-warm-latency").also {
            it.deleteRecursively()
            it.mkdirs()
        }
        val items = listOf(
            localItem("tone-a", writeToneWav(File(dir, "a.wav"), 440.0, seconds = 8.0)),
            localItem("tone-b", writeToneWav(File(dir, "b.wav"), 880.0, seconds = 8.0)),
        )
        val result = measurePair("local", items, sources = null, startPositionMs = 1_500L, runs = LOCAL_RUNS)
        Log.i(TAG, "local baseline (informational): $result")
        publish("local", result)
    }

    @Test fun playlistColdVersusWarm(): Unit = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(
            args.getString("youtubeAudio") == "true" ||
                args.getString("spotifyIntegration") == "true" ||
                args.getString("skipWarmPlaylist") == "true",
        )
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val tracks = loadPlaylistTracks()
        assumeTrue("need at least two YouTube-playable tracks", tracks.size >= 2)
        Log.i(TAG, "playlist tracks=${tracks.size} first=${tracks[0].title} second=${tracks[1].title}")

        val chain = MeloPlaybackService.youTubeCacheChain(app)
        val ready = ArrayList<MediaItem>()
        for (track in tracks) {
            if (ready.size >= 2) break
            val item = youtubeItem(track)
            val uri = checkNotNull(item.localConfiguration?.uri)
            val key = item.localConfiguration?.customCacheKey ?: YouTubeUris.cacheKey(item.mediaId)
            val spec = DataSpec.Builder().setUri(uri).setKey(key).build()
            val writer = CacheWriter(chain.recent.createDataSourceForDownloading(), spec, null, null)
            val ok = runCatching {
                withContext(Dispatchers.IO) { runInterruptible { writer.cache() } }
                AudioCache.cache(app).getCachedBytes(key, 0, Long.MAX_VALUE)
            }.onFailure { Log.w(TAG, "skip unplayable ${track.id}: ${it.message}") }
                .getOrDefault(-1L)
            writer.cancel()
            if (ok > 100_000) {
                Log.i(TAG, "prefilled ${item.mediaId} (${track.title}) cached=$ok")
                ready += item
            }
        }
        assumeTrue("need two cached playlist tracks", ready.size >= 2)

        val sources = ProgressiveMediaSource.Factory(chain.kept)
        val result = measurePair(
            "playlist",
            ready.take(2),
            sources,
            startPositionMs = 12_000L,
            runs = PLAYLIST_RUNS,
        )
        Log.i(TAG, "playlist real-world: $result")
        publish("playlist", result)
        assertTrue(
            "warm handoff should beat cold seek on cached playlist (cold=${result.cold.p50} warm=${result.warm.p50})",
            result.warm.p50 < result.cold.p50,
        )
    }

    private suspend fun loadPlaylistTracks(): List<Music> {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        // 1) Signed-in Spotify library playlist.
        runCatching {
            val session = SpotifyAccount.require(app)
            val catalog = SpotifyCatalog(SpotifyAccount.transport, session)
            val library = SpotifyLibrary(SpotifyAccount.transport, session, catalog).load()
            for (entry in library.playlists) {
                val detail = catalog.detail(entry)
                val playable = detail.tracks.filter { YouTubeUris.of(it) != null }
                if (playable.size >= 2) {
                    Log.i(TAG, "using Spotify playlist=${detail.item.title}")
                    return playable.take(3)
                }
            }
        }.onFailure { Log.w(TAG, "Spotify playlist unavailable: ${it.message}") }

        // 2) Fixed real-world playlist through YouTube Music / Spotify match
        //    (same proven tracks as YouTubePlaybackSignalTest), then LastQueue extras.
        val saved = runCatching {
            LastQueue.load(app)?.entries?.map { it.track }?.filter { YouTubeUris.of(it) != null }.orEmpty()
        }.getOrDefault(emptyList())
        if (saved.size >= 2) Log.i(TAG, "LastQueue also has ${saved.size} YouTube-playable tracks")
        Log.i(TAG, "using fixed YouTube Music playlist (+ LastQueue if present)")
        return (FIXED_PLAYLIST + saved).distinctBy { it.id }.take(5)
    }

    private suspend fun measurePair(
        label: String,
        items: List<MediaItem>,
        sources: MediaSource.Factory?,
        startPositionMs: Long,
        runs: Int,
    ): PairResult {
        val coldMs = mutableListOf<Long>()
        val warmMs = mutableListOf<Long>()
        repeat(runs) { run ->
            coldMs += measureColdSeek(items, sources, startPositionMs)
            warmMs += measureWarmHandoff(items, sources, startPositionMs)
            Log.i(TAG, "$label run=${run + 1}/$runs cold=${coldMs.last()}ms warm=${warmMs.last()}ms")
        }
        return PairResult(summary(coldMs), summary(warmMs))
    }

    private suspend fun measureColdSeek(
        items: List<MediaItem>,
        sources: MediaSource.Factory?,
        startPositionMs: Long,
    ): Long = withContext(Dispatchers.Main) {
        val player = buildPlayer(sources)
        try {
            player.setMediaItems(items, 0, startPositionMs)
            player.prepare()
            player.playWhenReady = true
            awaitReady(player, index = 0)
            awaitSignal()
            delay(500)
            PlaybackDiagnostics.nonSilentBuffers.set(0)
            PlaybackDiagnostics.lastSignalAt.set(0)
            val started = SystemClock.elapsedRealtime()
            player.seekToNextMediaItem()
            awaitReady(player, index = 1)
            awaitFreshSignal(started)
            SystemClock.elapsedRealtime() - started
        } finally {
            player.release()
        }
    }

    private suspend fun measureWarmHandoff(
        items: List<MediaItem>,
        sources: MediaSource.Factory?,
        startPositionMs: Long,
    ): Long = withContext(Dispatchers.Main) {
        val active = buildPlayer(sources)
        val standby = buildPlayer(sources)
        try {
            active.setMediaItems(items, 0, startPositionMs)
            active.prepare()
            active.playWhenReady = true
            awaitReady(active, index = 0)
            awaitSignal()

            standby.setMediaItems(items, 1, 0L)
            standby.volume = 0f
            standby.playWhenReady = false
            standby.prepare()
            awaitReady(standby, index = 1)
            delay(300)

            PlaybackDiagnostics.nonSilentBuffers.set(0)
            PlaybackDiagnostics.lastSignalAt.set(0)
            val started = SystemClock.elapsedRealtime()
            standby.volume = 1f
            standby.playWhenReady = true
            active.volume = 0f
            active.playWhenReady = false
            awaitFreshSignal(started)
            SystemClock.elapsedRealtime() - started
        } finally {
            active.release()
            standby.release()
        }
    }

    private fun buildPlayer(sources: MediaSource.Factory?): ExoPlayer {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val renderers = object : DefaultRenderersFactory(app) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setAudioProcessors(arrayOf(SignalProbe()))
                .build()
        }
        return ExoPlayer.Builder(app, renderers)
            .setMediaSourceFactory(sources ?: DefaultMediaSourceFactory(app))
            .build()
            .also { it.addAnalyticsListener(PlaybackDiagnostics) }
    }

    private suspend fun awaitReady(player: ExoPlayer, index: Int) {
        withTimeout(90_000) {
            while (player.playbackState != Player.STATE_READY || player.currentMediaItemIndex != index) {
                player.playerError?.let { throw it }
                delay(20)
            }
        }
    }

    private suspend fun awaitSignal() {
        withTimeout(60_000) {
            while (PlaybackDiagnostics.nonSilentBuffers.get() < 5) delay(20)
        }
    }

    private suspend fun awaitFreshSignal(sinceMs: Long) {
        withTimeout(60_000) {
            while (true) {
                val at = PlaybackDiagnostics.lastSignalAt.get()
                if (at >= sinceMs && PlaybackDiagnostics.nonSilentBuffers.get() >= 3) return@withTimeout
                delay(5)
            }
        }
    }

    private data class Summary(val p50: Long, val p90: Long, val mean: Long) {
        override fun toString() = "p50=${p50}ms p90=${p90}ms mean=${mean}ms"
    }

    private data class PairResult(val cold: Summary, val warm: Summary) {
        val deltaP50 get() = cold.p50 - warm.p50
        val improvementPct get() = ((deltaP50 * 100.0) / cold.p50.coerceAtLeast(1)).toInt()
        override fun toString() =
            "cold_seek($cold) warm_handoff($warm) delta_p50=${deltaP50}ms improvement_p50=${improvementPct}%"
    }

    private fun summary(values: List<Long>): Summary {
        val sorted = values.sorted()
        fun pct(p: Int) = sorted[((sorted.size - 1) * p / 100.0).toInt()]
        return Summary(p50 = pct(50), p90 = pct(90), mean = values.average().toLong())
    }

    private fun publish(label: String, result: PairResult) {
        InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply {
            putString("skip_warm_latency_$label", result.toString())
            putLong("${label}_cold_p50_ms", result.cold.p50)
            putLong("${label}_warm_p50_ms", result.warm.p50)
            putLong("${label}_delta_p50_ms", result.deltaP50)
        })
    }

    private fun localItem(id: String, file: File): MediaItem =
        MediaItem.Builder().setMediaId(id).setUri(file.toURI().toString()).build()

    private fun youtubeItem(track: Music): MediaItem {
        val uri = checkNotNull(YouTubeUris.of(track))
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(uri)
            .setCustomCacheKey(YouTubeUris.cacheKey(track.id))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.subtitle)
                    .setIsPlayable(true)
                    .setExtras(Bundle().apply { putInt("duration", track.durationMs) })
                    .build(),
            )
            .build()
    }

    private fun writeToneWav(file: File, frequencyHz: Double, seconds: Double): File {
        val sampleRate = 44_100
        val samples = (sampleRate * seconds).toInt()
        val data = ByteArray(samples * 2)
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until samples) {
            val sample = (sin(2.0 * PI * frequencyHz * i / sampleRate) * 0.35 * Short.MAX_VALUE).toInt().toShort()
            buf.putShort(sample)
        }
        file.outputStream().use { out ->
            fun intLe(v: Int) = out.write(
                byteArrayOf(
                    (v and 0xff).toByte(), ((v shr 8) and 0xff).toByte(),
                    ((v shr 16) and 0xff).toByte(), ((v shr 24) and 0xff).toByte(),
                ),
            )
            fun shortLe(v: Int) = out.write(byteArrayOf((v and 0xff).toByte(), ((v shr 8) and 0xff).toByte()))
            out.write("RIFF".toByteArray())
            intLe(36 + data.size)
            out.write("WAVEfmt ".toByteArray())
            intLe(16); shortLe(1); shortLe(1); intLe(sampleRate); intLe(sampleRate * 2); shortLe(2); shortLe(16)
            out.write("data".toByteArray())
            intLe(data.size)
            out.write(data)
        }
        return file
    }

    private companion object {
        const val TAG = "SkipWarmLatency"
        const val LOCAL_RUNS = 5
        const val PLAYLIST_RUNS = 5

        /** Fixed real-world set when no signed-in playlist / LastQueue is available. */
        /** Proven by YouTubePlaybackSignalTest; extend with LastQueue / Spotify when available. */
        val FIXED_PLAYLIST = listOf(
            Music("ytm:track:fa5IWHDbftI", "One More Time", "Daft Punk", MusicKind.Track, durationMs = 321_000),
            Music(
                "spotify:track:3n3Ppam7vgaVa1iaRUc9Lp", "Mr. Brightside", "The Killers", MusicKind.Track,
                durationMs = 222_075, album = "Hot Fuss",
            ),
        )
    }
}
