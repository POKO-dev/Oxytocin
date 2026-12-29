/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.features.local.presentation.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import chromahub.rhythm.app.R
import chromahub.rhythm.app.shared.data.model.Playlist
import chromahub.rhythm.app.shared.data.model.Song
import chromahub.rhythm.app.shared.presentation.components.common.M3PlaceholderType
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurface
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurfaceVariant
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalEnhancedTexturesEnabled
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinFloatingTopHeader
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderBarHeight
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderIconButton
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinTopProgressiveBlurOverlay
import chromahub.rhythm.app.shared.presentation.infinity.animateHdrColorAsState
import chromahub.rhythm.app.shared.presentation.infinity.infinityPress
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinPillPhysics
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import chromahub.rhythm.app.util.HapticType
import chromahub.rhythm.app.util.HapticUtils
import chromahub.rhythm.app.util.ImageUtils
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay

/**
 * Native Oxytocin screen for adding songs to a playlist with multi-selection support.
 */
@Composable
fun AddToPlaylistScreen(
    targetPlaylist: Playlist,
    availableSongs: List<Song>,
    onBackClick: () -> Unit,
    onAddSongsToPlaylist: (List<Song>) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val enhancedTextures = LocalEnhancedTexturesEnabled.current
    val listState = rememberLazyListState()
    val hazeState = rememberHazeState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedSongs by remember { mutableStateOf<Set<String>>(emptySet()) }

    val filteredSongs = remember(availableSongs, searchQuery) {
        if (searchQuery.isBlank()) {
            availableSongs
        } else {
            availableSongs.filter { song ->
                song.title.contains(searchQuery, ignoreCase = true) ||
                    song.artist.contains(searchQuery, ignoreCase = true) ||
                    song.album.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    val appSettings = remember(context) { chromahub.rhythm.app.shared.data.model.AppSettings.getInstance(context) }
    val progressiveScrollBlur by appSettings.progressiveScrollBlur.collectAsState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
        }
    }
    var hazeActive by remember { mutableStateOf(false) }
    LaunchedEffect(progressiveScrollBlur, isScrolled) {
        if (!progressiveScrollBlur) {
            hazeActive = false
        } else if (isScrolled) {
            hazeActive = true
        } else {
            delay(220L)
            hazeActive = false
        }
    }

    BackHandler(enabled = isSelectionMode) {
        isSelectionMode = false
        selectedSongs = emptySet()
    }

    val accentColor = if (hdr.uiHdrActive) {
        palette.accent.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
    } else {
        palette.accent
    }
    val rimColor = run {
        val base = if (palette.isDark) Color.White.copy(alpha = if (enhancedTextures) 0.14f else 0.08f)
        else Color.Black.copy(alpha = if (enhancedTextures) 0.08f else 0.05f)
        if (enhancedTextures && hdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.SPECULAR_SHEEN, hdr) else base
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(if (progressiveScrollBlur) Modifier.hazeSource(state = hazeState) else Modifier)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusBarTop + OxytocinHeaderBarHeight + 10.dp,
                bottom = 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "search_bar") {
                InfinitySurface(
                    variant = InfinitySurfaceVariant.PILL,
                    shape = CircleShape,
                    customTint = palette.fillCard,
                    borderWidth = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .border(0.75.dp, rimColor, CircleShape),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = RhythmIcons.Search,
                            contentDescription = null,
                            tint = palette.mutedForeground,
                            modifier = Modifier.size(19.dp),
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.addtoplaylistscreen_pick_a_tune_to),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.mutedForeground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = palette.foreground,
                                ),
                                cursorBrush = SolidColor(accentColor),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            val clearInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .oxytocinPillPhysics(
                                        interactionSource = clearInteraction,
                                        shape = CircleShape,
                                        pressedScale = 0.88f,
                                    )
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = clearInteraction,
                                        indication = null,
                                    ) {
                                        HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                        onSearchQueryChange("")
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = RhythmIcons.Close,
                                    contentDescription = stringResource(R.string.clear_search),
                                    tint = palette.mutedForeground,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "selection_hint") {
                AnimatedVisibility(
                    visible = isSelectionMode && selectedSongs.isEmpty(),
                    enter = expandVertically(tween(220, easing = InfinityMotion.EasePhysical)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180, easing = InfinityMotion.EaseExit)) + fadeOut(tween(140)),
                ) {
                    InfinitySurface(
                        variant = InfinitySurfaceVariant.CARD,
                        shape = RoundedCornerShape(18.dp),
                        customTint = accentColor.copy(alpha = if (palette.isDark) 0.14f else 0.10f),
                        borderWidth = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .border(0.75.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(18.dp)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = RhythmIcons.Info,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.addtoplaylistscreen_tap_songs_to_select),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.foreground,
                            )
                        }
                    }
                }
            }

            if (filteredSongs.isEmpty()) {
                item(key = "empty_state") {
                    EmptySongsState(
                        hasSearch = searchQuery.isNotEmpty(),
                        modifier = Modifier.padding(vertical = 48.dp),
                    )
                }
            } else {
                itemsIndexed(
                    items = filteredSongs,
                    key = { _, song -> "addsong_${song.id}" },
                ) { index, song ->
                    Box(modifier = Modifier.animateItem()) {
                        SongSelectionItem(
                            song = song,
                            isSelectionMode = isSelectionMode,
                            isSelected = selectedSongs.contains(song.id),
                            index = index,
                            totalCount = filteredSongs.size,
                            onSongClick = {
                                HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                                if (isSelectionMode) {
                                    selectedSongs = if (selectedSongs.contains(song.id)) {
                                        selectedSongs - song.id
                                    } else {
                                        selectedSongs + song.id
                                    }
                                } else {
                                    onAddSongsToPlaylist(listOf(song))
                                }
                            },
                            onLongClick = {
                                HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                                if (!isSelectionMode) {
                                    isSelectionMode = true
                                    selectedSongs = setOf(song.id)
                                }
                            },
                        )
                    }
                }
            }
        }

        OxytocinTopProgressiveBlurOverlay(
            hazeState = hazeState,
            visible = isScrolled,
            progressiveEnabled = progressiveScrollBlur,
            strength = {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 80f).coerceIn(0f, 1f)
            },
        )

        OxytocinFloatingTopHeader(
            title = if (isSelectionMode) {
                "${selectedSongs.size} selected"
            } else {
                "Add to ${targetPlaylist.name}"
            },
            showBackButton = true,
            onBackClick = {
                HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                if (isSelectionMode) {
                    isSelectionMode = false
                    selectedSongs = emptySet()
                } else {
                    onBackClick()
                }
            },
            hazeState = if (hazeActive) hazeState else null,
            actions = {
                if (isSelectionMode && selectedSongs.isNotEmpty()) {
                    val allSelected = selectedSongs.size == filteredSongs.size && filteredSongs.isNotEmpty()
                    OxytocinHeaderIconButton(
                        icon = if (allSelected) {
                            MaterialSymbolIcon("deselect", filled = true)
                        } else {
                            RhythmIcons.SelectAll
                        },
                        contentDescription = if (allSelected) "Deselect all" else "Select all",
                        hazeState = if (hazeActive) hazeState else null,
                        onClick = {
                            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
                            selectedSongs = if (allSelected) {
                                emptySet()
                            } else {
                                filteredSongs.map { it.id }.toSet()
                            }
                        },
                    )
                    OxytocinHeaderIconButton(
                        icon = RhythmIcons.Check,
                        contentDescription = context.getString(R.string.cd_add_selected_songs),
                        active = true,
                        onClick = {
                            HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                            val songsToAdd = filteredSongs.filter { selectedSongs.contains(it.id) }
                            onAddSongsToPlaylist(songsToAdd)
                            isSelectionMode = false
                            selectedSongs = emptySet()
                        },
                    )
                } else if (!isSelectionMode) {
                    OxytocinHeaderIconButton(
                        icon = MaterialSymbolIcon("checklist", filled = true),
                        contentDescription = context.getString(R.string.cd_toggle_multi_select),
                        hazeState = if (hazeActive) hazeState else null,
                        onClick = {
                            HapticUtils.performHapticFeedback(context, haptics, HapticType.HEAVY)
                            isSelectionMode = true
                        },
                    )
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongSelectionItem(
    song: Song,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    index: Int,
    totalCount: Int,
    onSongClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val enhancedTextures = LocalEnhancedTexturesEnabled.current
    val rowInteraction = remember { MutableInteractionSource() }
    val addInteraction = remember { MutableInteractionSource() }
    val shape = if (isSelected) RoundedCornerShape(18.dp) else groupedSongItemShape(index, totalCount)

    val accentColor = if (hdr.uiHdrActive) {
        palette.accent.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
    } else {
        palette.accent
    }
    val targetRowTint = if (isSelected) {
        accentColor.copy(alpha = if (palette.isDark) 0.22f else 0.14f)
    } else {
        palette.fillCard
    }
    val rowTint by animateHdrColorAsState(
        targetValue = targetRowTint,
        animationSpec = tween(180, easing = InfinityMotion.EasePhysical),
        label = "add_song_row_tint",
    )
    val rimColor = if (isSelected) {
        val base = accentColor.copy(alpha = 0.42f)
        if (hdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.SPECULAR_SHEEN, hdr) else base
    } else {
        val base = if (palette.isDark) Color.White.copy(alpha = if (enhancedTextures) 0.08f else 0.04f)
        else Color.Black.copy(alpha = if (enhancedTextures) 0.05f else 0.03f)
        base
    }

    InfinitySurface(
        variant = InfinitySurfaceVariant.CARD,
        shape = shape,
        customTint = rowTint,
        borderWidth = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(0.75.dp, rimColor, shape)
            .infinityPress(interactionSource = rowInteraction, pressedScale = 0.98f)
            .combinedClickable(
                interactionSource = rowInteraction,
                indication = null,
                onClick = onSongClick,
                onLongClick = onLongClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = isSelectionMode,
                transitionSpec = {
                    (fadeIn(tween(150)) + scaleIn(initialScale = 0.8f, animationSpec = tween(170, easing = InfinityMotion.EasePhysical))) togetherWith
                        (fadeOut(tween(110)) + scaleOut(targetScale = 0.8f, animationSpec = tween(120, easing = InfinityMotion.EaseExit)))
                },
                label = "selectionToggle",
            ) { inSelectionMode ->
                if (inSelectionMode) {
                    val checkFill = if (isSelected) accentColor else palette.fillBar
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(checkFill.copy(alpha = if (isSelected) 1f else 0.8f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = RhythmIcons.Check,
                                contentDescription = null,
                                tint = palette.onPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .border(1.5.dp, palette.mutedForeground.copy(alpha = 0.6f), CircleShape),
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.fillBar),
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .apply(
                                    ImageUtils.buildImageRequest(
                                        song.artworkUri,
                                        song.title,
                                        context.cacheDir,
                                        M3PlaceholderType.TRACK,
                                    )
                                )
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = palette.foreground,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${song.artist} • ${song.album}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!isSelectionMode) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .oxytocinPillPhysics(
                            interactionSource = addInteraction,
                            shape = CircleShape,
                            pressedScale = 0.90f,
                        )
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = if (palette.isDark) 0.22f else 0.14f))
                        .border(0.75.dp, accentColor.copy(alpha = 0.35f), CircleShape)
                        .clickable(
                            interactionSource = addInteraction,
                            indication = null,
                            onClick = onSongClick,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = RhythmIcons.Add,
                        contentDescription = stringResource(R.string.cd_add_song),
                        tint = accentColor,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

private fun groupedSongItemShape(index: Int, totalCount: Int): RoundedCornerShape {
    return when {
        totalCount <= 1 -> RoundedCornerShape(22.dp)
        index == 0 -> RoundedCornerShape(
            topStart = 22.dp,
            topEnd = 22.dp,
            bottomStart = 8.dp,
            bottomEnd = 8.dp,
        )
        index == totalCount - 1 -> RoundedCornerShape(
            topStart = 8.dp,
            topEnd = 8.dp,
            bottomStart = 22.dp,
            bottomEnd = 22.dp,
        )
        else -> RoundedCornerShape(8.dp)
    }
}

@Composable
private fun EmptySongsState(
    hasSearch: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val iconTint = if (hdr.uiHdrActive) {
        palette.accent.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
    } else {
        palette.mutedForeground
    }

    InfinitySurface(
        variant = InfinitySurfaceVariant.CARD,
        shape = RoundedCornerShape(28.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(palette.fillBar),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (hasSearch) RhythmIcons.Search else RhythmIcons.MusicNote,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(34.dp),
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = if (hasSearch) {
                    context.getString(R.string.nav_no_matching_songs)
                } else {
                    "No songs available"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.foreground,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasSearch) {
                    context.getString(R.string.nav_try_different)
                } else {
                    "All songs are already in this playlist"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.mutedForeground,
                textAlign = TextAlign.Center,
            )
        }
    }
}
