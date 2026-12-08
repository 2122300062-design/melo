/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import android.content.Context
import android.graphics.Matrix
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import `in`.melo.data.canvas.CanvasArtwork

/**
 * A song's moving cover, muted and looping, cropped to fill its box. Its own small player, apart
 * from the one playing music: it takes no audio track and asks for no audio focus, so the song
 * playing underneath is never interrupted. A TextureView, so the blur and scrim over it apply.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun CanvasClipPlayer(
    clip: CanvasArtwork,
    modifier: Modifier = Modifier,
    /** Read as it changes: the clip holds its frame while this is false. */
    playing: () -> Boolean = { true },
    /** The first frame is on screen, so whatever is under the clip can be covered. */
    onFirstFrame: () -> Unit = {},
) {
    val context = LocalContext.current
    val firstFrame = rememberUpdatedState(onFirstFrame)
    val playingNow = rememberUpdatedState(playing)
    val urls = remember(clip) { listOfNotNull(clip.url, clip.fallbackUrl).distinct() }
    val player = remember(clip) {
        val screen = context.resources.displayMetrics.let { maxOf(it.widthPixels, it.heightPixels) }
        ExoPlayer.Builder(context)
            // Read through a cache on disk, so each lap of the loop replays what the first one fetched.
            .setMediaSourceFactory(DefaultMediaSourceFactory(CanvasClipCache.dataSource(context)))
            // A clip is a few seconds long: a few seconds ahead is all it needs, not the default's
            // fifty, which for a sharp clip is well over a hundred megabytes.
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(CLIP_BUFFER_MIN_MS, CLIP_BUFFER_MAX_MS, CLIP_START_MS, CLIP_START_MS)
                    .build(),
            )
            .build().apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                    // Streamed clips come in several renditions: the sharpest that fits this screen,
                    // not one picked from a bandwidth guess and left there for the loop, and not one
                    // sharper than the screen can show.
                    .setMaxVideoSize(screen, screen)
                    .setForceHighestSupportedBitrate(true)
                    .build()
                setMediaItems(urls.map(MediaItem::fromUri))
                playWhenReady = false
            }
    }
    DisposableEffect(player) {
        val fallBack = object : Player.Listener {
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                // The first address refused: try the next, if there is one.
                if (player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    player.prepare()
                }
            }
        }
        val frames = object : Player.Listener {
            override fun onRenderedFirstFrame() = firstFrame.value()
        }
        player.addListener(fallBack)
        player.addListener(frames)
        onDispose {
            player.removeListener(fallBack)
            player.removeListener(frames)
            player.release()
        }
    }
    LaunchedEffect(player) {
        snapshotFlow { playingNow.value() }.collect { play ->
            // Nothing is fetched until the clip is first shown playing: the player page is laid out
            // under the mini player too, where nobody sees it.
            if (play && player.playbackState == Player.STATE_IDLE && player.playerError == null) player.prepare()
            player.playWhenReady = play
        }
    }
    AndroidView(
        factory = { viewContext ->
            TextureView(viewContext).also { view ->
                player.setVideoTextureView(view)
                player.addListener(object : Player.Listener {
                    override fun onVideoSizeChanged(videoSize: VideoSize) = view.cropTo(videoSize)
                })
                view.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> view.cropTo(player.videoSize) }
            }
        },
        modifier = modifier,
    )
}

/** Scales the frame to cover the view, centred, rather than stretching it to the view's shape. */
private fun TextureView.cropTo(video: VideoSize) {
    val viewW = width.toFloat()
    val viewH = height.toFloat()
    if (viewW <= 0f || viewH <= 0f || video.width <= 0 || video.height <= 0) return
    val videoW = video.width * video.pixelWidthHeightRatio
    val videoH = video.height.toFloat()
    val cover = maxOf(viewW / videoW, viewH / videoH)
    // The texture is stretched to the view first; undo that, then cover.
    val sx = videoW * cover / viewW
    val sy = videoH * cover / viewH
    setTransform(Matrix().apply { setScale(sx, sy, viewW / 2f, viewH / 2f) })
}

private const val CLIP_BUFFER_MIN_MS = 4_000
private const val CLIP_BUFFER_MAX_MS = 8_000
private const val CLIP_START_MS = 1_000

/** Clips seen lately, so a loop, a reopened player or a track coming round again reads them off disk. */
@OptIn(UnstableApi::class)
private object CanvasClipCache {
    private const val LIMIT_BYTES = 200L * 1024 * 1024
    private var cache: SimpleCache? = null

    @Synchronized private fun cache(context: Context): SimpleCache = cache ?: run {
        val app = context.applicationContext
        SimpleCache(java.io.File(app.cacheDir, "canvas-clips"), LeastRecentlyUsedCacheEvictor(LIMIT_BYTES), `in`.melo.playback.AudioCache.database(app))
            .also { cache = it }
    }

    fun dataSource(context: Context): CacheDataSource.Factory = CacheDataSource.Factory()
        .setCache(cache(context))
        .setUpstreamDataSourceFactory(DefaultDataSource.Factory(context.applicationContext))
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
}
