/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.features.local.presentation.screens

import chromahub.rhythm.app.shared.presentation.infinity.oxytocinTabTitleMotion
import chromahub.rhythm.app.shared.presentation.infinity.LocalAlbumArtworkTransition
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinBlurAnimatedText
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurface
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinFrostedPopover
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurfaceVariant
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalInfinityHazeState
import chromahub.rhythm.app.shared.presentation.infinity.infinityPress
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** Shared in-window layout for the phone album and artist pages. */
@Composable
internal fun OxytocinDetailPage(
    title: String,
    subtitle: String,
    bottomPadding: Dp,
    onBack: () -> Unit,
    artwork: @Composable BoxScope.() -> Unit,
    onEditArtwork: (() -> Unit)? = null,
    onSubtitleClick: (() -> Unit)? = null,
    sortContent: @Composable ((() -> Unit) -> Unit)? = null,
    transitionKey: String? = null,
    content: LazyListScope.() -> Unit,
) {
    val palette = InfinityTokens.palette()
    val heroHaze = rememberHazeState()
    val pageHaze = rememberHazeState()
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val artworkTransition = LocalAlbumArtworkTransition.current
    val collapsedThresholdPx = with(density) { 300.dp.roundToPx() }
    val showCollapsedTitle by remember(collapsedThresholdPx) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > collapsedThresholdPx
        }
    }
    var sortOpen by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(palette.background)) {
        Box(Modifier.fillMaxSize().hazeSource(pageHaze)) {
            CompositionLocalProvider(LocalInfinityHazeState provides null) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding),
            ) {
                item(key = "detail_hero") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(330.dp)
                            .onGloballyPositioned { coords ->
                                if (!transitionKey.isNullOrBlank()) {
                                    artworkTransition?.registerTarget(transitionKey, coords.boundsInRoot())
                                }
                            },
                    ) {
                        Box(Modifier.matchParentSize().hazeSource(heroHaze)) {
                            artwork()
                            val black = Color.Black
                            Box(
                                Modifier.matchParentSize().background(
                                    Brush.verticalGradient(
                                        0f to black.copy(alpha = 0.35f),
                                        0.35f to black.copy(alpha = 0f),
                                        0.70f to black.copy(alpha = 0f),
                                        1f to black.copy(alpha = 0.28f),
                                    )
                                )
                            )
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 8.dp)) {
                        Text(
                            text = title,
                            modifier = Modifier.oxytocinTabTitleMotion(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.foreground,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (subtitle.isNotBlank()) {
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.mutedForeground,
                                modifier = if (onSubtitleClick != null) Modifier.clickable(onClick = onSubtitleClick) else Modifier,
                            )
                        }
                    }
                }
                content()
            }
            }
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DetailActionIcon(RhythmIcons.Back, "Back", heroHaze, onBack)
                Box(
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showCollapsedTitle,
                        enter = fadeIn(InfinityMotion.readingTween(200)) +
                            slideInVertically(InfinityMotion.readingTween(220)) { it / 3 },
                        exit = fadeOut(InfinityMotion.fastTween()),
                    ) {
                        OxytocinBlurAnimatedText(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.foreground,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onEditArtwork != null) DetailActionIcon(RhythmIcons.Edit, "Change artwork", heroHaze, onEditArtwork)
                    if (sortContent != null) DetailActionIcon(RhythmIcons.Sort, "Sort", heroHaze) { sortOpen = true }
                }
            }
        }

        OxytocinFrostedPopover(
            visible = sortOpen && sortContent != null,
            hazeState = pageHaze,
            onDismiss = { sortOpen = false },
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 58.dp, end = 16.dp),
        ) {
            sortContent?.invoke { sortOpen = false }
        }
    }
}

@Composable
private fun DetailActionIcon(icon: MaterialSymbolIcon, description: String, hazeState: HazeState, onClick: () -> Unit) {
    val palette = InfinityTokens.palette()
    val interaction = remember { MutableInteractionSource() }
    InfinitySurface(
        modifier = Modifier.size(42.dp)
            .infinityPress(interactionSource = interaction, pressedScale = 0.92f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        variant = InfinitySurfaceVariant.PILL,
        shape = CircleShape,
        hazeState = hazeState,
        customTint = palette.fillBar,
    ) {
        Icon(imageVector = icon, contentDescription = description, tint = palette.foreground, modifier = Modifier.align(Alignment.Center).size(20.dp))
    }
}

@Composable
internal fun OxytocinDetailSongRow(
    song: chromahub.rhythm.app.shared.data.model.Song,
    subtitle: String,
    isCurrent: Boolean,
    isPlaying: Boolean,
    useHoursFormat: Boolean,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)?,
) {
    val palette = InfinityTokens.palette()
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isCurrent) palette.fillControl else Color.Transparent)
            .infinityPress(interactionSource = interaction, pressedScale = 0.99f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(start = 8.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))) {
            chromahub.rhythm.app.util.M3ImageUtils.TrackImage(
                imageUrl = song.artworkUri,
                trackName = song.title,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxSize(),
                applyExpressiveShape = false,
            )
            if (isCurrent && isPlaying) {
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.38f)), contentAlignment = Alignment.Center) {
                    chromahub.rhythm.app.shared.presentation.components.player.PlayingEqIcon(
                        modifier = Modifier.size(16.dp), color = Color.White, isPlaying = true, bars = 3,
                    )
                }
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(song.title, style = MaterialTheme.typography.bodyLarge, color = palette.foreground,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.mutedForeground,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (song.duration > 0) {
            Text(chromahub.rhythm.app.shared.presentation.components.player.formatDuration(song.duration, useHoursFormat),
                style = MaterialTheme.typography.labelSmall, color = palette.mutedForeground)
        }
        if (onMoreClick != null) {
            val moreInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape)
                    .clickable(interactionSource = moreInteraction, indication = null, onClick = onMoreClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(imageVector = RhythmIcons.More, contentDescription = "More options", tint = palette.mutedForeground, modifier = Modifier.size(20.dp))
            }
        }
    }
}
