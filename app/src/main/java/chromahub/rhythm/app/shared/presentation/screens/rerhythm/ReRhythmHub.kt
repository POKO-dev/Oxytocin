/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.screens.rerhythm

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chromahub.rhythm.app.R
import chromahub.rhythm.app.features.local.presentation.viewmodel.MusicViewModel
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.data.repository.ReRhythm
import chromahub.rhythm.app.shared.presentation.components.Material3SettingsGroup
import chromahub.rhythm.app.shared.presentation.components.Material3SettingsItem
import chromahub.rhythm.app.shared.presentation.components.SettingsPalettes
import chromahub.rhythm.app.shared.presentation.components.common.InfinitySpinner
import chromahub.rhythm.app.shared.presentation.components.icons.Icon
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonSize
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonTone
import chromahub.rhythm.app.shared.presentation.infinity.InfinityMotion
import chromahub.rhythm.app.shared.presentation.infinity.InfinityPillButton
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurface
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurfaceVariant
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalEnhancedTexturesEnabled
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinReducedMotion
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinFloatingTopHeader
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHeaderBarHeight
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinMotionBlurCache
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinTopProgressiveBlurOverlay
import chromahub.rhythm.app.shared.presentation.infinity.hdrGradientStops
import chromahub.rhythm.app.shared.presentation.infinity.hdrTransparent
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.viewmodel.rememberMusicViewModel
import chromahub.rhythm.app.util.HapticType
import chromahub.rhythm.app.util.HapticUtils
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import java.time.LocalDate

/**
 * Navigation destination wrapper. Loads the same year ReRhythm the stats screen computes and then
 * hosts the hub as a normal screen, so entry/exit transitions and system back match Stats.
 */
@Composable
fun ReRhythmRoute(
    onClose: () -> Unit,
    viewModel: MusicViewModel = rememberMusicViewModel()
) {
    val songs by viewModel.songs.collectAsState()
    val artists by viewModel.artists.collectAsState()
    var reRhythm by remember { mutableStateOf<ReRhythm?>(null) }

    LaunchedEffect(songs) {
        reRhythm = runCatching {
            viewModel.getPlaybackStatsRepository().loadReRhythm(LocalDate.now().year, songs)
        }.getOrNull()
    }

    val loaded = reRhythm
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    if (loaded == null) {
        val accent = if (hdr.uiHdrActive) {
            palette.accent.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
        } else {
            palette.accent
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background),
            contentAlignment = Alignment.Center,
        ) {
            InfinitySpinner(
                modifier = Modifier.size(36.dp),
                color = accent,
                trackColor = palette.fillBar,
                strokeWidth = 3.dp,
            )
        }
    } else {
        val artistArtworkUri = loaded.topArtist?.let { topArtist ->
            artists.firstOrNull { it.name.equals(topArtist, ignoreCase = true) }
                ?.artworkUri?.toString()
        }
        ReRhythmHub(
            reRhythm = loaded,
            artistArtworkUri = artistArtworkUri,
            onDismiss = onClose,
        )
    }
}

@Composable
fun ReRhythmHub(
    reRhythm: ReRhythm,
    artistArtworkUri: String? = null,
    onDismiss: () -> Unit
) {
    var playing by rememberSaveable { mutableStateOf(false) }
    val reducedMotion = LocalOxytocinReducedMotion.current

    BackHandler(enabled = !playing) { onDismiss() }

    AnimatedContent(
        targetState = playing,
        transitionSpec = {
            (fadeIn(tween(240, easing = InfinityMotion.EasePhysical)) +
                slideInVertically(tween(280, easing = InfinityMotion.EasePhysical)) { it / 10 } +
                scaleIn(initialScale = 0.985f, animationSpec = tween(260, easing = InfinityMotion.EasePhysical))) togetherWith
                (fadeOut(tween(180, easing = InfinityMotion.EaseExit)) +
                    slideOutVertically(tween(200, easing = InfinityMotion.EaseExit)) { it / 10 } +
                    scaleOut(targetScale = 0.985f, animationSpec = tween(200, easing = InfinityMotion.EaseExit)))
        },
        label = "rerhythm_hub_nav",
        modifier = Modifier.fillMaxSize(),
    ) { play ->
        val blurAmt by transition.animateFloat(
            transitionSpec = { tween(220, easing = InfinityMotion.EasePhysical) },
            label = "rerhythm_hub_blur",
        ) { state -> if (state == EnterExitState.Visible) 0f else 1f }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val b = if (!reducedMotion && transition.currentState != transition.targetState) {
                        blurAmt * 4.dp.toPx()
                    } else 0f
                    renderEffect = if (b > 0.25f) OxytocinMotionBlurCache.isotropicDecal(b) else null
                },
        ) {
            if (play) {
                ReRhythmStory(
                    reRhythm = reRhythm,
                    artistArtworkUri = artistArtworkUri,
                    onClose = { playing = false },
                )
            } else {
                ReRhythmHubContent(
                    reRhythm = reRhythm,
                    onBack = onDismiss,
                    onPlay = { playing = true },
                )
            }
        }
    }
}

@Composable
private fun ReRhythmHubContent(
    reRhythm: ReRhythm,
    onBack: () -> Unit,
    onPlay: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val appSettings = remember(context) { AppSettings.getInstance(context) }
    val progressiveScrollBlur by appSettings.progressiveScrollBlur.collectAsState()
    val palette = InfinityTokens.palette()
    val hazeState = rememberHazeState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val primaryScroll = rememberScrollState()
    val secondaryScroll = rememberScrollState()
    val launchStory: () -> Unit = {
        HapticUtils.performHapticFeedback(context, haptic, HapticType.HEAVY)
        onPlay()
    }

    val isScrolled by remember {
        derivedStateOf { primaryScroll.value > 8 || secondaryScroll.value > 8 }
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        val useTwoColumns = maxWidth >= 600.dp
        val isCompactHeight = maxHeight < 520.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (progressiveScrollBlur) Modifier.hazeSource(state = hazeState) else Modifier),
        ) {
            if (useTwoColumns) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 1080.dp)
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.92f)
                                .fillMaxHeight()
                                .verticalScroll(primaryScroll)
                                .navigationBarsPadding()
                                .padding(
                                    top = statusBarTop + OxytocinHeaderBarHeight + 12.dp,
                                    bottom = 24.dp,
                                ),
                        ) {
                            ReRhythmHeroCard(
                                reRhythm = reRhythm,
                                heroHeight = if (isCompactHeight) 220.dp else 284.dp,
                                onPlay = launchStory,
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1.08f)
                                .fillMaxHeight()
                                .verticalScroll(secondaryScroll)
                                .navigationBarsPadding()
                                .padding(
                                    top = statusBarTop + OxytocinHeaderBarHeight + 12.dp,
                                    bottom = 24.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            ReRhythmHubSections(
                                reRhythm = reRhythm,
                                onPlay = launchStory,
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(primaryScroll)
                        .navigationBarsPadding()
                        .padding(
                            start = 20.dp,
                            end = 20.dp,
                            top = statusBarTop + OxytocinHeaderBarHeight + 12.dp,
                            bottom = 36.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    ReRhythmHeroCard(
                        reRhythm = reRhythm,
                        heroHeight = if (isCompactHeight) 216.dp else 248.dp,
                        onPlay = launchStory,
                    )
                    ReRhythmHubSections(
                        reRhythm = reRhythm,
                        onPlay = launchStory,
                    )
                }
            }
        }

        OxytocinTopProgressiveBlurOverlay(
            hazeState = hazeState,
            visible = isScrolled,
            progressiveEnabled = progressiveScrollBlur,
            strength = {
                val maxOff = maxOf(primaryScroll.value, secondaryScroll.value)
                (maxOff / 80f).coerceIn(0f, 1f)
            },
        )

        OxytocinFloatingTopHeader(
            title = stringResource(R.string.recap_hub_title),
            showBackButton = true,
            onBackClick = {
                HapticUtils.performHapticFeedback(context, haptic, HapticType.HEAVY)
                onBack()
            },
            hazeState = if (hazeActive) hazeState else null,
        )
    }
}

@Composable
private fun ReRhythmHubSections(
    reRhythm: ReRhythm,
    onPlay: () -> Unit
) {
    val palette = InfinityTokens.palette()
    Material3SettingsGroup(
        items = listOf(
            Material3SettingsItem(
                icon = MaterialSymbolIcon("schedule", filled = true),
                palette = SettingsPalettes.SkyBlue,
                title = {
                    Text(
                        text = stringResource(R.string.recap_step_minutes),
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                description = {
                    Text(
                        pluralStringResource(
                            R.plurals.recap_hub_summary,
                            reRhythm.activeDays,
                            compactNumberText(reRhythmMinutes(reRhythm.totalListenedMs)),
                            reRhythm.activeDays,
                        ),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    )
                },
                onClick = onPlay,
            ),
            Material3SettingsItem(
                icon = MaterialSymbolIcon("artist", filled = true),
                palette = SettingsPalettes.Purple,
                title = { Text(stringResource(R.string.recap_artists_badge)) },
                description = {
                    Text(reRhythm.topArtist ?: stringResource(R.string.recap_empty))
                },
                onClick = onPlay,
            ),
            Material3SettingsItem(
                icon = MaterialSymbolIcon("graphic_eq", filled = true),
                palette = SettingsPalettes.Lime,
                title = { Text(stringResource(R.string.recap_genres_badge)) },
                description = {
                    Text(topGenreName(reRhythm) ?: stringResource(R.string.recap_genres_fallback))
                },
                onClick = onPlay,
            ),
            Material3SettingsItem(
                icon = MaterialSymbolIcon("history", filled = true),
                palette = SettingsPalettes.Amber,
                title = { Text(stringResource(R.string.recap_personality_badge)) },
                description = { Text(listeningAgeSummary(reRhythm)) },
                onClick = onPlay,
            ),
        ),
        containerColor = palette.fillCard,
    )

    Material3SettingsGroup(
        items = listOf(
            Material3SettingsItem(
                icon = MaterialSymbolIcon("lock", filled = true),
                palette = SettingsPalettes.Slate,
                title = {
                    Text(
                        text = stringResource(R.string.recap_hub_privacy),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
            ),
            Material3SettingsItem(
                icon = MaterialSymbolIcon("event", filled = true),
                palette = SettingsPalettes.Emerald,
                title = { Text(stringResource(R.string.recap_step_summary)) },
                description = {
                    Text(
                        stringResource(
                            if (reRhythm.isYearComplete) R.string.recap_hub_status_complete
                            else R.string.recap_hub_status_in_progress,
                        )
                    )
                },
            ),
        ),
        containerColor = palette.fillCard,
    )
}

@Composable
private fun ReRhythmHeroCard(
    reRhythm: ReRhythm,
    heroHeight: Dp = 248.dp,
    onPlay: () -> Unit
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val enhancedTextures = LocalEnhancedTexturesEnabled.current
    val shape = RoundedCornerShape(30.dp)
    val glowBase = if (hdr.uiHdrActive) {
        palette.accent.toOxytocinHdrRole(OxytocinHdrRole.UI_GLOW, hdr)
    } else {
        palette.accent
    }
    val rimColor = run {
        val base = palette.accent.copy(alpha = if (enhancedTextures) 0.34f else 0.18f)
        if (enhancedTextures && hdr.uiHdrActive) base.toOxytocinHdrRole(OxytocinHdrRole.SPECULAR_SHEEN, hdr) else base
    }
    val yearColor = if (hdr.uiHdrActive && palette.isDark) {
        palette.foreground.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
    } else {
        palette.foreground
    }

    InfinitySurface(
        variant = InfinitySurfaceVariant.CARD,
        shape = shape,
        borderWidth = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight)
            .border(0.75.dp, rimColor, shape),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colorStops = hdrGradientStops(
                            0f to glowBase.copy(alpha = if (palette.isDark) 0.28f else 0.18f),
                            0.55f to glowBase.copy(alpha = if (palette.isDark) 0.10f else 0.06f),
                            1f to glowBase.hdrTransparent(),
                        ),
                    )
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
            ) {
                Spacer(Modifier.weight(1f))

                Text(
                    text = shortYearText(reRhythm.year),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 58.sp,
                        lineHeight = 60.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-2).sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = yearColor,
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = pluralStringResource(
                        R.plurals.recap_hub_summary,
                        reRhythm.activeDays,
                        compactNumberText(reRhythmMinutes(reRhythm.totalListenedMs)),
                        reRhythm.activeDays,
                    ),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.mutedForeground,
                )

                Spacer(Modifier.height(18.dp))

                InfinityPillButton(
                    onClick = onPlay,
                    size = InfinityButtonSize.LG,
                    tone = InfinityButtonTone.ACCENT,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = MaterialSymbolIcon("play_arrow", filled = true),
                        contentDescription = null,
                        tint = palette.onPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.recap_hub_play),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimary,
                    )
                }
            }
        }
    }
}
