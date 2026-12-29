/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import chromahub.rhythm.app.R
import chromahub.rhythm.app.features.local.presentation.navigation.Screen
import chromahub.rhythm.app.features.local.presentation.viewmodel.MusicViewModel
import chromahub.rhythm.app.infrastructure.audio.rememberBpmGlowPulse
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.data.model.Artist
import chromahub.rhythm.app.shared.data.model.Song
import chromahub.rhythm.app.shared.data.repository.PlaybackStatsRepository
import chromahub.rhythm.app.shared.data.repository.ReRhythm
import chromahub.rhythm.app.shared.data.repository.ReRhythmMath
import chromahub.rhythm.app.shared.data.repository.StatsTimeRange
import chromahub.rhythm.app.shared.presentation.components.bottomsheets.DuplicateTracksSheet
import chromahub.rhythm.app.shared.presentation.components.common.InfinitySpinner
import chromahub.rhythm.app.shared.presentation.components.common.horizontalEdgeBlend
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.infinity.InfinityAmbientHeaderGlow
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonSize
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonTone
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.InfinityPillButton
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySegmentItem
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySegmentedRail
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySubSegmentedRail
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurface
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurfaceVariant
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalHostOverlayOccluded
import chromahub.rhythm.app.shared.presentation.infinity.LocalInfinityHazeState
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinCatEmptyBadge
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinCatMood
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinFloatingTopHeader
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderBarHeight
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinTopProgressiveBlurOverlay
import chromahub.rhythm.app.shared.presentation.infinity.hdrGradientStops
import chromahub.rhythm.app.shared.presentation.infinity.infinityPress
import chromahub.rhythm.app.shared.presentation.infinity.rememberLivingAmbientPalette
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.viewmodel.rememberMusicViewModel
import chromahub.rhythm.app.ui.LocalMiniPlayerPadding
import chromahub.rhythm.app.util.HapticType
import chromahub.rhythm.app.util.HapticUtils
import chromahub.rhythm.app.util.ImageUtils
import chromahub.rhythm.app.util.M3ImageUtils
import chromahub.rhythm.app.util.safeGetQuantityString
import chromahub.rhythm.app.util.windowScreenWidthDp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RhythmStatsScreen(
    navController: NavController,
    viewModel: MusicViewModel = rememberMusicViewModel()
) {
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val songs by viewModel.songs.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val occluded = LocalHostOverlayOccluded.current
    val pulseState = rememberBpmGlowPulse(isPlaying = isPlaying, active = !occluded)
    val ambient = rememberLivingAmbientPalette(currentSong?.artworkUri)
    val palette = InfinityTokens.palette()
    val ranges = StatsTimeRange.entries

    val pagerState = rememberPagerState(
        initialPage = 1, // Default to WEEK
        pageCount = { ranges.size }
    )
    val coroutineScope = rememberCoroutineScope()
    val appSettings = remember(context) { AppSettings.getInstance(context) }
    val useHoursFormat by appSettings.useHoursInTimeFormat.collectAsState()
    val progressiveScrollBlur by appSettings.progressiveScrollBlur.collectAsState()
    val statusBarsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val pageScrollOffsets = remember { mutableStateMapOf<Int, Float>() }
    val activeScrollOffset by remember(pagerState) {
        derivedStateOf { pageScrollOffsets[pagerState.currentPage] ?: 0f }
    }
    val isScrolled by remember {
        derivedStateOf { activeScrollOffset > 6f }
    }
    var statsScrollHazeActive by remember { mutableStateOf(false) }
    LaunchedEffect(progressiveScrollBlur, isScrolled) {
        if (!progressiveScrollBlur) statsScrollHazeActive = false
        else if (isScrolled) statsScrollHazeActive = true
        else {
            delay(220L)
            statsScrollHazeActive = false
        }
    }
    val statsScrollHaze = rememberHazeState()
    val backdropHaze = rememberHazeState()

    val tabNames = remember(context) {
        mapOf(
            StatsTimeRange.TODAY to context.getString(R.string.stats_today),
            StatsTimeRange.WEEK to context.getString(R.string.stats_this_week),
            StatsTimeRange.MONTH to context.getString(R.string.stats_this_month),
            StatsTimeRange.ALL_TIME to context.getString(R.string.stats_all_time),
        )
    }
    val railItems = remember(tabNames) {
        ranges.map { InfinitySegmentItem(id = it, label = tabNames[it] ?: it.displayName) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        // Layer 0: Scrollable content + persistent scroll haze source (never contains pinned rail).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (progressiveScrollBlur) Modifier.hazeSource(statsScrollHaze) else Modifier),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .hazeSource(backdropHaze)
                    .background(palette.background),
            ) {
                InfinityAmbientHeaderGlow(
                    modifier = Modifier.fillMaxWidth(),
                    leftColor = if (currentSong?.artworkUri != null) ambient.seamLeft else null,
                    rightColor = if (currentSong?.artworkUri != null) ambient.accent else null,
                    depth = 380.dp,
                    peakAlpha = if (currentSong?.artworkUri != null) 0.26f else 0.14f,
                    pulse = { pulseState.value },
                )
            }

            CompositionLocalProvider(LocalInfinityHazeState provides backdropHaze) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1,
                ) { page ->
                    StatsPageContent(
                        range = ranges[page],
                        songs = songs,
                        artists = artists,
                        viewModel = viewModel,
                        useHoursFormat = useHoursFormat,
                        topHeaderSpace = statusBarsTop + OxytocinHeaderBarHeight + 58.dp,
                        onScrollOffsetChanged = { px -> pageScrollOffsets[page] = px },
                        onOpenReRhythm = { navController.navigate(Screen.ReRhythm.route) },
                    )
                }
            }
        }

        // Layer 1: Progressive top scroll blur strictly over scrolling content behind header & rail.
        OxytocinTopProgressiveBlurOverlay(
            hazeState = statsScrollHaze,
            visible = isScrolled,
            extraHeight = 64.dp,
            progressiveEnabled = progressiveScrollBlur,
            strength = { (activeScrollOffset / 90f).coerceIn(0f, 1f) },
        )

        // Layer 2: Floating top header.
        OxytocinFloatingTopHeader(
            title = context.getString(R.string.stats_title),
            showBackButton = true,
            onBackClick = {
                HapticUtils.performHapticFeedback(context, hapticFeedback, HapticType.HEAVY)
                navController.popBackStack()
            },
            hazeState = if (statsScrollHazeActive) statsScrollHaze else null,
        )

        // Layer 3: Pinned frosted time-range rail floating ABOVE the haze source & blur overlay (zero self-capture).
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = statusBarsTop + OxytocinHeaderBarHeight + 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            InfinitySegmentedRail(
                items = railItems,
                selected = ranges[pagerState.currentPage],
                onSelect = { range ->
                    HapticUtils.performHapticFeedback(context, hapticFeedback, HapticType.LIGHT)
                    val idx = ranges.indexOf(range).coerceAtLeast(0)
                    coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                },
                compact = true,
                fullWidth = false,
                hazeState = if (progressiveScrollBlur) statsScrollHaze else backdropHaze,
                pagerPositionProvider = {
                    pagerState.currentPage + pagerState.currentPageOffsetFraction
                },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun StatsPageContent(
    range: StatsTimeRange,
    songs: List<Song>,
    artists: List<Artist>,
    viewModel: MusicViewModel,
    useHoursFormat: Boolean,
    topHeaderSpace: androidx.compose.ui.unit.Dp,
    onScrollOffsetChanged: (Float) -> Unit,
    onOpenReRhythm: () -> Unit,
) {
    var statsSummary by remember { mutableStateOf<PlaybackStatsRepository.PlaybackStatsSummary?>(null) }
    var previousSummary by remember { mutableStateOf<PlaybackStatsRepository.PlaybackStatsSummary?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(range, songs) {
        isLoading = true
        statsSummary = viewModel.loadPlaybackStats(range)
        val now = System.currentTimeMillis()
        val prevNow = when (range) {
            StatsTimeRange.TODAY -> now - 24L * 60L * 60L * 1000L
            StatsTimeRange.WEEK -> now - 7L * 24L * 60L * 60L * 1000L
            StatsTimeRange.MONTH -> now - 30L * 24L * 60L * 60L * 1000L
            StatsTimeRange.ALL_TIME -> now
        }
        previousSummary = if (range != StatsTimeRange.ALL_TIME) {
            runCatching {
                viewModel.getPlaybackStatsRepository().loadSummary(range, songs, prevNow)
            }.getOrNull()
        } else null
        isLoading = false
    }

    val context = LocalContext.current
    val resources = LocalResources.current
    val songMap = remember(songs) { songs.associateBy { it.id } }
    val onSaveTopSongsAsPlaylist: (() -> Unit)? = remember(statsSummary, songMap, range, resources) {
        val summary = statsSummary ?: return@remember null
        val matchedSongs = summary.topSongs.mapNotNull { songMap[it.songId] }
        if (matchedSongs.isEmpty()) null
        else {
            {
                val rangeName = range.name.lowercase().replaceFirstChar { it.uppercase() }
                val playlistName = "Top Songs ($rangeName)"
                viewModel.createPlaylist(playlistName, matchedSongs)
                Toast.makeText(
                    context,
                    resources.safeGetQuantityString(
                        R.plurals.settings_saved_top_songs_playlist,
                        matchedSongs.size,
                        playlistName,
                        matchedSongs.size,
                    ),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val pageScrollState = rememberScrollState()
    LaunchedEffect(pageScrollState.value) {
        onScrollOffsetChanged(pageScrollState.value.toFloat())
    }

    var activeReRhythm by remember { mutableStateOf<ReRhythm?>(null) }
    var showDuplicatesSheet by remember { mutableStateOf(false) }

    LaunchedEffect(songs, range) {
        val today = LocalDate.now()
        activeReRhythm = if (ReRhythmMath.isReRhythmSeason(today)) {
            runCatching {
                viewModel.getPlaybackStatsRepository().loadReRhythm(today.year, songs)
            }.getOrNull()
        } else null
    }

    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val reducedMotion = LocalOxytocinReducedMotion.current
    val accentHdr = if (hdr.uiHdrActive) palette.accent.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr) else palette.accent

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = isLoading,
            transitionSpec = {
                (fadeIn(tween(200, easing = InfinityMotion.EasePhysical)) +
                    scaleIn(initialScale = 0.985f, animationSpec = tween(220, easing = InfinityMotion.EasePhysical))) togetherWith
                    (fadeOut(tween(140, easing = InfinityMotion.EaseExit)) +
                        scaleOut(targetScale = 0.985f, animationSpec = tween(150, easing = InfinityMotion.EaseExit)))
            },
            label = "stats_page_transition",
        ) { loading ->
            val blurAmt by transition.animateFloat(
                transitionSpec = { tween(200, easing = InfinityMotion.EasePhysical) },
                label = "stats_page_blur",
            ) { state -> if (state == EnterExitState.Visible) 0f else 1f }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val b = if (!reducedMotion && transition.currentState != transition.targetState) {
                            blurAmt * 3.5.dp.toPx()
                        } else 0f
                        renderEffect = if (b > 0.25f) OxytocinMotionBlurCache.isotropicDecal(b) else null
                    },
            ) {
            if (loading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topHeaderSpace),
                    contentAlignment = Alignment.Center,
                ) {
                    InfinitySpinner(
                        modifier = Modifier.size(38.dp),
                        color = accentHdr,
                        trackColor = palette.fillBar,
                        strokeWidth = 3.dp,
                    )
                }
            } else if (statsSummary == null || statsSummary!!.totalPlayCount == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topHeaderSpace, start = 20.dp, end = 20.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    EmptyStatsView()
                }
            } else {
                val stats = statsSummary!!
                val isTablet = windowScreenWidthDp() >= 600
                val bottomPad = 28.dp + LocalMiniPlayerPadding.current.calculateBottomPadding()
                if (isTablet) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(pageScrollState)
                            .padding(start = 24.dp, end = 24.dp, top = topHeaderSpace, bottom = bottomPad),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            ListeningOverviewCard(stats = stats, previousStats = previousSummary, useHoursFormat = useHoursFormat)
                            ListeningHabitsCard(stats = stats, useHoursFormat = useHoursFormat)
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            CategoryMetricsSection(
                                stats = stats,
                                artists = artists,
                                songs = songs,
                                useHoursFormat = useHoursFormat,
                                onSaveTopSongsAsPlaylist = onSaveTopSongsAsPlaylist,
                            )
                            DiscoveryToolsCard(
                                reRhythmAvailable = activeReRhythm != null,
                                onOpenReRhythm = onOpenReRhythm,
                                onOpenDuplicates = { showDuplicatesSheet = true },
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(pageScrollState)
                            .padding(start = 18.dp, end = 18.dp, top = topHeaderSpace, bottom = bottomPad),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        ListeningOverviewCard(stats = stats, previousStats = previousSummary, useHoursFormat = useHoursFormat)
                        CategoryMetricsSection(
                            stats = stats,
                            artists = artists,
                            songs = songs,
                            useHoursFormat = useHoursFormat,
                            onSaveTopSongsAsPlaylist = onSaveTopSongsAsPlaylist,
                        )
                        ListeningHabitsCard(stats = stats, useHoursFormat = useHoursFormat)
                        DiscoveryToolsCard(
                            reRhythmAvailable = activeReRhythm != null,
                            onOpenReRhythm = onOpenReRhythm,
                            onOpenDuplicates = { showDuplicatesSheet = true },
                        )
                    }
                }
            }
            }
        }
    }

    if (showDuplicatesSheet) {
        DuplicateTracksSheet(
            songs = songs,
            onPlaySong = { viewModel.playSong(it) },
            onDeleteSong = { viewModel.deleteSong(it) },
            onDismiss = { showDuplicatesSheet = false },
        )
    }
}

@Composable
private fun ListeningOverviewCard(
    stats: PlaybackStatsRepository.PlaybackStatsSummary,
    previousStats: PlaybackStatsRepository.PlaybackStatsSummary?,
    useHoursFormat: Boolean,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val timeline = stats.timeline.takeLast(3)
    val durationText = formatDurationAsMinutes(stats.totalDurationMs, useHoursFormat)

    val (comparisonText, isPositiveDelta) = remember(stats.totalDurationMs, previousStats?.totalDurationMs, stats.range, useHoursFormat) {
        val currentMs = stats.totalDurationMs
        val previousMs = previousStats?.totalDurationMs ?: 0L
        if (stats.range == StatsTimeRange.ALL_TIME || previousStats == null) {
            "All-time listening summary" to null
        } else {
            val diffMs = currentMs - previousMs
            val absDiffMs = abs(diffMs)
            val seconds = absDiffMs / 1000
            val hours = seconds / 3600
            val minutes = (seconds % 3600) / 60
            val timeStr = if (useHoursFormat && hours > 0) {
                if (minutes > 0) "${hours}h ${minutes}m" else "${hours}h"
            } else {
                val totalMinutes = seconds / 60
                if (totalMinutes > 0) "$totalMinutes min" else "< 1 min"
            }
            val period = when (stats.range) {
                StatsTimeRange.TODAY -> "yesterday"
                StatsTimeRange.WEEK -> "last week"
                StatsTimeRange.MONTH -> "last month"
                StatsTimeRange.ALL_TIME -> ""
            }
            when {
                diffMs == 0L -> "Same as $period" to null
                diffMs > 0L -> "+$timeStr vs $period" to true
                else -> "-$timeStr vs $period" to false
            }
        }
    }

    val accentHdr = remember(palette.accent, hdr.uiHdrActive) {
        if (hdr.uiHdrActive) palette.accent.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr) else palette.accent
    }
    val secondarySeg = remember(palette.accent, palette.foreground, palette.isDark, hdr.uiHdrActive) {
        val base = lerp(palette.accent, palette.foreground, 0.35f).copy(alpha = if (palette.isDark) 0.56f else 0.44f)
        if (hdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr) else base
    }
    val tertiarySeg = remember(palette.foreground, palette.isDark) {
        palette.foreground.copy(alpha = if (palette.isDark) 0.24f else 0.18f)
    }

    InfinitySurface(
        variant = InfinitySurfaceVariant.CARD,
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = durationText,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1.0).sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = palette.foreground,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
                val badgeTint = when (isPositiveDelta) {
                    true -> accentHdr.copy(alpha = 0.16f)
                    false -> palette.foreground.copy(alpha = 0.08f)
                    null -> palette.fillControl
                }
                val badgeText = when (isPositiveDelta) {
                    true -> if (hdr.uiHdrActive) palette.primary.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr) else palette.primary
                    else -> palette.mutedForeground
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(badgeTint)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = comparisonText,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = badgeText,
                        maxLines = 1,
                    )
                }
            }

            if (timeline.isNotEmpty()) {
                val segColors = listOf(accentHdr, secondarySeg, tertiarySeg)
                val maxPlays = timeline.maxOf { it.playCount }.coerceAtLeast(1)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        timeline.forEachIndexed { idx, entry ->
                            val weight = (entry.playCount.toFloat() / maxPlays).coerceIn(0.28f, 1f)
                            val c = segColors[idx % segColors.size]
                            val shape = when (idx) {
                                0 -> RoundedCornerShape(topStart = 13.dp, bottomStart = 13.dp, topEnd = 5.dp, bottomEnd = 5.dp)
                                timeline.lastIndex -> RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp, topEnd = 13.dp, bottomEnd = 13.dp)
                                else -> RoundedCornerShape(5.dp)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(weight)
                                    .fillMaxHeight()
                                    .clip(shape)
                                    .background(
                                        Brush.horizontalGradient(
                                            colorStops = hdrGradientStops(
                                                0f to c.copy(alpha = 0.78f),
                                                1f to c,
                                            ),
                                        ),
                                    ),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.stats_most_active_at, timeline.firstOrNull()?.label ?: "9:30 am"),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedForeground,
                        )
                        timeline.drop(1).forEach { entry ->
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mutedForeground,
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class CategoryDimension(val displayName: String) {
    SONG("Songs"),
    ARTIST("Artists"),
    ALBUM("Albums"),
    GENRE("Genres")
}

private data class CategoryMetricEntry(
    val label: String,
    val durationMs: Long,
    val plays: Int,
    val supporting: String,
)

@Composable
private fun CategoryMetricsSection(
    stats: PlaybackStatsRepository.PlaybackStatsSummary,
    artists: List<Artist>,
    songs: List<Song>,
    useHoursFormat: Boolean,
    onSaveTopSongsAsPlaylist: (() -> Unit)? = null,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    var selectedDimension by remember { mutableStateOf(CategoryDimension.SONG) }
    val dimItems = remember {
        CategoryDimension.entries.map { InfinitySegmentItem(id = it, label = it.displayName) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        InfinitySubSegmentedRail(
            items = dimItems,
            selected = selectedDimension,
            onSelect = { selectedDimension = it },
            fullWidth = true,
        )

        val reducedMotion = LocalOxytocinReducedMotion.current
        AnimatedContent(
            targetState = selectedDimension,
            transitionSpec = {
                (fadeIn(tween(190, easing = InfinityMotion.EasePhysical)) +
                    scaleIn(initialScale = 0.985f, animationSpec = tween(210, easing = InfinityMotion.EasePhysical))) togetherWith
                    (fadeOut(tween(130, easing = InfinityMotion.EaseExit)) +
                        scaleOut(targetScale = 0.985f, animationSpec = tween(140, easing = InfinityMotion.EaseExit)))
            },
            label = "stats_category_transition",
        ) { targetDimension ->
            val catBlur by transition.animateFloat(
                transitionSpec = { tween(190, easing = InfinityMotion.EasePhysical) },
                label = "stats_category_blur",
            ) { state -> if (state == EnterExitState.Visible) 0f else 1f }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val b = if (!reducedMotion && transition.currentState != transition.targetState) {
                            catBlur * 3.5.dp.toPx()
                        } else 0f
                        renderEffect = if (b > 0.25f) OxytocinMotionBlurCache.isotropicDecal(b) else null
                    },
            ) {
            when (targetDimension) {
                CategoryDimension.SONG -> TopSongsList(
                    stats = stats,
                    useHoursFormat = useHoursFormat,
                    onSaveAsPlaylist = onSaveTopSongsAsPlaylist,
                )
                CategoryDimension.ARTIST -> TopArtistsList(
                    stats = stats,
                    artists = artists,
                    songs = songs,
                )
                else -> {
                    val entries = when (targetDimension) {
                        CategoryDimension.ALBUM -> stats.topAlbums.map {
                            CategoryMetricEntry(it.album, it.totalDurationMs, it.playCount, "${it.uniqueSongs} tracks")
                        }
                        CategoryDimension.GENRE -> stats.topGenres.map {
                            CategoryMetricEntry(it.genre, 0L, (it.percentage * stats.totalPlayCount).toInt(), "Top Genre")
                        }
                    }.filter { it.plays > 0 || it.durationMs > 0 }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.stats_top_dimension, targetDimension.displayName),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.foreground,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        if (entries.isEmpty()) {
                            InfinitySurface(
                                variant = InfinitySurfaceVariant.CARD,
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "No data available for this category yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.mutedForeground,
                                    modifier = Modifier.padding(20.dp),
                                )
                            }
                        } else {
                            val maxVal = entries.maxOf { if (it.durationMs > 0) it.durationMs.toFloat() else it.plays.toFloat() }.coerceAtLeast(1f)
                            val accentHdr = if (hdr.uiHdrActive) palette.primary.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr) else palette.primary
                            val barTrack = if (palette.isDark) Color.White.copy(alpha = 0.10f) else Color(0xFF101218).copy(alpha = 0.08f)
                            val shown = entries.take(8)
                            InfinitySurface(
                                variant = InfinitySurfaceVariant.CARD,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                    shown.forEachIndexed { index, entry ->
                                        val isTop = index == 0
                                        val rawVal = if (entry.durationMs > 0) entry.durationMs.toFloat() else entry.plays.toFloat()
                                        val progress = (rawVal / maxVal).coerceIn(0.06f, 1f)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isTop) accentHdr else palette.fillControl),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = "${index + 1}",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isTop) palette.onPrimary else palette.foreground,
                                                )
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = entry.label,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isTop) FontWeight.Bold else FontWeight.Medium,
                                                    color = palette.foreground,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(6.dp)
                                                        .clip(CircleShape)
                                                        .background(barTrack),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth(progress)
                                                            .fillMaxHeight()
                                                            .clip(CircleShape)
                                                            .background(
                                                                Brush.horizontalGradient(
                                                                    colorStops = hdrGradientStops(
                                                                        0f to (if (isTop) accentHdr else palette.foreground.copy(alpha = 0.55f)).copy(alpha = 0.78f),
                                                                        1f to if (isTop) accentHdr else palette.foreground.copy(alpha = 0.85f),
                                                                    ),
                                                                ),
                                                            ),
                                                    )
                                                }
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                if (entry.durationMs > 0) {
                                                    Text(
                                                        text = formatDuration(entry.durationMs, useHoursFormat),
                                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isTop && hdr.uiHdrActive) palette.primary.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
                                                        else if (isTop) palette.primary
                                                        else palette.foreground,
                                                    )
                                                }
                                                Text(
                                                    text = "${entry.plays} plays",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    color = palette.mutedForeground,
                                                )
                                            }
                                        }
                                        if (index < shown.lastIndex) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 58.dp, end = 16.dp)
                                                    .height(0.5.dp)
                                                    .background(palette.foreground.copy(alpha = if (palette.isDark) 0.06f else 0.07f)),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun TopSongsList(
    stats: PlaybackStatsRepository.PlaybackStatsSummary,
    useHoursFormat: Boolean,
    onSaveAsPlaylist: (() -> Unit)? = null,
) {
    if (stats.topSongs.isEmpty()) return
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val shown = stats.topSongs.take(5)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.rhythmstatsscreen_top_songs),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.foreground,
            )
            if (onSaveAsPlaylist != null) {
                InfinityPillButton(
                    onClick = onSaveAsPlaylist,
                    size = InfinityButtonSize.SM,
                    tone = InfinityButtonTone.SURFACE,
                ) {
                    Icon(imageVector = RhythmIcons.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Text(
                        text = stringResource(R.string.settings_save_top_songs_as_playlist),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }

        InfinitySurface(
            variant = InfinitySurfaceVariant.CARD,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                shown.forEachIndexed { index, song ->
                    val isTop = index == 0
                    val titleColor = if (isTop) {
                        if (hdr.uiHdrActive) palette.primary.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
                        else palette.primary
                    } else palette.foreground
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = if (isTop) titleColor else palette.mutedForeground,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))) {
                            M3ImageUtils.TrackImage(
                                imageUrl = song.albumArtUri,
                                trackName = song.title,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxSize(),
                                applyExpressiveShape = false,
                            )
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isTop) FontWeight.Bold else FontWeight.Medium,
                                color = titleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = song.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedForeground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatDuration(song.totalDurationMs, useHoursFormat),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = if (isTop) titleColor else palette.foreground,
                            )
                            Text(
                                text = "${song.playCount} plays",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = palette.mutedForeground,
                            )
                        }
                    }
                    if (index < shown.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 94.dp, end = 16.dp)
                                .height(0.5.dp)
                                .background(palette.foreground.copy(alpha = if (palette.isDark) 0.06f else 0.07f)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopArtistsList(
    stats: PlaybackStatsRepository.PlaybackStatsSummary,
    artists: List<Artist>,
    songs: List<Song>,
) {
    if (stats.topArtists.isEmpty()) return
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val artistByName = remember(artists) { artists.associateBy { it.name.lowercase() } }
    val rimColor = remember(palette.isDark, hdr.uiHdrActive) {
        val base = if (palette.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.55f)
        if (hdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.SPECULAR_SHEEN, hdr) else base
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_top_artists),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.foreground,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        val topArtistsListState = rememberLazyListState()
        LazyRow(
            state = topArtistsListState,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalEdgeBlend(lazyListState = topArtistsListState, fadeWidth = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(horizontal = 4.dp),
        ) {
            items(stats.topArtists.take(8), key = { it.artist }) { artistStat ->
                val resolvedUri = remember(artistStat.artist, artistByName, songs) {
                    val libraryArt = artistByName[artistStat.artist.lowercase()]?.artworkUri
                        ?.takeUnless(ImageUtils::isGeneratedPlaceholderUri)
                    libraryArt ?: songs.firstOrNull { song ->
                        (song.artist.equals(artistStat.artist, ignoreCase = true) ||
                            song.artist.contains(artistStat.artist, ignoreCase = true)) &&
                            song.artworkUri != null &&
                            !ImageUtils.isGeneratedPlaceholderUri(song.artworkUri)
                    }?.artworkUri
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.width(82.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(78.dp)
                            .clip(CircleShape)
                            .background(palette.fillCard)
                            .border(1.dp, rimColor, CircleShape),
                    ) {
                        M3ImageUtils.ArtistImage(
                            imageUrl = resolvedUri,
                            artistName = artistStat.artist,
                            modifier = Modifier.fillMaxSize(),
                            applyExpressiveShape = false,
                        )
                    }
                    Text(
                        text = artistStat.artist,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.foreground,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "${artistStat.playCount} plays",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontFeatureSettings = "tnum"),
                        color = palette.mutedForeground,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ListeningHabitsCard(
    stats: PlaybackStatsRepository.PlaybackStatsSummary,
    useHoursFormat: Boolean,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.rhythmstatsscreen_listening_habits),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.foreground,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HabitMetricTile(
                icon = MaterialSymbolIcon("event_available"),
                value = "${stats.activeDays}",
                unit = "days",
                label = stringResource(R.string.stats_active_days),
                modifier = Modifier.weight(1f),
            )
            HabitMetricTile(
                icon = MaterialSymbolIcon("local_fire_department"),
                value = "${stats.longestStreakDays}",
                unit = "days",
                label = stringResource(R.string.stats_longest_streak),
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HabitMetricTile(
                icon = MaterialSymbolIcon("history"),
                value = "${stats.totalSessions}",
                unit = null,
                label = stringResource(R.string.stats_total_sessions),
                modifier = Modifier.weight(1f),
            )
            HabitMetricTile(
                icon = MaterialSymbolIcon("hourglass_empty"),
                value = formatDuration(stats.averageSessionDurationMs, useHoursFormat),
                unit = null,
                label = stringResource(R.string.stats_avg_session),
                modifier = Modifier.weight(1f),
            )
        }
        stats.peakDayOfWeek?.let { peakDay ->
            val accentHdr = if (hdr.uiHdrActive) palette.primary.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr) else palette.primary
            InfinitySurface(
                variant = InfinitySurfaceVariant.CARD,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.accent.copy(alpha = if (palette.isDark) 0.18f else 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = MaterialSymbolIcon("whatshot"),
                                contentDescription = null,
                                tint = accentHdr,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = stringResource(R.string.stats_peak_day),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = palette.foreground,
                        )
                    }
                    Text(
                        text = peakDay,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentHdr,
                    )
                }
            }
        }
    }
}

@Composable
private fun HabitMetricTile(
    icon: MaterialSymbolIcon,
    value: String,
    unit: String?,
    label: String,
    modifier: Modifier = Modifier,
) {
    val palette = InfinityTokens.palette()
    val badgeBg = palette.fillControl.copy(alpha = if (palette.isDark) 0.52f else 0.58f)
    InfinitySurface(
        variant = InfinitySurfaceVariant.CARD,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.foreground.copy(alpha = 0.90f),
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = palette.foreground,
                        maxLines = 1,
                    )
                    if (!unit.isNullOrBlank()) {
                        Text(
                            text = unit,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.mutedForeground,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DiscoveryToolsCard(
    reRhythmAvailable: Boolean,
    onOpenReRhythm: () -> Unit,
    onOpenDuplicates: () -> Unit,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    InfinitySurface(
        variant = InfinitySurfaceVariant.CARD,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (reRhythmAvailable) {
                val accentHdr = if (hdr.uiHdrActive) palette.primary.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr) else palette.primary
                DiscoveryActionRow(
                    icon = MaterialSymbolIcon("auto_stories", filled = true),
                    iconTint = accentHdr,
                    featured = true,
                    title = stringResource(R.string.stats_recap),
                    subtitle = stringResource(R.string.stats_recap_desc),
                    onClick = onOpenReRhythm,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 66.dp, end = 16.dp)
                        .height(0.5.dp)
                        .background(palette.foreground.copy(alpha = if (palette.isDark) 0.06f else 0.07f)),
                )
            }
            DiscoveryActionRow(
                icon = MaterialSymbolIcon("content_copy"),
                iconTint = palette.foreground.copy(alpha = 0.90f),
                featured = false,
                title = stringResource(R.string.stats_find_duplicates),
                subtitle = stringResource(R.string.stats_find_duplicates_desc),
                onClick = onOpenDuplicates,
            )
        }
    }
}

@Composable
private fun DiscoveryActionRow(
    icon: MaterialSymbolIcon,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    featured: Boolean = false,
) {
    val palette = InfinityTokens.palette()
    val interaction = remember { MutableInteractionSource() }
    val badgeBg = if (featured) {
        palette.accent.copy(alpha = if (palette.isDark) 0.20f else 0.14f)
    } else {
        palette.fillControl.copy(alpha = if (palette.isDark) 0.52f else 0.58f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .infinityPress(interactionSource = interaction, pressedScale = 0.99f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedForeground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = MaterialSymbolIcon("chevron_right"),
            contentDescription = null,
            tint = palette.mutedForeground,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun EmptyStatsView() {
    val palette = InfinityTokens.palette()
    InfinitySurface(
        variant = InfinitySurfaceVariant.CARD,
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OxytocinCatEmptyBadge(
                message = stringResource(R.string.rhythmstatsscreen_no_stats_available_yet),
                mood = OxytocinCatMood.SLEEP,
            )
            Text(
                text = stringResource(R.string.rhythmstatsscreen_keep_listening_to_build),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.mutedForeground,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun formatDuration(ms: Long, useHoursFormat: Boolean): String {
    val seconds = ms / 1000
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    return when {
        useHoursFormat && hours > 0 -> "${hours}h ${minutes}m"
        else -> {
            val totalMinutes = seconds / 60
            if (totalMinutes > 0) "${totalMinutes}m" else "< 1m"
        }
    }
}

private fun formatDurationAsMinutes(ms: Long, useHoursFormat: Boolean): String {
    val seconds = ms / 1000
    val totalMinutes = seconds / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (useHoursFormat && hours > 0) {
        if (minutes > 0) "${hours}h ${minutes}m" else "${hours}h"
    } else {
        val displayMin = totalMinutes.coerceAtLeast(1)
        "$displayMin min"
    }
}
