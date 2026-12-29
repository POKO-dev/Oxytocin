/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.common

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import chromahub.rhythm.app.R
import chromahub.rhythm.app.infrastructure.audio.rememberBpmGlowPulse
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.data.model.Artist
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.infinity.InfinityAmbientHeaderGlow
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurface
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurfaceVariant
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalHostOverlayOccluded
import chromahub.rhythm.app.shared.presentation.infinity.LocalInfinityHazeState
import chromahub.rhythm.app.shared.presentation.infinity.LocalInfinityHazeWindow
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinFloatingTopHeader
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderBarHeight
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderHorizontalPad
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderIconButton
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderIconSize
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinTopProgressiveBlurOverlay
import chromahub.rhythm.app.shared.presentation.infinity.hdrGradientStops
import chromahub.rhythm.app.shared.presentation.infinity.hdrTransparent
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinPillPhysics
import chromahub.rhythm.app.shared.presentation.infinity.rememberLivingAmbientPalette
import chromahub.rhythm.app.shared.presentation.viewmodel.rememberMusicViewModel
import chromahub.rhythm.app.ui.theme.RhythmTheme
import chromahub.rhythm.app.util.ImageUtils
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollapsibleHeaderScreen(
    title: String,
    showBackButton: Boolean = false,
    onBackClick: () -> Unit = {},
    actions: @Composable () -> Unit = {},
    headerActions: List<HeaderAction> = emptyList(),
    filterDropdown: @Composable () -> Unit = {},
    headerContent: (@Composable () -> Unit)? = null,
    headerContentSpacing: Dp = 8.dp,
    scrollBehaviorKey: String? = null,
    showAppIcon: Boolean = false,
    iconVisibilityMode: Int = 0,
    headerDisplayMode: Int = 1,
    alwaysCollapsed: Boolean = false,
    containerColor: Color = Color.Transparent,
    settingsBackdrop: Boolean = false,
    backdropPulseBoost: Float = 0f,
    content: @Composable (Modifier) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val appSettings = remember(context) { AppSettings.getInstance(context) }
    val progressiveScrollBlur by appSettings.progressiveScrollBlur.collectAsState()
    val palette = InfinityTokens.palette()
    val statusBarsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val headerTopPx = with(density) { (statusBarsTop + OxytocinHeaderBarHeight).toPx() }
    val spacingPx = with(density) { if (headerContent != null) headerContentSpacing.toPx() else 0f }

    var extraHeaderPx by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(headerContent == null) {
        if (headerContent == null) extraHeaderPx = 0f
    }
    var collapseOffsetPx by remember { mutableFloatStateOf(0f) }
    var innerScrollPx by remember { mutableFloatStateOf(0f) }
    var childCantScroll by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var snapBackJob by remember { mutableStateOf<Job?>(null) }

    val maxCollapsePx = (headerTopPx + spacingPx + extraHeaderPx).coerceAtLeast(headerTopPx)

    val nestedScrollConnection = remember(maxCollapsePx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                childCantScroll = false
                if (available.y < 0f && collapseOffsetPx > -maxCollapsePx) {
                    snapBackJob?.cancel()
                    val next = (collapseOffsetPx + available.y).coerceIn(-maxCollapsePx, 0f)
                    val consumed = next - collapseOffsetPx
                    collapseOffsetPx = next
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (consumed.y < 0f) {
                    innerScrollPx += -consumed.y
                } else if (consumed.y > 0f) {
                    innerScrollPx = (innerScrollPx - consumed.y).coerceAtLeast(0f)
                }
                if (available.y < -0.5f && consumed.y == 0f && innerScrollPx <= 1f) {
                    childCantScroll = true
                }
                if (available.y > 0f && collapseOffsetPx < 0f) {
                    snapBackJob?.cancel()
                    innerScrollPx = 0f
                    val next = (collapseOffsetPx + available.y).coerceIn(-maxCollapsePx, 0f)
                    val used = next - collapseOffsetPx
                    collapseOffsetPx = next
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (collapseOffsetPx < -0.5f && (available.y > 0f || childCantScroll)) {
                    snapBackJob?.cancel()
                    val start = collapseOffsetPx
                    snapBackJob = scope.launch {
                        animate(
                            initialValue = start,
                            targetValue = 0f,
                            animationSpec = InfinityMotion.settleSpring(),
                        ) { value, _ ->
                            collapseOffsetPx = value
                        }
                    }
                }
                return Velocity.Zero
            }
        }
    }

    val showContent = true
    val contentAlpha = 1f
    val contentOffset = 0f

    val isScrolled by remember {
        derivedStateOf {
            collapseOffsetPx < -2f || innerScrollPx > 2f
        }
    }
    var scrollHazeActive by remember { mutableStateOf(false) }
    LaunchedEffect(progressiveScrollBlur, isScrolled) {
        if (!progressiveScrollBlur) {
            scrollHazeActive = false
        } else if (isScrolled) {
            scrollHazeActive = true
        } else {
            delay(220L)
            scrollHazeActive = false
        }
    }

    val scrollHazeState = rememberHazeState()
    val backdropHazeState = rememberHazeState()
    val inheritedHazeState = LocalInfinityHazeState.current
    val inheritedHazeWindow = LocalInfinityHazeWindow.current
    val currentWindow = LocalView.current.rootView
    val resolvedBg = when {
        containerColor != Color.Transparent -> containerColor
        settingsBackdrop -> palette.background
        else -> Color.Transparent
    }

    val shouldShowIcon = showAppIcon && (headerDisplayMode == 0 || headerDisplayMode == 2)
    val shouldShowTitle = headerDisplayMode != 0 || iconVisibilityMode != 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (progressiveScrollBlur) Modifier.hazeSource(state = scrollHazeState) else Modifier)
        ) {
            if (settingsBackdrop) {
                val musicViewModel = rememberMusicViewModel()
                val currentSong by musicViewModel.currentSong.collectAsState()
                val isPlaying by musicViewModel.isPlaying.collectAsState()
                val occluded = LocalHostOverlayOccluded.current
                val pulseState = rememberBpmGlowPulse(isPlaying = isPlaying, active = !occluded)
                val ambient = rememberLivingAmbientPalette(currentSong?.artworkUri)
                Box(
                    Modifier
                        .matchParentSize()
                        .hazeSource(state = backdropHazeState)
                        .background(resolvedBg)
                ) {
                    InfinityAmbientHeaderGlow(
                        modifier = Modifier.fillMaxWidth(),
                        leftColor = if (currentSong?.artworkUri != null) ambient.seamLeft else null,
                        rightColor = if (currentSong?.artworkUri != null) ambient.accent else null,
                        depth = 320.dp,
                        pulse = { (pulseState.value * (1f - backdropPulseBoost) + backdropPulseBoost).coerceIn(0f, 1f) },
                    )
                }
            } else if (resolvedBg != Color.Transparent) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(resolvedBg)
                )
            }

            CompositionLocalProvider(
                LocalInfinityHazeState provides if (settingsBackdrop) backdropHazeState else inheritedHazeState,
                LocalInfinityHazeWindow provides if (settingsBackdrop) currentWindow else inheritedHazeWindow,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layout { measurable, constraints ->
                            val topInsetPx = (headerTopPx + spacingPx + extraHeaderPx + collapseOffsetPx)
                                .roundToInt()
                                .coerceIn(0, constraints.maxHeight)
                            val placeable = measurable.measure(constraints)
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.placeRelative(0, topInsetPx)
                            }
                        }
                        .graphicsLayer {
                            alpha = contentAlpha
                            translationY = contentOffset
                        }
                ) {
                    content(Modifier.fillMaxSize())
                }

                if (headerContent != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .onSizeChanged { extraHeaderPx = it.height.toFloat() }
                            .offset {
                                IntOffset(0, (headerTopPx + spacingPx + collapseOffsetPx).roundToInt())
                            }
                            .graphicsLayer {
                                val range = (extraHeaderPx + spacingPx).coerceAtLeast(1f)
                                alpha = (1f + collapseOffsetPx / range).coerceIn(0f, 1f)
                            }
                    ) {
                        headerContent()
                    }
                }
            }
        }

        val blurStrength = {
            ((-collapseOffsetPx) / headerTopPx.coerceAtLeast(1f))
                .coerceAtLeast(innerScrollPx / 80f)
                .coerceIn(0f, 1f)
        }
        OxytocinTopProgressiveBlurOverlay(
            hazeState = scrollHazeState,
            visible = isScrolled,
            progressiveEnabled = progressiveScrollBlur,
            strength = blurStrength,
        )

        OxytocinFloatingTopHeader(
            title = if (shouldShowTitle) title else "",
            showBackButton = showBackButton,
            onBackClick = onBackClick,
            hazeState = if (scrollHazeActive) scrollHazeState else if (settingsBackdrop) backdropHazeState else null,
            showTitle = shouldShowTitle,
            leadingContent = if (shouldShowIcon) {
                {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = stringResource(R.string.collapsibleheader_app_icon),
                        modifier = Modifier.size(32.dp)
                    )
                }
            } else null,
            actions = {
                filterDropdown()
                HeaderActionGroup(headerActions)
                actions()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistCollapsibleHeaderScreen(
    title: String,
    artist: Artist?,
    artworkUri: String?,
    artistName: String,
    artistSongsCount: Int,
    artistAlbumsCount: Int,
    showBackButton: Boolean = false,
    onBackClick: () -> Unit = {},
    actions: @Composable () -> Unit = {},
    headerActions: List<HeaderAction> = emptyList(),
    filterDropdown: @Composable () -> Unit = {},
    scrollBehaviorKey: String? = null,
    showAppIcon: Boolean = false,
    iconVisibilityMode: Int = 0,
    headerDisplayMode: Int = 1,
    alwaysCollapsed: Boolean = false,
    containerColor: Color = Color.Transparent,
    content: @Composable (Modifier) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val appSettings = remember(context) { AppSettings.getInstance(context) }
    val progressiveScrollBlur by appSettings.progressiveScrollBlur.collectAsState()
    val palette = InfinityTokens.palette()
    val statusBarsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val heroHeightDp = 340.dp
    val headerTopPx = with(density) { (statusBarsTop + OxytocinHeaderBarHeight).toPx() }
    val heroCollapsePx = with(density) { (heroHeightDp - OxytocinHeaderBarHeight - statusBarsTop).toPx().coerceAtLeast(1f) }

    var collapseOffsetPx by remember { mutableFloatStateOf(0f) }
    var innerScrollPx by remember { mutableFloatStateOf(0f) }
    val nestedScrollConnection = remember(heroCollapsePx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && collapseOffsetPx > -heroCollapsePx) {
                    val next = (collapseOffsetPx + available.y).coerceIn(-heroCollapsePx, 0f)
                    val consumed = next - collapseOffsetPx
                    collapseOffsetPx = next
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (consumed.y < 0f) innerScrollPx += -consumed.y
                else if (consumed.y > 0f) innerScrollPx = (innerScrollPx - consumed.y).coerceAtLeast(0f)
                if (available.y > 0f && collapseOffsetPx < 0f) {
                    innerScrollPx = 0f
                    val next = (collapseOffsetPx + available.y).coerceIn(-heroCollapsePx, 0f)
                    val used = next - collapseOffsetPx
                    collapseOffsetPx = next
                    return Offset(0f, used)
                }
                return Offset.Zero
            }
        }
    }

    val collapsedFraction by remember {
        derivedStateOf { (-collapseOffsetPx / heroCollapsePx).coerceIn(0f, 1f) }
    }
    var scrollHazeActive by remember { mutableStateOf(false) }
    LaunchedEffect(progressiveScrollBlur, collapsedFraction) {
        if (!progressiveScrollBlur) scrollHazeActive = false
        else if (collapsedFraction > 0.04f || innerScrollPx > 2f) scrollHazeActive = true
        else {
            delay(220L)
            scrollHazeActive = false
        }
    }
    val scrollHazeState = rememberHazeState()

    val showContent = true
    val contentAlpha = 1f
    val contentOffset = 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (progressiveScrollBlur) Modifier.hazeSource(state = scrollHazeState) else Modifier)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeightDp)
                    .graphicsLayer {
                        alpha = (1f - collapsedFraction * 1.15f).coerceIn(0f, 1f)
                        translationY = collapseOffsetPx * 0.35f
                    }
            ) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context)
                        .apply(
                            ImageUtils.buildImageRequest(
                                artworkUri,
                                artistName,
                                context.cacheDir,
                                M3PlaceholderType.ARTIST
                            )
                        )
                        .build(),
                    contentDescription = stringResource(R.string.artist_artwork_description, artistName),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.background.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            InfinitySpinner(
                                modifier = Modifier.size(28.dp),
                                color = palette.foreground,
                                trackColor = palette.fillBar,
                                strokeWidth = 2.5.dp
                            )
                        }
                    }
                )

                val bg = palette.background
                val clearBg = bg.hdrTransparent()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = hdrGradientStops(
                                    0f to clearBg,
                                    0.42f to bg.copy(alpha = 0.38f),
                                    0.78f to bg.copy(alpha = 0.80f),
                                    1f to bg,
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = OxytocinHeaderHorizontalPad, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = artistName,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.foreground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InfinitySurface(
                            variant = InfinitySurfaceVariant.PILL,
                            shape = CircleShape,
                            customTint = palette.fillControl,
                            borderWidth = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = RhythmIcons.Album,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = palette.foreground.copy(alpha = 0.88f)
                                )
                                Text(
                                    text = "$artistAlbumsCount albums",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.foreground,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        InfinitySurface(
                            variant = InfinitySurfaceVariant.PILL,
                            shape = CircleShape,
                            customTint = palette.fillControl,
                            borderWidth = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = RhythmIcons.Music.Song,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = palette.foreground.copy(alpha = 0.88f)
                                )
                                Text(
                                    text = "$artistSongsCount songs",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.foreground,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layout { measurable, constraints ->
                        val topInsetPx = (headerTopPx + (heroCollapsePx + collapseOffsetPx))
                            .roundToInt()
                            .coerceIn(0, constraints.maxHeight)
                        val placeable = measurable.measure(constraints)
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.placeRelative(0, topInsetPx)
                        }
                    }
                    .graphicsLayer {
                        alpha = contentAlpha
                        translationY = contentOffset
                    }
            ) {
                content(Modifier.fillMaxSize())
            }
        }

        OxytocinTopProgressiveBlurOverlay(
            hazeState = scrollHazeState,
            visible = collapsedFraction > 0.04f || innerScrollPx > 2f,
            progressiveEnabled = progressiveScrollBlur,
            strength = { collapsedFraction.coerceIn(0f, 1f) },
        )

        OxytocinFloatingTopHeader(
            title = title,
            showBackButton = showBackButton,
            onBackClick = onBackClick,
            hazeState = if (scrollHazeActive) scrollHazeState else null,
            titleAlpha = { ((collapsedFraction - 0.55f) / 0.35f).coerceIn(0f, 1f) },
            actions = {
                filterDropdown()
                HeaderActionGroup(headerActions)
                actions()
            },
        )
    }
}

@Composable
fun FixedHeaderScreen(
    title: String,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = false,
    onBackClick: () -> Unit = {},
    actions: @Composable () -> Unit = {},
    headerActions: List<HeaderAction> = emptyList(),
    containerColor: Color = Color.Transparent,
    backButtonContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    backButtonContentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable (Modifier) -> Unit
) {
    val statusBarsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val palette = InfinityTokens.palette()
    val resolvedBg = if (containerColor != Color.Transparent) containerColor else palette.background
    val contentAlpha = 1f
    val contentOffset = 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(resolvedBg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = statusBarsTop + OxytocinHeaderBarHeight)
                .graphicsLayer {
                    alpha = contentAlpha
                    translationY = contentOffset
                }
        ) {
            content(Modifier.fillMaxSize())
        }
        OxytocinFloatingTopHeader(
            title = title,
            showBackButton = showBackButton,
            onBackClick = onBackClick,
            actions = {
                HeaderActionGroup(headerActions)
                actions()
            },
        )
    }
}

data class HeaderAction(
    val onClick: () -> Unit,
    val contentDescription: String? = null,
    val icon: MaterialSymbolIcon? = null,
    val text: String? = null,
    val enabled: Boolean = true,
    val content: (@Composable () -> Unit)? = null
)

@Composable
fun HeaderActionGroup(
    actions: List<HeaderAction>,
    modifier: Modifier = Modifier,
    size: RhythmButtonSize = RhythmButtonSize.Small,
    containerColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified
) {
    if (actions.isEmpty()) return
    val palette = InfinityTokens.palette()
    val resolvedContainer = if (containerColor != Color.Unspecified) containerColor else palette.fillBar
    val resolvedContent = if (contentColor != Color.Unspecified) contentColor else palette.foreground

    if (actions.size == 1) {
        val action = actions[0]
        if (action.text.isNullOrBlank() && action.content == null && action.icon != null) {
            OxytocinHeaderIconButton(
                icon = action.icon,
                contentDescription = action.contentDescription,
                onClick = action.onClick,
                enabled = action.enabled,
                customTint = resolvedContainer,
                tint = resolvedContent,
                size = OxytocinHeaderIconSize,
                modifier = modifier,
            )
            return
        }
    }

    InfinitySurface(
        variant = InfinitySurfaceVariant.PILL,
        shape = CircleShape,
        customTint = resolvedContainer,
        borderWidth = 0.dp,
        modifier = modifier.height(OxytocinHeaderIconSize),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            actions.forEach { action ->
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .height(OxytocinHeaderIconSize - 4.dp)
                        .oxytocinPillPhysics(
                            interactionSource = interaction,
                            shape = CircleShape,
                            enabled = action.enabled,
                            pressedScale = 0.94f,
                        )
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            enabled = action.enabled,
                            onClick = action.onClick,
                        )
                        .padding(horizontal = if (action.text.isNullOrBlank()) 8.dp else 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (action.content != null) {
                        action.content.invoke()
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            action.icon?.let {
                                Icon(
                                    imageVector = it,
                                    contentDescription = action.contentDescription,
                                    tint = resolvedContent.copy(alpha = if (action.enabled) 1f else 0.45f),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            if (!action.text.isNullOrBlank()) {
                                Text(
                                    text = action.text,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = resolvedContent.copy(alpha = if (action.enabled) 1f else 0.45f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun CollapsibleHeaderScreenPreview() {
    RhythmTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            CollapsibleHeaderScreen(
                title = stringResource(R.string.settings_backup_settings),
                showBackButton = true,
                onBackClick = { }
            ) { modifier ->
                LazyColumn(
                    modifier = modifier.padding(horizontal = 16.dp)
                ) {
                    items(50) { index ->
                        Text(text = "Item $index", modifier = Modifier.padding(vertical = 8.dp))
                    }
                }
            }
        }
    }
}
