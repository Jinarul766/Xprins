package com.example.cinevault.ui.screens

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.cinevault.data.local.SeedCatalog
import com.example.cinevault.data.model.Movie
import com.example.cinevault.data.model.UrlValidator
import com.example.cinevault.data.model.VideoQuality
import com.example.cinevault.data.remote.findActivity
import com.example.cinevault.ui.LocalAppStrings
import com.example.cinevault.ui.components.formatTimeMs
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MarqueeGold
import com.example.ui.theme.VoidObsidian
import kotlinx.coroutines.delay

private enum class PlayerSheetMode {
    NONE, QUALITY, SUBTITLES, AUDIO, SPEED
}

private data class TrackOption(
    val id: String,
    val label: String,
    val trackType: Int,
    val groupIndex: Int,
    val trackIndex: Int,
    val selected: Boolean
)

private data class VideoTrackOption(
    val height: Int,
    val width: Int,
    val bitrate: Int,
    val groupIndex: Int,
    val trackIndex: Int,
    val selected: Boolean
)

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    movie: Movie,
    isTrailer: Boolean,
    episodeNumber: Int,
    initialPositionMs: Long,
    onSaveProgress: (positionMs: Long, durationMs: Long, episodeNumber: Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    var selectedQuality by remember { mutableStateOf(VideoQuality.AUTO) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var controlsVisible by remember { mutableStateOf(true) }
    var controlsLocked by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(PlayerSheetMode.NONE) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var bufferedPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    var audioTrackOptions by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var subtitleTrackOptions by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var videoTrackOptions by remember { mutableStateOf<List<VideoTrackOption>>(emptyList()) }
    var subtitlesEnabled by remember { mutableStateOf(false) }
    var showResumedBadge by remember { mutableStateOf(!isTrailer && initialPositionMs > 2_000L) }
    var retryTick by remember { mutableIntStateOf(0) }
    var liveVideoHeight by remember { mutableIntStateOf(0) }
    var resizeModeIndex by remember { mutableIntStateOf(0) }
    var qualityToast by remember { mutableStateOf<String?>(null) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var gestureHudLabel by remember { mutableStateOf<String?>(null) }
    var gestureHudValue by remember { mutableFloatStateOf(0f) }
    var gestureIsBrightness by remember { mutableStateOf(true) }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    var brightnessLevel by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it in 0f..1f } ?: 0.65f
        )
    }
    val resizeModes = remember {
        listOf(
            AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Zoom",
            AspectRatioFrameLayout.RESIZE_MODE_FILL to "Fill"
        )
    }

    var fallbackAttemptIndex by remember(movie.id, isTrailer) { mutableIntStateOf(0) }

    val exoPlayer = remember(context) {
        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 1_500, 3_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setExceedRendererCapabilitiesIfNecessary(false)
                .setExceedVideoConstraintsIfNecessary(false)
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowVideoNonSeamlessAdaptiveness(true)
                .setTunnelingEnabled(false)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
        }
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("CineVault/1.0 (Android)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build()
            .apply {
                playWhenReady = true
            }
    }

    fun isProblematicStream(url: String): Boolean {
        return url.contains("gtv-videos-bucket") ||
            url.contains("bitdash-a.akamaihd.net") ||
            url.contains("tears-of-steel.mp4/.m3u8") ||
            url.contains("img_bipbop_adv_example_fmp4/master.m3u8") ||
            url.contains("bipbop_16x9_variant.m3u8") ||
            url.contains("pts_shift/master.m3u8") ||
            url.contains("assets.afcdn.com/video49/20210722/v_645516.m3u8")
    }

    fun resolveSafeCandidateUrl(quality: VideoQuality, attempt: Int): String {
        val requested = if (isTrailer) movie.effectiveTrailerUrl else movie.streamUrlForQuality(quality)
        val chain = buildList {
            if (!isProblematicStream(requested) && UrlValidator.isValidHttpsUrl(requested)) add(requested)
            SeedCatalog.verifiedFallbackStreams.forEach { if (it !in this) add(it) }
        }
        return chain.getOrElse(attempt.coerceAtLeast(0)) { SeedCatalog.STREAM_HLS_TEARS_OF_STEEL }
    }

    fun buildMediaItem(quality: VideoQuality, attempt: Int = fallbackAttemptIndex): MediaItem {
        val safeUrl = resolveSafeCandidateUrl(quality, attempt)
        val builder = MediaItem.Builder().setUri(Uri.parse(safeUrl))
        if (UrlValidator.isValidHttpsUrl(movie.subtitleUrl)) {
            val subtitleConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(movie.subtitleUrl))
                .setMimeType(MimeTypes.TEXT_VTT)
                .setLanguage("en")
                .setLabel("English CC")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subtitleConfig))
        }
        return builder.build()
    }

    fun findBestVideoTrackForQuality(quality: VideoQuality): VideoTrackOption? {
        if (quality == VideoQuality.AUTO || videoTrackOptions.isEmpty()) return null
        val target = quality.maxHeightPx
        val ceiling = if (quality == VideoQuality.Q_720P) 760 else target + 24
        val underOrEqual = videoTrackOptions.filter { it.height in 1..ceiling }
        return if (underOrEqual.isNotEmpty()) {
            underOrEqual.maxWithOrNull(compareBy<VideoTrackOption> { it.height }.thenBy { it.bitrate })
        } else {
            videoTrackOptions.minByOrNull { it.height }
        }
    }

    // Load media & apply resume position safely
    LaunchedEffect(movie.id, isTrailer, retryTick) {
        errorMessage = null
        isBuffering = true
        fallbackAttemptIndex = 0
        val startPos = if (!isTrailer && initialPositionMs > 2_000L) initialPositionMs else 0L
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        exoPlayer.setMediaItem(buildMediaItem(selectedQuality, 0), startPos)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    // Apply quality constraints & seamless in-place HLS track switching preserving exact position
    fun applyQuality(quality: VideoQuality, customToast: String? = null) {
        val prevPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val previousUrl = resolveSafeCandidateUrl(selectedQuality, fallbackAttemptIndex)
        val nextUrl = resolveSafeCandidateUrl(quality, 0)
        selectedQuality = quality

        val paramsBuilder = exoPlayer.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)

        if (quality == VideoQuality.AUTO) {
            paramsBuilder.clearVideoSizeConstraints()
            paramsBuilder.setForceHighestSupportedBitrate(false)
            exoPlayer.trackSelectionParameters = paramsBuilder.build()
            qualityToast = customToast ?: "Quality: Auto (Adaptive HD)"
            return
        }

        val needsStreamReload = previousUrl != nextUrl && !isTrailer
        if (needsStreamReload) {
            paramsBuilder.setMaxVideoSize(Int.MAX_VALUE, quality.maxHeightPx + 40)
            paramsBuilder.setForceHighestSupportedBitrate(quality == VideoQuality.Q_1080P || quality == VideoQuality.Q_720P)
            exoPlayer.trackSelectionParameters = paramsBuilder.build()
            isBuffering = true
            errorMessage = null
            fallbackAttemptIndex = 0
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.setMediaItem(buildMediaItem(quality, 0), prevPos)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            qualityToast = customToast ?: "Quality set to ${quality.label}"
            return
        }

        val matchedTrack = findBestVideoTrackForQuality(quality)
        val group = matchedTrack?.let { exoPlayer.currentTracks.groups.getOrNull(it.groupIndex) }
        if (matchedTrack != null && group != null && group.isTrackSupported(matchedTrack.trackIndex)) {
            paramsBuilder.clearVideoSizeConstraints()
            paramsBuilder.setOverrideForType(
                TrackSelectionOverride(group.mediaTrackGroup, matchedTrack.trackIndex)
            )
            exoPlayer.trackSelectionParameters = paramsBuilder.build()
            val actualLabel = "${matchedTrack.height}p"
            qualityToast = customToast ?: if (matchedTrack.height != quality.maxHeightPx) {
                "Quality: $actualLabel (best HD available)"
            } else {
                "Quality locked to $actualLabel"
            }
        } else {
            paramsBuilder.setMaxVideoSize(Int.MAX_VALUE, quality.maxHeightPx + 40)
            paramsBuilder.setForceHighestSupportedBitrate(quality == VideoQuality.Q_1080P || quality == VideoQuality.Q_720P)
            exoPlayer.trackSelectionParameters = paramsBuilder.build()
            qualityToast = customToast ?: "Quality set to ${quality.label}"
        }
    }

    fun refreshTrackOptions(tracks: Tracks) {
        val audio = mutableListOf<TrackOption>()
        val subs = mutableListOf<TrackOption>()
        val videos = mutableListOf<VideoTrackOption>()
        tracks.groups.forEachIndexed { gIdx, group ->
            for (tIdx in 0 until group.length) {
                if (!group.isTrackSupported(tIdx)) continue
                val format = group.getTrackFormat(tIdx)
                when (group.type) {
                    C.TRACK_TYPE_VIDEO -> {
                        if (format.height > 0) {
                            videos.add(
                                VideoTrackOption(
                                    height = format.height,
                                    width = format.width,
                                    bitrate = format.bitrate.coerceAtLeast(0),
                                    groupIndex = gIdx,
                                    trackIndex = tIdx,
                                    selected = group.isTrackSelected(tIdx)
                                )
                            )
                        }
                    }
                    C.TRACK_TYPE_AUDIO -> {
                        val label = listOfNotNull(
                            format.label?.takeIf { it.isNotBlank() },
                            format.language?.takeIf { it.isNotBlank() && it != "und" }?.uppercase()
                        ).joinToString(" • ").ifBlank { "Audio Track ${audio.size + 1}" }
                        audio.add(
                            TrackOption(
                                id = "${group.type}_${gIdx}_$tIdx",
                                label = label,
                                trackType = group.type,
                                groupIndex = gIdx,
                                trackIndex = tIdx,
                                selected = group.isTrackSelected(tIdx)
                            )
                        )
                    }
                    C.TRACK_TYPE_TEXT -> {
                        val label = listOfNotNull(
                            format.label?.takeIf { it.isNotBlank() },
                            format.language?.takeIf { it.isNotBlank() && it != "und" }?.uppercase()
                        ).joinToString(" • ").ifBlank { "Subtitle ${subs.size + 1}" }
                        subs.add(
                            TrackOption(
                                id = "${group.type}_${gIdx}_$tIdx",
                                label = label,
                                trackType = group.type,
                                groupIndex = gIdx,
                                trackIndex = tIdx,
                                selected = group.isTrackSelected(tIdx)
                            )
                        )
                    }
                }
            }
        }
        audioTrackOptions = audio
        subtitleTrackOptions = subs
        videoTrackOptions = videos
            .groupBy { it.height }
            .values
            .mapNotNull { list -> list.maxByOrNull { it.bitrate } }
            .sortedBy { it.height }
    }

    // Player listener & lifecycle cleanup
    DisposableEffect(exoPlayer, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    errorMessage = null
                }
                if (playbackState == Player.STATE_ENDED && !isTrailer) {
                    onSaveProgress(exoPlayer.duration.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L), episodeNumber)
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTrackOptions(tracks)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0) {
                    liveVideoHeight = videoSize.height
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val isDecoderError = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED

                if (isDecoderError && selectedQuality != VideoQuality.AUTO) {
                    val lowerQuality = when (selectedQuality) {
                        VideoQuality.Q_1080P -> VideoQuality.Q_720P
                        VideoQuality.Q_720P -> VideoQuality.Q_480P
                        VideoQuality.Q_480P -> VideoQuality.Q_360P
                        VideoQuality.Q_360P -> VideoQuality.AUTO
                        VideoQuality.AUTO -> VideoQuality.AUTO
                    }
                    val resumeAt = exoPlayer.currentPosition.coerceAtLeast(0L)
                    applyQuality(lowerQuality, customToast = "HD unsupported here — switched to ${lowerQuality.label}")
                    exoPlayer.prepare()
                    exoPlayer.seekTo(resumeAt)
                    exoPlayer.playWhenReady = true
                    return
                }

                val maxAttempts = SeedCatalog.verifiedFallbackStreams.size
                val isRecoverable = isDecoderError ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
                if (isRecoverable && fallbackAttemptIndex < maxAttempts) {
                    val resumeAt = exoPlayer.currentPosition.coerceAtLeast(0L)
                    fallbackAttemptIndex += 1
                    isBuffering = true
                    errorMessage = null
                    exoPlayer.stop()
                    exoPlayer.clearMediaItems()
                    exoPlayer.setMediaItem(buildMediaItem(selectedQuality, fallbackAttemptIndex), resumeAt)
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                    qualityToast = "Switching to backup HD stream…"
                } else {
                    isBuffering = false
                    errorMessage = "Playback failed (${error.errorCodeName}). Check network and retry."
                }
            }
        }
        exoPlayer.addListener(listener)

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    if (!isTrailer && exoPlayer.currentPosition > 1_000L) {
                        onSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L), episodeNumber)
                    }
                    exoPlayer.pause()
                }
                Lifecycle.Event.ON_STOP -> exoPlayer.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            if (!isTrailer && exoPlayer.currentPosition > 1_000L) {
                onSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L), episodeNumber)
            }
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(listener)
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { win ->
                val controller = WindowCompat.getInsetsController(win, view)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Immersive system bar toggle for landscape playback
    LaunchedEffect(isLandscape) {
        activity?.window?.let { win ->
            val controller = WindowCompat.getInsetsController(win, view)
            if (isLandscape) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Progress polling & periodic resume persistence
    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            if (!isScrubbing) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            bufferedPositionMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            tick++
            if (!isTrailer && isPlaying && tick % 10 == 0 && currentPositionMs > 2_000L) {
                onSaveProgress(currentPositionMs, durationMs, episodeNumber)
            }
            delay(500L)
        }
    }

    // Auto-hide controls & resumed badge
    LaunchedEffect(controlsVisible, isPlaying, activeSheet) {
        if (controlsVisible && isPlaying && activeSheet == PlayerSheetMode.NONE && !controlsLocked) {
            delay(4000L)
            controlsVisible = false
        }
    }
    LaunchedEffect(showResumedBadge) {
        if (showResumedBadge) {
            delay(3200L)
            showResumedBadge = false
        }
    }
    LaunchedEffect(qualityToast) {
        if (qualityToast != null) {
            delay(2000L)
            qualityToast = null
        }
    }
    LaunchedEffect(seekFeedbackText) {
        if (seekFeedbackText != null) {
            delay(900L)
            seekFeedbackText = null
        }
    }
    LaunchedEffect(gestureHudLabel) {
        if (gestureHudLabel != null) {
            delay(1200L)
            gestureHudLabel = null
        }
    }

    val currentResize = resizeModes[resizeModeIndex % resizeModes.size]
    val liveResolutionLabel = when {
        liveVideoHeight >= 1000 -> "${liveVideoHeight}p FHD"
        liveVideoHeight >= 700 -> "${liveVideoHeight}p HD"
        liveVideoHeight > 0 -> "${liveVideoHeight}p"
        else -> ""
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
            .pointerInput(controlsLocked, containerSize.width) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { offset ->
                        if (controlsLocked || containerSize.width <= 0) return@detectTapGestures
                        if (offset.x < containerSize.width * 0.45f) {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            seekFeedbackText = "⏪ -10s"
                        } else if (offset.x > containerSize.width * 0.55f) {
                            val target = exoPlayer.currentPosition + 10_000L
                            exoPlayer.seekTo(if (durationMs > 0) target.coerceAtMost(durationMs) else target)
                            seekFeedbackText = "+10s ⏩"
                        } else {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        }
                    }
                )
            }
            .pointerInput(controlsLocked, containerSize.width, containerSize.height) {
                detectVerticalDragGestures(
                    onVerticalDrag = { change, dragAmount ->
                        if (controlsLocked || containerSize.width <= 0 || containerSize.height <= 0) return@detectVerticalDragGestures
                        change.consume()
                        val delta = -dragAmount / (containerSize.height * 0.85f)
                        if (change.position.x < containerSize.width * 0.5f) {
                            val next = (brightnessLevel + delta).coerceIn(0.05f, 1.0f)
                            brightnessLevel = next
                            activity?.window?.let { win ->
                                val lp = win.attributes
                                lp.screenBrightness = next
                                win.attributes = lp
                            }
                            gestureIsBrightness = true
                            gestureHudValue = next
                            gestureHudLabel = "${(next * 100).toInt()}%"
                        } else {
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol
                            val next = (currentVol + delta).coerceIn(0f, 1f)
                            val targetIndex = (next * maxVol).toInt().coerceIn(0, maxVol)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetIndex, 0)
                            gestureIsBrightness = false
                            gestureHudValue = targetIndex.toFloat() / maxVol
                            gestureHudLabel = "${(gestureHudValue * 100).toInt()}%"
                        }
                    }
                )
            }
    ) {
        val playerModifier = if (isLandscape || currentResize.first != AspectRatioFrameLayout.RESIZE_MODE_FIT) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .align(Alignment.Center)
        }

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = currentResize.first
                    keepScreenOn = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { playerView ->
                if (playerView.player != exoPlayer) {
                    playerView.player = exoPlayer
                }
                if (playerView.resizeMode != currentResize.first) {
                    playerView.resizeMode = currentResize.first
                }
            },
            modifier = playerModifier.testTag("exoplayer_surface")
        )

        // Floating Gesture HUD (Brightness / Volume)
        AnimatedVisibility(
            visible = gestureHudLabel != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                color = VoidObsidian.copy(alpha = 0.86f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (gestureIsBrightness) Icons.Default.BrightnessHigh else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = if (gestureIsBrightness) MarqueeGold else ElectricCyan
                    )
                    Text(
                        text = if (gestureIsBrightness) "Brightness ${gestureHudLabel.orEmpty()}" else "Volume ${gestureHudLabel.orEmpty()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
            }
        }

        // Double-tap seek feedback pill
        AnimatedVisibility(
            visible = seekFeedbackText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 104.dp)
        ) {
            Surface(
                color = VoidObsidian.copy(alpha = 0.85f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, CinemaCrimson.copy(alpha = 0.6f))
            ) {
                Text(
                    text = seekFeedbackText.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Quality change confirmation pill
        AnimatedVisibility(
            visible = qualityToast != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 64.dp)
        ) {
            Surface(
                color = VoidObsidian.copy(alpha = 0.88f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MarqueeGold.copy(alpha = 0.7f))
            ) {
                Text(
                    text = qualityToast.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MarqueeGold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        // Buffering spinner
        if (isBuffering && errorMessage == null) {
            CircularProgressIndicator(
                color = CinemaCrimson,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(52.dp)
            )
        }

        // Resumed indicator pill
        AnimatedVisibility(
            visible = showResumedBadge,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 64.dp)
        ) {
            Surface(
                color = VoidObsidian.copy(alpha = 0.85f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Text(
                    text = "Resumed from ${formatTimeMs(initialPositionMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MarqueeGold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        // Network/Stream Error Overlay
        if (errorMessage != null) {
            Surface(
                color = VoidObsidian.copy(alpha = 0.92f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, CinemaCrimson.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = CinemaCrimson,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = errorMessage ?: "Unable to stream video",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White
                    )
                    Button(
                        onClick = { retryTick++ },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaCrimson),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("player_retry_button")
                    ) {
                        Text("Retry Stream")
                    }
                }
            }
        }

        // Controls Overlay
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.72f),
                            0.35f to Color.Black.copy(alpha = 0.25f),
                            0.7f to Color.Black.copy(alpha = 0.25f),
                            1f to Color.Black.copy(alpha = 0.85f)
                        )
                    )
                    .safeDrawingPadding()
            ) {
                if (controlsLocked) {
                    IconButton(
                        onClick = { controlsLocked = false },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(20.dp)
                            .clip(CircleShape)
                            .background(VoidObsidian.copy(alpha = 0.75f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = "Unlock player controls",
                            tint = MarqueeGold
                        )
                    }
                } else {
                    // Top bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close player",
                                tint = Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = movie.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    if (isTrailer) append("Official Trailer")
                                    else if (movie.episodesCount > 0) append("Episode $episodeNumber")
                                    else append(movie.genre)
                                    append(" • ")
                                    append(if (liveResolutionLabel.isNotEmpty() && selectedQuality == VideoQuality.AUTO) "Auto ($liveResolutionLabel)" else selectedQuality.label)
                                    append(" • ${playbackSpeed}x")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                        Surface(
                            color = VoidObsidian.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MarqueeGold.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { activeSheet = PlayerSheetMode.QUALITY }
                                .padding(horizontal = 2.dp)
                                .testTag("player_top_quality_badge")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (selectedQuality == VideoQuality.AUTO && liveVideoHeight > 0) {
                                        "AUTO ${liveVideoHeight}P"
                                    } else {
                                        selectedQuality.label.uppercase()
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MarqueeGold
                                )
                            }
                        }
                        IconButton(onClick = { controlsLocked = true }) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Lock controls",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = {
                                activity?.requestedOrientation = if (isLandscape) {
                                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                }
                            },
                            modifier = Modifier.testTag("player_rotate_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ScreenRotation,
                                contentDescription = "Toggle landscape or portrait",
                                tint = Color.White
                            )
                        }
                    }

                    // Center transport controls
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            },
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Replay10,
                                contentDescription = "Rewind 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(CinemaCrimson)
                                .testTag("player_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val target = exoPlayer.currentPosition + 10_000L
                                exoPlayer.seekTo(if (durationMs > 0) target.coerceAtMost(durationMs) else target)
                            },
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    // Bottom seek bar + quick feature pills
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        val displayPos = if (isScrubbing) scrubPositionMs else currentPositionMs
                        val sliderMax = durationMs.coerceAtLeast(1L).toFloat()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatTimeMs(displayPos),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                            Slider(
                                value = displayPos.coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat(),
                                onValueChange = {
                                    isScrubbing = true
                                    scrubPositionMs = it.toLong()
                                },
                                onValueChangeFinished = {
                                    exoPlayer.seekTo(scrubPositionMs)
                                    isScrubbing = false
                                },
                                valueRange = 0f..sliderMax,
                                colors = SliderDefaults.colors(
                                    thumbColor = CinemaCrimson,
                                    activeTrackColor = CinemaCrimson,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp)
                            )
                            Text(
                                text = formatTimeMs(durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }

                        if (bufferedPositionMs > currentPositionMs && durationMs > 0L) {
                            Text(
                                text = "Buffered ${((bufferedPositionMs.toFloat() / durationMs) * 100).toInt().coerceIn(0, 100)}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.padding(start = 42.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            PlayerControlPill(
                                icon = Icons.Default.HighQuality,
                                label = selectedQuality.label,
                                tint = MarqueeGold,
                                onClick = { activeSheet = PlayerSheetMode.QUALITY },
                                testTag = "player_quality_button"
                            )
                            PlayerControlPill(
                                icon = Icons.Default.AspectRatio,
                                label = currentResize.second,
                                onClick = { resizeModeIndex = (resizeModeIndex + 1) % resizeModes.size },
                                testTag = "player_aspect_button"
                            )
                            PlayerControlPill(
                                icon = Icons.Default.Subtitles,
                                label = if (subtitlesEnabled) LocalAppStrings.current.ccOn else LocalAppStrings.current.ccOff,
                                tint = if (subtitlesEnabled) ElectricCyan else Color.White,
                                onClick = { activeSheet = PlayerSheetMode.SUBTITLES },
                                testTag = "player_subtitles_button"
                            )
                            PlayerControlPill(
                                icon = Icons.Default.GraphicEq,
                                label = LocalAppStrings.current.audioLabel,
                                onClick = { activeSheet = PlayerSheetMode.AUDIO },
                                testTag = "player_audio_button"
                            )
                            PlayerControlPill(
                                icon = Icons.Default.Speed,
                                label = "${playbackSpeed}x",
                                onClick = { activeSheet = PlayerSheetMode.SPEED },
                                testTag = "player_speed_button"
                            )
                        }
                    }
                }
            }
        }
    }

    // Track / Quality / Speed Modal Bottom Sheet
    if (activeSheet != PlayerSheetMode.NONE) {
        val strings = LocalAppStrings.current
        ModalBottomSheet(
            onDismissRequest = { activeSheet = PlayerSheetMode.NONE },
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                when (activeSheet) {
                    PlayerSheetMode.QUALITY -> {
                        Text(strings.streamingQuality, style = MaterialTheme.typography.titleLarge)
                        if (liveResolutionLabel.isNotEmpty()) {
                            Text(
                                text = "${strings.currentPlayback}: $liveResolutionLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = MarqueeGold,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        VideoQuality.entries.forEach { q ->
                            val matched = findBestVideoTrackForQuality(q)
                            val availabilityTag = when {
                                q == VideoQuality.AUTO -> "Adaptive • Best for your internet"
                                matched != null && matched.height >= q.maxHeightPx - 40 -> {
                                    val mbps = if (matched.bitrate > 0) " • %.1f Mbps".format(matched.bitrate / 1_000_000f) else ""
                                    "Available (${matched.height}p$mbps)"
                                }
                                matched != null -> "Best match: ${matched.height}p"
                                else -> when (q) {
                                    VideoQuality.Q_360P -> "Data Saver • ~150 MB/hr"
                                    VideoQuality.Q_480P -> "Standard SD • ~350 MB/hr"
                                    VideoQuality.Q_720P -> "HD Crisp • ~700 MB/hr"
                                    VideoQuality.Q_1080P -> "Full HD • ~1.5 GB/hr"
                                    VideoQuality.AUTO -> "Adaptive"
                                }
                            }
                            SheetOptionRow(
                                label = if (q == VideoQuality.AUTO) strings.autoAdaptive else "${q.label} — $availabilityTag",
                                selected = selectedQuality == q,
                                onClick = {
                                    applyQuality(q)
                                    activeSheet = PlayerSheetMode.NONE
                                }
                            )
                        }
                    }

                    PlayerSheetMode.SUBTITLES -> {
                        Text(strings.subtitlesTitle, style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(10.dp))
                        SheetOptionRow(
                            label = "Off",
                            selected = !subtitlesEnabled,
                            onClick = {
                                subtitlesEnabled = false
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                    .build()
                                activeSheet = PlayerSheetMode.NONE
                            }
                        )
                        if (subtitleTrackOptions.isEmpty()) {
                            Text(
                                text = "No embedded subtitle track in this stream. Admins can attach a WebVTT URL in Admin Panel.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            subtitleTrackOptions.forEach { opt ->
                                SheetOptionRow(
                                    label = opt.label,
                                    selected = subtitlesEnabled && opt.selected,
                                    onClick = {
                                        val group = exoPlayer.currentTracks.groups.getOrNull(opt.groupIndex)
                                        if (group != null) {
                                            subtitlesEnabled = true
                                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                                .buildUpon()
                                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                                .setOverrideForType(
                                                    TrackSelectionOverride(group.mediaTrackGroup, opt.trackIndex)
                                                )
                                                .build()
                                        }
                                        activeSheet = PlayerSheetMode.NONE
                                    }
                                )
                            }
                        }
                    }

                    PlayerSheetMode.AUDIO -> {
                        Text(strings.audioTrackTitle, style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(10.dp))
                        if (audioTrackOptions.isEmpty()) {
                            movie.audioTracks.forEachIndexed { idx, label ->
                                SheetOptionRow(
                                    label = "$label (Default)",
                                    selected = idx == 0,
                                    onClick = { activeSheet = PlayerSheetMode.NONE }
                                )
                            }
                        } else {
                            audioTrackOptions.forEach { opt ->
                                SheetOptionRow(
                                    label = opt.label,
                                    selected = opt.selected,
                                    onClick = {
                                        val group = exoPlayer.currentTracks.groups.getOrNull(opt.groupIndex)
                                        if (group != null) {
                                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                                .buildUpon()
                                                .setOverrideForType(
                                                    TrackSelectionOverride(group.mediaTrackGroup, opt.trackIndex)
                                                )
                                                .build()
                                        }
                                        activeSheet = PlayerSheetMode.NONE
                                    }
                                )
                            }
                        }
                    }

                    PlayerSheetMode.SPEED -> {
                        Text(strings.speedTitle, style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(10.dp))
                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                            SheetOptionRow(
                                label = if (speed == 1.0f) "1.0x (Normal)" else "${speed}x",
                                selected = playbackSpeed == speed,
                                onClick = {
                                    playbackSpeed = speed
                                    exoPlayer.setPlaybackSpeed(speed)
                                    activeSheet = PlayerSheetMode.NONE
                                }
                            )
                        }
                    }

                    PlayerSheetMode.NONE -> Unit
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun PlayerControlPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = Color.White
) {
    Surface(
        color = VoidObsidian.copy(alpha = 0.6f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = tint)
        }
    }
}

@Composable
private fun SheetOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (selected) CinemaCrimson else MaterialTheme.colorScheme.onSurface
        )
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected",
                tint = CinemaCrimson
            )
        }
    }
}
