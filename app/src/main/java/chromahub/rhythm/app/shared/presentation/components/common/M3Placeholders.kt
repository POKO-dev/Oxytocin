/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.common

import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.components.icons.Icon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.hdrGradientStops
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinGlassSheen
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import kotlin.random.Random

/**
 * Material 3 placeholder types
 */
enum class M3PlaceholderType {
    ALBUM,
    ARTIST,
    TRACK,
    PLAYLIST,
    GENERAL
}

/**
 * A Material 3 placeholder for media content with expressive shape support
 */
@Composable
fun M3Placeholder(
    type: M3PlaceholderType,
    modifier: Modifier = Modifier,
    name: String? = null,
    shape: Shape? = null
) {
    val context = LocalContext.current
    val appSettings = remember { AppSettings.getInstance(context) }
    val expressiveShapesEnabled by appSettings.expressiveShapesEnabled.collectAsState()
    
    // Get the default shapes for each type (when expressive shapes are disabled)
    val defaultShape = when (type) {
        M3PlaceholderType.ALBUM -> RoundedCornerShape(8.dp)
        M3PlaceholderType.ARTIST -> CircleShape
        M3PlaceholderType.TRACK -> RoundedCornerShape(4.dp)
        M3PlaceholderType.PLAYLIST -> RoundedCornerShape(8.dp)
        M3PlaceholderType.GENERAL -> RoundedCornerShape(8.dp)
    }
    
    // Use provided shape if available, otherwise get expressive shape from settings
    val finalShape = shape ?: if (expressiveShapesEnabled) {
        when (type) {
            M3PlaceholderType.ALBUM -> rememberExpressiveShapeFor(ExpressiveShapeTarget.ALBUM_ART, defaultShape)
            M3PlaceholderType.ARTIST -> rememberExpressiveShapeFor(ExpressiveShapeTarget.ARTIST_ART, defaultShape)
            M3PlaceholderType.TRACK -> rememberExpressiveShapeFor(ExpressiveShapeTarget.SONG_ART, defaultShape)
            M3PlaceholderType.PLAYLIST -> rememberExpressiveShapeFor(ExpressiveShapeTarget.PLAYLIST_ART, defaultShape)
            M3PlaceholderType.GENERAL -> rememberExpressiveShapeFor(ExpressiveShapeTarget.ALBUM_ART, defaultShape)
        }
    } else {
        defaultShape
    }
    
    val icon = when (type) {
        M3PlaceholderType.ALBUM -> RhythmIcons.AlbumFilled
        M3PlaceholderType.ARTIST -> RhythmIcons.ArtistFilled
        M3PlaceholderType.TRACK -> RhythmIcons.MusicNote
        M3PlaceholderType.PLAYLIST -> RhythmIcons.Queue
        M3PlaceholderType.GENERAL -> MaterialSymbolIcon("audio_file", filled = true)
    }
    
    val palette = chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens.palette()
    val hdr = chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig.current
    val baseTone = getColorForName(name, palette.fillCard, palette.isDark)
    val topTone = androidx.compose.ui.graphics.lerp(
        baseTone,
        if (palette.isDark) Color.White else Color.Black,
        if (palette.isDark) 0.08f else 0.04f,
    )
    val bottomTone = androidx.compose.ui.graphics.lerp(
        baseTone,
        Color.Black,
        if (palette.isDark) 0.22f else 0.06f,
    )
    val resolvedIconTint = if (hdr.uiHdrActive) {
        palette.mutedForeground.copy(alpha = 0.78f).toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
    } else palette.mutedForeground.copy(alpha = 0.76f)

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .clip(finalShape)
            .background(
                brush = Brush.verticalGradient(
                    colorStops = hdrGradientStops(
                        0f to topTone,
                        0.55f to baseTone,
                        1f to bottomTone,
                    )
                ),
                shape = finalShape,
            )
            .oxytocinGlassSheen(
                shape = finalShape,
                subtle = true,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val minDim = minOf(maxWidth, maxHeight)
        val iconSize = (minDim * 0.40f).coerceIn(26.dp, 88.dp)

        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            tint = resolvedIconTint,
        )
    }
}

/**
 * Generate a consistent refined low-saturation smoked-glass tone based on the name
 */
private fun getColorForName(name: String?, fallbackColor: Color, isDark: Boolean): Color {
    if (name.isNullOrBlank()) {
        return fallbackColor
    }
    val paletteColors = if (isDark) {
        listOf(
            Color(0xFF1D202A),
            Color(0xFF211E28),
            Color(0xFF1B2326),
            Color(0xFF242126),
            Color(0xFF1E222B),
        )
    } else {
        listOf(
            Color(0xFFE7E9EF),
            Color(0xFFECEAF0),
            Color(0xFFE6ECEC),
            Color(0xFFEEEAE8),
            Color(0xFFE8EBF0),
        )
    }
    val index = ((name.hashCode() % paletteColors.size) + paletteColors.size) % paletteColors.size
    return paletteColors[index]
}

/**
 * Album art placeholder
 */
@Composable
fun AlbumPlaceholder(
    modifier: Modifier = Modifier,
    name: String? = null,
    shape: Shape? = null
) {
    M3Placeholder(
        type = M3PlaceholderType.ALBUM,
        name = name,
        modifier = modifier,
        shape = shape
    )
}

/**
 * Artist image placeholder
 */
@Composable
fun ArtistPlaceholder(
    modifier: Modifier = Modifier,
    name: String? = null,
    shape: Shape? = null
) {
    M3Placeholder(
        type = M3PlaceholderType.ARTIST,
        name = name,
        modifier = modifier,
        shape = shape
    )
}

/**
 * Track placeholder
 */
@Composable
fun TrackPlaceholder(
    modifier: Modifier = Modifier,
    name: String? = null,
    shape: Shape? = null
) {
    M3Placeholder(
        type = M3PlaceholderType.TRACK,
        name = name,
        modifier = modifier,
        shape = shape
    )
}

/**
 * Playlist placeholder
 */
@Composable
fun PlaylistPlaceholder(
    modifier: Modifier = Modifier,
    name: String? = null,
    shape: Shape? = null
) {
    M3Placeholder(
        type = M3PlaceholderType.PLAYLIST,
        name = name,
        modifier = modifier,
        shape = shape
    )
}
