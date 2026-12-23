package com.example.cinevault.ui.screens

import android.view.Gravity
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import com.example.R
import com.example.cinevault.data.model.ContentType
import com.example.cinevault.data.model.Movie
import com.example.cinevault.data.model.UrlValidator
import com.example.cinevault.ui.LocalAppLanguage
import com.example.cinevault.ui.LocalAppStrings
import com.example.cinevault.ui.MainUiState
import com.example.cinevault.ui.components.HomeSkeletonLoader
import com.example.cinevault.ui.components.MetadataBadge
import com.example.cinevault.ui.components.MovieArtwork
import com.example.cinevault.ui.components.MovieRowSection
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MarqueeGold
import com.example.ui.theme.VoidObsidian
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: MainUiState,
    isScreenActive: Boolean = true,
    onMovieClick: (Movie) -> Unit,
    onWatchNow: (Movie) -> Unit,
    onToggleWatchlist: (Movie) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.isInitialLoading) {
        HomeSkeletonLoader()
        return
    }
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .background(VoidObsidian)
    ) {
        val progressMap = state.watchHistory.associate { it.movieId to it.progressFraction }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 104.dp)
        ) {
            // Hero Banner Carousel with integrated auto-playing trailer preview & floating top bar
            item(key = "hero_section") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (state.featuredMovies.isNotEmpty()) {
                        HeroCarousel(
                            featured = state.featuredMovies,
                            watchlistIds = state.watchlistIds,
                            isScreenActive = isScreenActive,
                            onWatchNow = onWatchNow,
                            onToggleWatchlist = onToggleWatchlist,
                            onDetails = onMovieClick
                        )
                    }
                    FloatingTopBrandBar(
                        languageShortBadge = currentLanguage.shortBadge,
                        onOpenLanguagePicker = onOpenLanguagePicker,
                        onOpenSearch = onOpenSearch,
                        onOpenAdmin = onOpenAdmin,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                    )
                }
            }

            // Continue Watching shelf
            if (state.continueWatching.isNotEmpty()) {
                item(key = "continue_watching") {
                    Spacer(modifier = Modifier.height(10.dp))
                    MovieRowSection(
                        title = strings.sectionContinueWatching,
                        movies = state.continueWatching.map { it.first },
                        onMovieClick = onWatchNow,
                        progressMap = progressMap
                    )
                }
            }

            // Dynamic category shelves
            items(state.shelves, key = { "shelf_${it.slug}" }) { shelf ->
                Spacer(modifier = Modifier.height(16.dp))
                MovieRowSection(
                    title = strings.shelfTitle(shelf.slug, shelf.title),
                    movies = shelf.movies,
                    onMovieClick = onMovieClick,
                    progressMap = progressMap
                )
            }

            // Ad-free & legal open-cinema trust badge
            item(key = "trust_footer") {
                Spacer(modifier = Modifier.height(24.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.adFreeTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.legalNotice,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingTopBrandBar(
    languageShortBadge: String,
    onOpenLanguagePicker: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAdmin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(VoidObsidian.copy(alpha = 0.58f))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_cinevault_logo_1798057116600),
                contentDescription = "CineVault logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "CINE",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White
            )
            Text(
                text = "VAULT",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = CinemaCrimson
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = VoidObsidian.copy(alpha = 0.58f),
                shape = CircleShape,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenLanguagePicker)
                    .testTag("home_language_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = strings.languageTitle,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = languageShortBadge,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
            IconButton(
                onClick = onOpenSearch,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(VoidObsidian.copy(alpha = 0.58f))
                    .testTag("home_search_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = strings.navSearch,
                    tint = Color.White
                )
            }
            IconButton(
                onClick = onOpenAdmin,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(VoidObsidian.copy(alpha = 0.58f))
                    .testTag("home_admin_button")
            ) {
                Icon(
                    imageVector = Icons.Default.AdminPanelSettings,
                    contentDescription = strings.adminStudio,
                    tint = MarqueeGold
                )
            }
        }
    }
}

internal fun resolveHeroPreviewUrl(movie: Movie): String? {
    val blocked = listOf("gtv-videos-bucket", "bitdash-a.akamaihd.net", "bipbop_16x9_variant.m3u8")
    return listOf(movie.trailerUrl, movie.url360p, movie.streamUrl).firstOrNull { url ->
        UrlValidator.isValidHttpsUrl(url) && blocked.none { url.contains(it) }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun HeroCarousel(
    featured: List<Movie>,
    watchlistIds: Set<String>,
    isScreenActive: Boolean,
    onWatchNow: (Movie) -> Unit,
    onToggleWatchlist: (Movie) -> Unit,
    onDetails: (Movie) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pagerState = rememberPagerState(pageCount = { featured.size })
    val strings = LocalAppStrings.current

    var isLifecycleResumed by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(true) }
    var isUserPaused by remember { mutableStateOf(false) }
    var isVideoReady by remember { mutableStateOf(false) }
    var previewVideoRatio by remember { mutableFloatStateOf(16f / 9f) }
    var activeMovieId by remember { mutableStateOf("") }

    val exoPlayer = remember(context) {
        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(4_000, 14_000, 800, 1_500)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setMaxVideoSize(1280, 720)
                .setExceedRendererCapabilitiesIfNecessary(false)
                .setExceedVideoConstraintsIfNecessary(false)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
        }
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("CineVault/1.0 (Android)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
        ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
                playWhenReady = false
            }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    isVideoReady = true
                }
            }

            override fun onRenderedFirstFrame() {
                isVideoReady = true
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    previewVideoRatio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isVideoReady = false
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.release()
        }
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    val settledPage = pagerState.settledPage.coerceIn(0, (featured.size - 1).coerceAtLeast(0))
    val settledMovie = featured.getOrNull(settledPage)

    LaunchedEffect(settledMovie?.id, isScreenActive, isLifecycleResumed, isUserPaused) {
        if (!isScreenActive || !isLifecycleResumed || settledMovie == null) {
            isVideoReady = false
            activeMovieId = ""
            exoPlayer.playWhenReady = false
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            return@LaunchedEffect
        }
        if (isUserPaused) {
            exoPlayer.playWhenReady = false
            exoPlayer.pause()
            return@LaunchedEffect
        }
        val previewUrl = resolveHeroPreviewUrl(settledMovie)
        if (previewUrl == null) {
            isVideoReady = false
            activeMovieId = ""
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            return@LaunchedEffect
        }
        if (activeMovieId != settledMovie.id) {
            isVideoReady = false
            exoPlayer.playWhenReady = false
            delay(450L)
            activeMovieId = settledMovie.id
            exoPlayer.setMediaItem(MediaItem.fromUri(previewUrl))
            exoPlayer.prepare()
        }
        exoPlayer.volume = if (isMuted) 0f else 1f
        exoPlayer.playWhenReady = true
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(470.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val movie = featured[page]
            val isSaved = movie.id in watchlistIds
            val showLiveVideo = page == settledPage &&
                activeMovieId == movie.id &&
                isScreenActive &&
                isLifecycleResumed &&
                isVideoReady &&
                !isUserPaused

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onDetails(movie) }
            ) {
                MovieArtwork(
                    movie = movie,
                    useBackdrop = true,
                    modifier = Modifier.fillMaxSize()
                )

                if (page == settledPage && activeMovieId == movie.id && isScreenActive && isLifecycleResumed) {
                    AnimatedVisibility(
                        visible = showLiveVideo,
                        enter = fadeIn(tween(420)),
                        exit = fadeOut(tween(180)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                AspectRatioFrameLayout(ctx).apply {
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    val tv = TextureView(ctx)
                                    addView(
                                        tv,
                                        FrameLayout.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            Gravity.CENTER
                                        )
                                    )
                                    tag = tv
                                }
                            },
                            update = { frame ->
                                frame.setAspectRatio(previewVideoRatio)
                                val tv = frame.tag as? TextureView
                                if (tv != null) {
                                    exoPlayer.setVideoTextureView(tv)
                                }
                            },
                            onRelease = { frame ->
                                val tv = frame.tag as? TextureView
                                if (tv != null) {
                                    exoPlayer.clearVideoTextureView(tv)
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Top scrim for brand bar legibility
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to VoidObsidian.copy(alpha = 0.78f),
                                1f to Color.Transparent
                            )
                        )
                )
                // Bottom deep theatrical vignette
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.35f to Color.Transparent,
                                0.68f to VoidObsidian.copy(alpha = 0.78f),
                                1.0f to VoidObsidian
                            )
                        )
                )

                // Auto-play trailer preview badge + mute/pause controls
                if (page == settledPage && resolveHeroPreviewUrl(movie) != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 64.dp, end = 14.dp)
                            .clip(CircleShape)
                            .background(VoidObsidian.copy(alpha = 0.62f)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(start = 12.dp, end = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (showLiveVideo) CinemaCrimson else MarqueeGold)
                            )
                            Text(
                                text = strings.previewBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                        IconButton(
                            onClick = { isUserPaused = !isUserPaused },
                            modifier = Modifier.testTag("hero_preview_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isUserPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = if (isUserPaused) strings.playPreview else strings.pausePreview,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier.testTag("hero_preview_mute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) strings.unmutePreview else strings.mutePreview,
                                tint = if (isMuted) Color.White else MarqueeGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetadataBadge(
                            text = if (movie.parsedType == ContentType.SERIES) "SERIES" else "FEATURE",
                            backgroundColor = CinemaCrimson,
                            textColor = Color.White
                        )
                        MetadataBadge(
                            text = movie.genre.uppercase(Locale.US),
                            backgroundColor = VoidObsidian.copy(alpha = 0.75f),
                            textColor = Color.White
                        )
                        MetadataBadge(
                            text = movie.language.uppercase(Locale.US),
                            backgroundColor = VoidObsidian.copy(alpha = 0.75f),
                            textColor = Color.White
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(VoidObsidian.copy(alpha = 0.75f))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = MarqueeGold,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f", movie.rating),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MarqueeGold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = movie.title,
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = movie.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onWatchNow(movie) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CinemaCrimson,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 48.dp)
                                .testTag("hero_watch_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.watchNow,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        OutlinedButton(
                            onClick = { onToggleWatchlist(movie) },
                            border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = VoidObsidian.copy(alpha = 0.65f),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("hero_watchlist_button")
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Default.Check else Icons.Default.Add,
                                contentDescription = null,
                                tint = if (isSaved) EmeraldSuccess else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isSaved) strings.saved else strings.watchlist,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }

                        IconButton(
                            onClick = { onDetails(movie) },
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(VoidObsidian.copy(alpha = 0.65f))
                                .testTag("hero_info_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Movie details",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Animated page indicator dots
        if (featured.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(featured.size) { idx ->
                    val selected = pagerState.currentPage == idx
                    val dotColor by animateColorAsState(
                        if (selected) CinemaCrimson else Color.White.copy(alpha = 0.35f),
                        label = "dotColor"
                    )
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(if (selected) 22.dp else 8.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(dotColor)
                    )
                }
            }
        }
    }
}
