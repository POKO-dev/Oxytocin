/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * Disk SimpleCache video loop architecture adapted from Mochy Music (GPL-3.0).
 */

package chromahub.rhythm.app.shared.presentation.components.player

import android.content.Context
import android.media.MediaFormat
import android.os.Build
import android.os.Handler
import android.view.TextureView
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.isEmpty
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import androidx.media3.ui.AspectRatioFrameLayout
import chromahub.rhythm.app.network.AppleMusicCanvasProvider
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import java.io.File
import java.util.Locale

@OptIn(UnstableApi::class)
internal object CanvasVideoHdrPolicy {
    fun isHdrColorTransfer(colorTransfer: Int): Boolean =
        colorTransfer == C.COLOR_TRANSFER_ST2084 || colorTransfer == C.COLOR_TRANSFER_HLG

    fun isHdrFormat(
        sampleMimeType: String?,
        codecs: String?,
        colorTransfer: Int,
    ): Boolean {
        if (isHdrColorTransfer(colorTransfer)) return true
        if (sampleMimeType.equals(MimeTypes.VIDEO_DOLBY_VISION, ignoreCase = true)) return true
        val lowerCodecs = codecs?.lowercase(Locale.ROOT).orEmpty()
        return lowerCodecs.contains("dvh1") || lowerCodecs.contains("dvhe")
    }

    fun isHdrFormat(format: Format): Boolean {
        if (ColorInfo.isTransferHdr(format.colorInfo)) return true
        return isHdrFormat(
            sampleMimeType = format.sampleMimeType,
            codecs = format.codecs,
            colorTransfer = format.colorInfo?.colorTransfer ?: Format.NO_VALUE,
        )
    }

    fun selectSupportedSdrIndices(
        trackCount: Int,
        isSupported: (Int) -> Boolean,
        isHdr: (Int) -> Boolean,
    ): List<Int> {
        val indices = ArrayList<Int>(trackCount)
        for (i in 0 until trackCount) {
            if (isSupported(i) && !isHdr(i)) {
                indices.add(i)
            }
        }
        return indices
    }
}

@OptIn(UnstableApi::class)
private class CanvasSdrAwareRenderersFactory(
    context: Context,
    private val allowHdrProvider: () -> Boolean,
) : DefaultRenderersFactory(context) {
    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>,
    ) {
        val videoRenderer = object : MediaCodecVideoRenderer(
            context,
            codecAdapterFactory,
            mediaCodecSelector,
            allowedVideoJoiningTimeMs,
            enableDecoderFallback,
            eventHandler,
            eventListener,
            MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY,
        ) {
            override fun getMediaFormat(
                format: Format,
                codecMimeType: String,
                codecMaxValues: CodecMaxValues,
                codecOperatingRate: Float,
                deviceNeedsNoPostProcessWorkaround: Boolean,
                tunnelingAudioSessionId: Int,
            ): MediaFormat {
                val mediaFormat = super.getMediaFormat(
                    format,
                    codecMimeType,
                    codecMaxValues,
                    codecOperatingRate,
                    deviceNeedsNoPostProcessWorkaround,
                    tunnelingAudioSessionId,
                )
                if (!allowHdrProvider() &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    CanvasVideoHdrPolicy.isHdrFormat(format)
                ) {
                    mediaFormat.setInteger(
                        MediaFormat.KEY_COLOR_TRANSFER_REQUEST,
                        MediaFormat.COLOR_TRANSFER_SDR_VIDEO,
                    )
                }
                return mediaFormat
            }
        }
        out.add(videoRenderer)
    }
}

@OptIn(UnstableApi::class)
private object CanvasVideoCache {
    private const val MAX_CACHE_BYTES = 300L * 1024L * 1024L // 300 MB
    private const val CACHE_DIR_NAME = "canvas_video_cache"

    @Volatile
    private var cache: SimpleCache? = null

    fun get(context: Context): SimpleCache? {
        cache?.let { return it }
        return synchronized(this) {
            cache ?: runCatching {
                val appContext = context.applicationContext
                val dir = File(appContext.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
                SimpleCache(
                    dir,
                    LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES),
                    StandaloneDatabaseProvider(appContext),
                )
            }.getOrNull()?.also { cache = it }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun CanvasArtworkPlayer(
    primaryUrl: String?,
    fallbackUrl: String?,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    alwaysPlay: Boolean = false,
    onAspectRatioResolved: ((Float) -> Unit)? = null,
    onVideoReadyChanged: ((Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val hdr = LocalOxytocinHdrConfig.current
    val allowHdrVideo = hdr.contentHdrActive
    val primary = primaryUrl?.takeIf { it.isNotBlank() }
    val fallback = fallbackUrl?.takeIf { it.isNotBlank() }
    val initial = primary ?: fallback ?: return

    var currentUrl by remember(primary, fallback) { mutableStateOf(initial) }
    var isVideoReady by remember(primary, fallback) { mutableStateOf(false) }
    var videoAspectRatio by remember(primary, fallback) { mutableFloatStateOf(0f) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var retried by remember(primary, fallback) { mutableStateOf(false) }
    var activeTrackIsHdr by remember { mutableStateOf(false) }
    var isAppForeground by remember { mutableStateOf(true) }
    var boundTextureView by remember { mutableStateOf<TextureView?>(null) }

    val normalizedCurrentUrl = currentUrl.trim()
    val expectedMediaId = remember(normalizedCurrentUrl, reloadNonce) {
        "$reloadNonce:$normalizedCurrentUrl"
    }

    val effectivePlaying = (alwaysPlay || isPlaying) && isAppForeground
    val currentIsPlaying by rememberUpdatedState(effectivePlaying)
    val currentUrlState = rememberUpdatedState(currentUrl)
    val expectedMediaIdState = rememberUpdatedState(expectedMediaId)
    val allowHdrVideoState = rememberUpdatedState(allowHdrVideo)
    val primaryState = rememberUpdatedState(primary)
    val fallbackState = rememberUpdatedState(fallback)
    val aspectRatioCallbackState = rememberUpdatedState(onAspectRatioResolved)
    val videoReadyCallbackState = rememberUpdatedState(onVideoReadyChanged)

    LaunchedEffect(isVideoReady) {
        videoReadyCallbackState.value?.invoke(isVideoReady)
    }
    DisposableEffect(Unit) {
        onDispose {
            videoReadyCallbackState.value?.invoke(false)
        }
    }

    val mediaSourceFactory = remember(appContext) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(AppleMusicCanvasProvider.APPLE_USER_AGENT)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(20_000)
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(
                mapOf(
                    "Origin" to AppleMusicCanvasProvider.APPLE_ORIGIN,
                    "Referer" to AppleMusicCanvasProvider.APPLE_REFERER,
                )
            )
        val upstreamFactory = DefaultDataSource.Factory(appContext, httpFactory)
        val simpleCache = CanvasVideoCache.get(appContext)
        val cachingFactory = if (simpleCache != null) {
            CacheDataSource.Factory()
                .setCache(simpleCache)
                .setUpstreamDataSourceFactory(upstreamFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        } else {
            upstreamFactory
        }
        DefaultMediaSourceFactory(cachingFactory)
    }

    val localMediaSourceFactory = remember(appContext) {
        DefaultMediaSourceFactory(DefaultDataSource.Factory(appContext))
    }

    // Reuse a single track selector & ExoPlayer for the lifetime of this mounted view
    // so track skips and primary -> fallback swaps never orphan the TextureView surface.
    val trackSelector = remember(appContext) {
        DefaultTrackSelector(appContext).apply {
            parameters = buildUponParameters()
                .setForceHighestSupportedBitrate(true)
                .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                .apply {
                    if (!allowHdrVideoState.value) {
                        setPreferredVideoMimeType(MimeTypes.VIDEO_H264)
                    } else {
                        setPreferredVideoMimeType(null)
                    }
                }
                .build()
        }
    }

    val exoPlayer = remember(appContext, trackSelector) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(1_200, 5_000, 120, 400)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = CanvasSdrAwareRenderersFactory(
            context = appContext,
            allowHdrProvider = { allowHdrVideoState.value },
        ).apply {
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
            setEnableDecoderFallback(true)
        }

        ExoPlayer.Builder(appContext, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .build()
            .apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    false,
                )
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = currentIsPlaying
            }
    }

    var previousAllowHdr by remember { mutableStateOf(allowHdrVideo) }
    LaunchedEffect(trackSelector, allowHdrVideo) {
        val builder = trackSelector.buildUponParameters()
            .setForceHighestSupportedBitrate(true)
            .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .setPreferredVideoMimeType(if (allowHdrVideo) null else MimeTypes.VIDEO_H264)
        trackSelector.parameters = builder.build()

        if (previousAllowHdr != allowHdrVideo) {
            previousAllowHdr = allowHdrVideo
            if (activeTrackIsHdr || !allowHdrVideo) {
                isVideoReady = false
                reloadNonce++
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isAppForeground = true
                Lifecycle.Event.ON_PAUSE -> isAppForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(effectivePlaying, exoPlayer) {
        exoPlayer.playWhenReady = effectivePlaying
    }

    DisposableEffect(exoPlayer, trackSelector) {
        val listener = object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                if (exoPlayer.currentMediaItem?.mediaId != expectedMediaIdState.value) return
                var selectedHdr = false
                val desiredOverrides = LinkedHashSet<TrackSelectionOverride>()
                for (group in tracks.groups) {
                    if (group.type != C.TRACK_TYPE_VIDEO) continue
                    for (i in 0 until group.length) {
                        if (group.isTrackSelected(i) && CanvasVideoHdrPolicy.isHdrFormat(group.getTrackFormat(i))) {
                            selectedHdr = true
                        }
                    }
                    if (!allowHdrVideoState.value) {
                        val sdrIndices = CanvasVideoHdrPolicy.selectSupportedSdrIndices(
                            trackCount = group.length,
                            isSupported = { idx -> group.isTrackSupported(idx) },
                            isHdr = { idx -> CanvasVideoHdrPolicy.isHdrFormat(group.getTrackFormat(idx)) },
                        )
                        if (sdrIndices.isNotEmpty() && sdrIndices.size < group.length) {
                            desiredOverrides.add(TrackSelectionOverride(group.mediaTrackGroup, sdrIndices))
                        }
                    }
                }
                activeTrackIsHdr = selectedHdr

                val currentVideoOverrides = trackSelector.parameters.overrides.values
                    .filter { it.type == C.TRACK_TYPE_VIDEO }
                    .toSet()
                if (!allowHdrVideoState.value && desiredOverrides.isNotEmpty() && desiredOverrides != currentVideoOverrides) {
                    val builder = trackSelector.buildUponParameters()
                        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    for (override in desiredOverrides) {
                        builder.addOverride(override)
                    }
                    trackSelector.parameters = builder.build()
                } else if (allowHdrVideoState.value && currentVideoOverrides.isNotEmpty()) {
                    trackSelector.parameters = trackSelector.buildUponParameters()
                        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                        .build()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (exoPlayer.currentMediaItem?.mediaId != expectedMediaIdState.value) return
                val next = if (currentUrlState.value == primaryState.value) fallbackState.value else null
                isVideoReady = false
                if (!next.isNullOrBlank() && next.trim() != currentUrlState.value.trim()) {
                    currentUrl = next
                } else if (!retried && currentIsPlaying) {
                    retried = true
                    reloadNonce++
                }
            }

            override fun onRenderedFirstFrame() {
                if (exoPlayer.currentMediaItem?.mediaId != expectedMediaIdState.value) return
                isVideoReady = true
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (exoPlayer.currentMediaItem?.mediaId != expectedMediaIdState.value) return
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height
                    videoAspectRatio = ratio
                    aspectRatioCallbackState.value?.invoke(ratio)
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(expectedMediaId, exoPlayer) {
        val isLocal = normalizedCurrentUrl.startsWith("file://", ignoreCase = true) ||
            normalizedCurrentUrl.startsWith("content://", ignoreCase = true)
        val isM3u8 = normalizedCurrentUrl.contains(".m3u8", ignoreCase = true) ||
            normalizedCurrentUrl.lowercase(Locale.ROOT).substringBefore("?").endsWith(".m3u8")
        val mimeType = when {
            isLocal || normalizedCurrentUrl.lowercase(Locale.ROOT).substringBefore("?").endsWith(".mp4") -> MimeTypes.VIDEO_MP4
            isM3u8 -> MimeTypes.APPLICATION_M3U8
            else -> MimeTypes.APPLICATION_M3U8
        }

        val mediaItem = MediaItem.Builder()
            .setMediaId(expectedMediaId)
            .setUri(normalizedCurrentUrl)
            .setMimeType(mimeType)
            .build()

        val source = if (isLocal) {
            localMediaSourceFactory.createMediaSource(mediaItem)
        } else {
            mediaSourceFactory.createMediaSource(mediaItem)
        }

        isVideoReady = false
        videoAspectRatio = 0f
        activeTrackIsHdr = false
        if (trackSelector.parameters.overrides.values.any { it.type == C.TRACK_TYPE_VIDEO }) {
            trackSelector.parameters = trackSelector.buildUponParameters()
                .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                .build()
        }
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        exoPlayer.setMediaSource(source)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = currentIsPlaying
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            boundTextureView?.let { tv ->
                runCatching { exoPlayer.clearVideoTextureView(tv) }
            }
            boundTextureView = null
            exoPlayer.release()
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (isVideoReady) 1f else 0f,
        animationSpec = tween(
            durationMillis = 200,
            easing = chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion.EasePhysical,
        ),
        label = "canvasAlpha",
    )

    AndroidView(
        factory = { ctx ->
            AspectRatioFrameLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                if (isEmpty()) {
                    val textureView = TextureView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
                    }
                    addView(textureView)
                    boundTextureView = textureView
                    exoPlayer.setVideoTextureView(textureView)
                    tag = exoPlayer
                }
            }
        },
        update = { view ->
            val textureView = if (view.childCount > 0) view.getChildAt(0) as? TextureView else null
            if (textureView != null && view.tag !== exoPlayer) {
                boundTextureView = textureView
                exoPlayer.setVideoTextureView(textureView)
                view.tag = exoPlayer
            }
            if (videoAspectRatio > 0f) {
                view.setAspectRatio(videoAspectRatio)
            }
        },
        onRelease = { view ->
            val textureView = if (view.childCount > 0) view.getChildAt(0) as? TextureView else null
            if (textureView != null && view.tag === exoPlayer) {
                runCatching { exoPlayer.clearVideoTextureView(textureView) }
            }
            if (boundTextureView === textureView) {
                boundTextureView = null
            }
            view.tag = null
        },
        modifier = modifier.alpha(alpha),
    )
}
