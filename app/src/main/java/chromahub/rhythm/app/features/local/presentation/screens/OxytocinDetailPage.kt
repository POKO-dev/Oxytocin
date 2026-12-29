/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.features.local.presentation.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.data.model.Song
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.components.player.PlayingEqIcon
import chromahub.rhythm.app.shared.presentation.components.player.formatDuration
import chromahub.rhythm.app.shared.presentation.infinity.InfinityAmbientHeaderGlow
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurface
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurfaceVariant
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalAlbumArtworkTransition
import chromahub.rhythm.app.shared.presentation.infinity.LocalInfinityHazeState
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinFloatingTopHeader
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinFrostedPopover
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderBarHeight
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderIconButton
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinTopProgressiveBlurOverlay
import chromahub.rhythm.app.shared.presentation.infinity.hdrGradientStops
import chromahub.rhythm.app.shared.presentation.infinity.hdrTransparent
import chromahub.rhythm.app.shared.presentation.infinity.infinityPress
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinPillPhysics
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinTabTitleMotion
import chromahub.rhythm.app.shared.presentation.infinity.rememberLivingAmbientPalette
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import chromahub.rhythm.app.util.M3ImageUtils
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay

/**
 * Standalone Oxytocin showcase layout for phone Album and Artist pages.
 * Shares Oxytocin's frosted card + hairline row aesthetic with Library Songs
 * while presenting an elevated centered floating artwork hero and living HDR glow.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OxytocinDetailPage(
    title: String,
    subtitle: String,
    bottomPadding: Dp,
    onBack: () -> Unit,
    artwork: @Composable BoxScope.() -> Unit,
    artworkUri: Uri? = null,
    isCircularArtwork: Boolean = false,
    hasAnimatedArtwork: Boolean = false,
    subtitleArtists: List<String> = emptyList(),
    onArtistChipClick: ((String) -> Unit)? = null,
    onEditArtwork: (() -> Unit)? = null,
    onSubtitleClick: (() -> Unit)? = null,
    sortContent: @Composable ((() -> Unit) -> Unit)? = null,
    transitionKey: String? = null,
    content: LazyListScope.() -> Unit,
) {
    val context = LocalContext.current
    val appSettings = remember(context) { AppSettings.getInstance(context) }
    val progressiveScrollBlur by appSettings.progressiveScrollBlur.collectAsState()
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val statusBarsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val pageHaze = rememberHazeState()
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val artworkTransition = LocalAlbumArtworkTransition.current
    val ambient = rememberLivingAmbientPalette(artworkUri)

    val collapsedThresholdPx = with(density) { (if (isCircularArtwork) 235.dp else 265.dp).roundToPx() }
    val isScrolled by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 6
        }
    }
    var sortOpen by remember { mutableStateOf(false) }
    var sortAnchor by remember { mutableStateOf<Rect?>(null) }

    // Avoid capturing a TextureView video surface in Haze while the animated hero is visible.
    val safeToCaptureScrollHaze by remember(hasAnimatedArtwork, listState, collapsedThresholdPx) {
        derivedStateOf {
            if (!hasAnimatedArtwork) isScrolled
            else listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > collapsedThresholdPx
        }
    }
    var pageHazeActive by remember { mutableStateOf(false) }
    LaunchedEffect(progressiveScrollBlur, safeToCaptureScrollHaze, sortOpen) {
        val needed = sortOpen || (progressiveScrollBlur && safeToCaptureScrollHaze)
        if (needed) {
            pageHazeActive = true
        } else {
            delay(220L)
            pageHazeActive = false
        }
    }

    val heroArtSize = if (isCircularArtwork) 188.dp else 216.dp
    val heroArtShape: Shape = if (isCircularArtwork) CircleShape else RoundedCornerShape(24.dp)
    val rimColor = remember(palette.isDark, hdr.uiHdrActive, ambient.accent) {
        val base = if (palette.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.55f)
        if (hdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.SPECULAR_SHEEN, hdr) else base
    }
    val haloColor = remember(ambient.accent, palette.isDark, hdr.uiHdrActive) {
        val base = ambient.accent.copy(alpha = if (palette.isDark) 0.28f else 0.18f)
        if (hdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.UI_GLOW, hdr) else base
    }

    Box(Modifier.fillMaxSize().background(palette.background)) {
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (!hasAnimatedArtwork || pageHazeActive) Modifier.hazeSource(pageHaze) else Modifier
                )
        ) {
            InfinityAmbientHeaderGlow(
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                leftColor = if (artworkUri != null) ambient.seamLeft else null,
                rightColor = if (artworkUri != null) ambient.accent else null,
                depth = 420.dp,
                peakAlpha = if (artworkUri != null) 0.28f else 0.14f,
            )

            CompositionLocalProvider(LocalInfinityHazeState provides null) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = statusBarsTop + OxytocinHeaderBarHeight + 8.dp,
                        bottom = bottomPadding,
                    ),
                ) {
                    item(key = "detail_hero") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier.size(heroArtSize + 36.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                // Subtle ambient radial halo behind floating hero cover
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(
                                            Brush.radialGradient(
                                                colorStops = hdrGradientStops(
                                                    0f to haloColor,
                                                    0.55f to haloColor.copy(alpha = haloColor.alpha * 0.36f),
                                                    1f to haloColor.hdrTransparent(),
                                                )
                                            )
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .size(heroArtSize)
                                        .shadow(
                                            elevation = if (palette.isDark) 20.dp else 14.dp,
                                            shape = heroArtShape,
                                            ambientColor = Color.Black.copy(alpha = 0.45f),
                                            spotColor = ambient.accent.copy(alpha = if (palette.isDark) 0.32f else 0.20f),
                                        )
                                        .clip(heroArtShape)
                                        .background(palette.fillCard)
                                        .onGloballyPositioned { coords ->
                                            if (!transitionKey.isNullOrBlank()) {
                                                artworkTransition?.registerTarget(transitionKey, coords.boundsInRoot())
                                            }
                                        },
                                ) {
                                    artwork()
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .border(width = 1.dp, color = rimColor, shape = heroArtShape)
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            Text(
                                text = title,
                                modifier = Modifier.oxytocinTabTitleMotion(),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp,
                                ),
                                color = palette.foreground,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )

                            if (subtitleArtists.size > 1 && onArtistChipClick != null) {
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    subtitleArtists.forEach { artistName ->
                                        val chipSrc = remember { MutableInteractionSource() }
                                        InfinitySurface(
                                            variant = InfinitySurfaceVariant.PILL,
                                            shape = CircleShape,
                                            customTint = palette.fillCard,
                                            borderWidth = 0.dp,
                                            modifier = Modifier
                                                .oxytocinPillPhysics(
                                                    interactionSource = chipSrc,
                                                    shape = CircleShape,
                                                    pressedScale = 0.94f,
                                                )
                                                .clickable(
                                                    interactionSource = chipSrc,
                                                    indication = null,
                                                    onClick = { onArtistChipClick(artistName) },
                                                ),
                                        ) {
                                            Text(
                                                text = artistName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.foreground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            if (subtitle.isNotBlank()) {
                                Spacer(Modifier.height(if (subtitleArtists.size > 1 && onArtistChipClick != null) 7.dp else 5.dp))
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.mutedForeground,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = if (onSubtitleClick != null && subtitleArtists.size <= 1) {
                                        Modifier
                                            .clip(CircleShape)
                                            .clickable(onClick = onSubtitleClick)
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    } else Modifier,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                    content()
                }
            }
        }

        OxytocinTopProgressiveBlurOverlay(
            hazeState = pageHaze,
            visible = isScrolled,
            progressiveEnabled = progressiveScrollBlur && (!hasAnimatedArtwork || safeToCaptureScrollHaze),
            strength = {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 90f).coerceIn(0f, 1f)
            },
        )

        OxytocinFloatingTopHeader(
            title = title,
            showBackButton = true,
            onBackClick = onBack,
            hazeState = if (pageHazeActive) pageHaze else null,
            titleAlpha = {
                if (listState.firstVisibleItemIndex > 0) 1f
                else ((listState.firstVisibleItemScrollOffset - collapsedThresholdPx * 0.72f) /
                    (collapsedThresholdPx * 0.28f).coerceAtLeast(1f)).coerceIn(0f, 1f)
            },
            actions = {
                if (onEditArtwork != null) {
                    OxytocinHeaderIconButton(
                        icon = RhythmIcons.Edit,
                        contentDescription = "Change artwork",
                        hazeState = if (pageHazeActive) pageHaze else null,
                        onClick = onEditArtwork,
                    )
                }
                if (sortContent != null) {
                    OxytocinHeaderIconButton(
                        icon = RhythmIcons.Sort,
                        contentDescription = "Sort",
                        hazeState = if (pageHazeActive) pageHaze else null,
                        active = sortOpen,
                        modifier = Modifier.onGloballyPositioned { sortAnchor = it.boundsInWindow() },
                        onClick = { sortOpen = !sortOpen },
                    )
                }
            },
        )

        OxytocinFrostedPopover(
            visible = sortOpen && sortContent != null,
            hazeState = pageHaze,
            anchor = sortAnchor,
            onDismiss = { sortOpen = false },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = OxytocinHeaderBarHeight + 6.dp, end = 16.dp),
        ) {
            sortContent?.invoke { sortOpen = false }
        }
    }
}

/**
 * Virtualized tracklist row that visually joins into a continuous frosted rounded card
 * matching Library's Songs card aesthetic while preserving full LazyColumn recycling.
 */
@Composable
internal fun OxytocinDetailSongRow(
    song: Song,
    subtitle: String,
    isCurrent: Boolean,
    isPlaying: Boolean,
    useHoursFormat: Boolean,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)?,
    index: Int = -1,
    totalCount: Int = 0,
    trackNumber: Int? = null,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val interaction = remember { MutableInteractionSource() }
    val inCard = index >= 0 && totalCount > 0
    val cardShape = remember(index, totalCount) {
        when {
            !inCard -> RoundedCornerShape(14.dp)
            totalCount == 1 -> RoundedCornerShape(26.dp)
            index == 0 -> RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
            index == totalCount - 1 -> RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 26.dp, bottomEnd = 26.dp)
            else -> RoundedCornerShape(0.dp)
        }
    }
    val cardBg = if (inCard) palette.fillCard else Color.Transparent
    val activeBg = if (isCurrent) {
        val base = palette.accent.copy(alpha = if (palette.isDark) 0.16f else 0.11f)
        if (hdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr) else base
    } else Color.Transparent
    val titleColor = if (isCurrent) {
        if (hdr.uiHdrActive) palette.primary.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
        else palette.primary
    } else palette.foreground

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(cardShape)
            .background(cardBg),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (inCard) 8.dp else 0.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(activeBg)
                    .infinityPress(interactionSource = interaction, pressedScale = 0.99f)
                    .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                    .padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (trackNumber != null && trackNumber > 0) {
                    Text(
                        text = trackNumber.toString().padStart(2, '0'),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (isCurrent) titleColor else palette.mutedForeground.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(24.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))) {
                    M3ImageUtils.TrackImage(
                        imageUrl = song.artworkUri,
                        trackName = song.title,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxSize(),
                        applyExpressiveShape = false,
                    )
                    if (isCurrent && isPlaying) {
                        Box(
                            Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.38f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            PlayingEqIcon(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                isPlaying = true,
                                bars = 3,
                            )
                        }
                    }
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = titleColor,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (song.duration > 0) {
                    Text(
                        text = formatDuration(song.duration, useHoursFormat),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.mutedForeground,
                        modifier = Modifier.padding(end = 2.dp),
                    )
                }
                if (onMoreClick != null) {
                    val moreInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(interactionSource = moreInteraction, indication = null, onClick = onMoreClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = RhythmIcons.More,
                            contentDescription = "More options",
                            tint = palette.mutedForeground,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
            if (inCard && index < totalCount - 1) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (trackNumber != null && trackNumber > 0) 96.dp else 72.dp, end = 16.dp)
                        .height(0.5.dp)
                        .background(palette.foreground.copy(alpha = if (palette.isDark) 0.06f else 0.07f)),
                )
            }
        }
    }
}
