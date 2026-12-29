/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.bottomsheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import chromahub.rhythm.app.R
import chromahub.rhythm.app.shared.data.model.Song
import chromahub.rhythm.app.shared.presentation.components.common.MarqueeText
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.infinityPress
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinGlassSheen
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinPillPhysics
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import chromahub.rhythm.app.util.HapticType
import chromahub.rhythm.app.util.HapticUtils
import chromahub.rhythm.app.util.M3ImageUtils

private data class QuickActionSpec(
    val icon: MaterialSymbolIcon,
    val label: String,
    val isPrimary: Boolean = false,
    val onClick: () -> Unit,
)

private data class ActionRowSpec(
    val icon: MaterialSymbolIcon,
    val label: String,
    val isAccent: Boolean = false,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiSelectionBottomSheet(
    selectedSongs: List<Song>,
    favoriteSongIds: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onPlayAll: () -> Unit,
    onAddToQueue: () -> Unit,
    onPlayNext: (() -> Unit)? = null,
    onAddToPlaylist: () -> Unit,
    onToggleLikeAll: ((shouldLike: Boolean) -> Unit)? = null,
    onGoToAlbum: (() -> Unit)? = null,
    onGoToArtist: (() -> Unit)? = null,
    onAddToBlacklist: (() -> Unit)? = null,
    onBatchEditTags: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val haptics = LocalHapticFeedback.current
    val hdr = LocalOxytocinHdrConfig.current
    val palette = InfinityTokens.palette()
    val scrollState = rememberScrollState()

    val allAreLiked by remember(selectedSongs, favoriteSongIds) {
        derivedStateOf {
            selectedSongs.isNotEmpty() && selectedSongs.all { favoriteSongIds.contains(it.id) }
        }
    }

    // Neutral smoked-glass tint matching Quick Actions and Signal Path sheets.
    val neutralSheetTint = if (palette.isDark) {
        Color(0xFF14161D).copy(alpha = 0.94f)
    } else {
        Color(0xFFF6F7FA).copy(alpha = 0.96f)
    }

    RhythmAdaptiveModalSheet(
        adaptiveType = SheetAdaptiveType.AUTO_DIALOG,
        scrollState = scrollState,
        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = neutralSheetTint,
        contentColor = palette.foreground,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 18.dp),
        ) {
            MultiSelectionHeader(
                selectedSongs = selectedSongs,
                edgeFadeColor = neutralSheetTint,
            )

            AdaptiveSheetScrollContainer(
                scrollState = scrollState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            ) { endPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp + endPadding, top = 6.dp, bottom = 12.dp)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val quickActions = remember(onPlayNext, onPlayAll, onAddToQueue, onAddToPlaylist, context) {
                        buildList {
                            add(
                                QuickActionSpec(
                                    icon = RhythmIcons.Play,
                                    label = context.getString(R.string.action_play_all),
                                    isPrimary = true,
                                    onClick = { onPlayAll(); onDismiss() },
                                ),
                            )
                            if (onPlayNext != null) {
                                add(
                                    QuickActionSpec(
                                        icon = RhythmIcons.SkipNext,
                                        label = context.getString(R.string.action_play_next),
                                        onClick = { onPlayNext(); onDismiss() },
                                    ),
                                )
                            }
                            add(
                                QuickActionSpec(
                                    icon = RhythmIcons.AddToQueue,
                                    label = context.getString(R.string.action_add_to_queue),
                                    onClick = { onAddToQueue(); onDismiss() },
                                ),
                            )
                            add(
                                QuickActionSpec(
                                    icon = RhythmIcons.AddToPlaylist,
                                    label = context.getString(R.string.content_desc_add_to_playlist),
                                    onClick = { onAddToPlaylist(); onDismiss() },
                                ),
                            )
                        }
                    }

                    // Compact tactile pill/action strip (Pill Physics + HDR sheen/bloom when enabled)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        quickActions.forEach { action ->
                            OxytocinQuickTile(
                                spec = action,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                    action.onClick()
                                },
                            )
                        }
                    }

                    val secondaryActions = remember(
                        allAreLiked,
                        onToggleLikeAll,
                        onGoToAlbum,
                        onGoToArtist,
                        onBatchEditTags,
                        context,
                    ) {
                        buildList {
                            if (onToggleLikeAll != null) {
                                add(
                                    ActionRowSpec(
                                        icon = MaterialSymbolIcon("thumb_up", filled = allAreLiked),
                                        label = if (allAreLiked) {
                                            context.getString(R.string.action_dislike)
                                        } else {
                                            context.getString(R.string.action_like)
                                        },
                                        isAccent = true,
                                        onClick = { onToggleLikeAll(!allAreLiked); onDismiss() },
                                    ),
                                )
                            }
                            if (onGoToAlbum != null) {
                                add(
                                    ActionRowSpec(
                                        icon = RhythmIcons.Album,
                                        label = context.getString(R.string.multiselectionbottomsheet_go_to_album),
                                        onClick = { onGoToAlbum(); onDismiss() },
                                    ),
                                )
                            }
                            if (onGoToArtist != null) {
                                add(
                                    ActionRowSpec(
                                        icon = RhythmIcons.Artist,
                                        label = context.getString(R.string.multiselectionbottomsheet_go_to_artist),
                                        onClick = { onGoToArtist(); onDismiss() },
                                    ),
                                )
                            }
                            if (onBatchEditTags != null) {
                                add(
                                    ActionRowSpec(
                                        icon = RhythmIcons.Edit,
                                        label = context.getString(R.string.multiselectionbottomsheet_edit_tags),
                                        onClick = { onBatchEditTags() },
                                    ),
                                )
                            }
                        }
                    }

                    if (secondaryActions.isNotEmpty()) {
                        val groupShape = RoundedCornerShape(22.dp)
                        val groupFill = if (palette.isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.04f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(groupShape)
                                .background(groupFill, groupShape)
                                .oxytocinGlassSheen(shape = groupShape, subtle = true),
                        ) {
                            secondaryActions.forEachIndexed { idx, row ->
                                OxytocinSheetActionRow(
                                    spec = row,
                                    showDivider = idx < secondaryActions.lastIndex,
                                    onClick = {
                                        HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                        row.onClick()
                                    },
                                )
                            }
                        }
                    }

                    if (onAddToBlacklist != null) {
                        val dangerBase = palette.danger
                        val dangerColor = if (hdr.uiHdrActive) {
                            dangerBase.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
                        } else dangerBase
                        val dangerShape = RoundedCornerShape(22.dp)
                        val dangerFill = dangerBase.copy(alpha = if (palette.isDark) 0.12f else 0.08f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(dangerShape)
                                .background(dangerFill, dangerShape)
                                .oxytocinGlassSheen(shape = dangerShape, subtle = true),
                        ) {
                            OxytocinSheetActionRow(
                                spec = ActionRowSpec(
                                    icon = RhythmIcons.Block,
                                    label = context.getString(R.string.action_add_to_blacklist),
                                    isDestructive = true,
                                    onClick = { onAddToBlacklist(); onDismiss() },
                                ),
                                showDivider = false,
                                explicitTint = dangerColor,
                                onClick = {
                                    HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                    onAddToBlacklist()
                                    onDismiss()
                                },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun OxytocinQuickTile(
    spec: QuickActionSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)
    val bgColor = when {
        spec.isPrimary && palette.isDark -> Color.White
        spec.isPrimary -> palette.foreground
        palette.isDark -> Color.White.copy(alpha = 0.075f)
        else -> Color.Black.copy(alpha = 0.055f)
    }
    val fgColor = when {
        spec.isPrimary && palette.isDark -> Color(0xFF0E1016)
        spec.isPrimary -> Color.White
        hdr.uiHdrActive -> palette.foreground.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
        else -> palette.foreground
    }
    Column(
        modifier = modifier
            .oxytocinPillPhysics(
                interactionSource = interaction,
                shape = shape,
                pressedScale = 0.93f,
                glowColor = if (spec.isPrimary) palette.accent else null,
            )
            .clip(shape)
            .background(bgColor, shape)
            .oxytocinGlassSheen(shape = shape, subtle = true)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 6.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = spec.icon,
            contentDescription = null,
            tint = fgColor,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = spec.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (spec.isPrimary) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OxytocinSheetActionRow(
    spec: ActionRowSpec,
    showDivider: Boolean,
    explicitTint: Color? = null,
    onClick: () -> Unit,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val interaction = remember { MutableInteractionSource() }
    val resolvedTint = explicitTint ?: when {
        spec.isDestructive && hdr.uiHdrActive -> palette.danger.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
        spec.isDestructive -> palette.danger
        spec.isAccent && hdr.uiHdrActive -> palette.accent.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
        spec.isAccent -> palette.accent
        else -> palette.foreground
    }
    val dividerColor = if (palette.isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .infinityPress(interactionSource = interaction, pressedScale = 0.98f)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = spec.icon,
                contentDescription = null,
                tint = resolvedTint,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = spec.label,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (spec.isDestructive) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (spec.isDestructive) resolvedTint else palette.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!spec.isDestructive) {
                Icon(
                    imageVector = MaterialSymbolIcon("chevron_right"),
                    contentDescription = null,
                    tint = palette.mutedForeground.copy(alpha = 0.65f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 50.dp, end = 16.dp)
                    .height(0.5.dp)
                    .background(dividerColor),
            )
        }
    }
}

/**
 * Header showing selection count and stacked album arts.
 */
@Composable
private fun MultiSelectionHeader(
    selectedSongs: List<Song>,
    edgeFadeColor: Color,
    modifier: Modifier = Modifier,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val titleColor = if (hdr.uiHdrActive) {
        palette.foreground.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
    } else palette.foreground

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val stackedImageSize = 48.dp
        val stackedOverlap = 24.dp
        val stackedCount = selectedSongs.take(4).size
        val stackedWidth = if (stackedCount > 0) {
            (stackedImageSize - stackedOverlap) * (stackedCount - 1) + stackedImageSize
        } else stackedImageSize

        StackedAlbumArts(
            songs = selectedSongs.take(4),
            borderColor = edgeFadeColor,
            modifier = Modifier
                .height(stackedImageSize)
                .width(stackedWidth),
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = pluralStringResource(R.plurals.ui_songs_count, selectedSongs.size, selectedSongs.size),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = titleColor,
                maxLines = 1,
            )
            if (selectedSongs.isNotEmpty()) {
                MarqueeText(
                    text = "${selectedSongs.first().artist} · ${selectedSongs.first().album}",
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.mutedForeground),
                    gradientEdgeColor = edgeFadeColor,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text(
                    text = stringResource(R.string.streaming_selected),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedForeground,
                )
            }
        }
    }
}

@Composable
private fun StackedAlbumArts(
    songs: List<Song>,
    borderColor: Color,
    modifier: Modifier = Modifier,
) {
    val imageSize = 48.dp
    val overlap = 24.dp
    val borderWidth = 2.dp
    val palette = InfinityTokens.palette()

    Box(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart,
    ) {
        songs.forEachIndexed { index, song ->
            val offsetX = index * (imageSize.value - overlap.value)
            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX.dp.roundToPx(), 0) }
                    .zIndex((songs.size - index).toFloat())
                    .size(imageSize)
                    .background(borderColor, CircleShape),
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(borderWidth)
                        .clip(CircleShape)
                        .background(palette.fillControl),
                ) {
                    M3ImageUtils.AlbumArt(
                        imageUrl = song.artworkUri,
                        albumName = song.album,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }
        }
    }
}
