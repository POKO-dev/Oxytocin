/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.infinity

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Zero-recomposition state bridge connecting the full player artwork (both animated
 * CanvasArtworkPlayer and static AsyncImage) to LibraryHeaderBackdrop during a
 * pull-down gesture when Library sits behind the player sheet.
 *
 * Strictly inert unless the OFF-by-default experimental toggle
 * `oxytocin_connected_artwork_pull` is enabled.
 */
@Stable
class ConnectedArtworkPullBridge {
    var enabled by mutableStateOf(false)
    var isLibraryBehindPlayer by mutableStateOf(false)
    var isPlayerLyricsVisible by mutableStateOf(false)
    var isDraggingOrAnimating by mutableStateOf(false)
    var expansionFraction by mutableFloatStateOf(0f)
    var playerOffsetPx by mutableFloatStateOf(0f)

    fun isLinkActive(): Boolean =
        enabled &&
            isLibraryBehindPlayer &&
            !isPlayerLyricsVisible &&
            (isDraggingOrAnimating || (expansionFraction > 0.002f && expansionFraction < 0.998f))

    fun resetMotion() {
        isDraggingOrAnimating = false
        expansionFraction = 0f
        playerOffsetPx = 0f
    }
}

val LocalConnectedArtworkPullBridge = compositionLocalOf<ConnectedArtworkPullBridge?> { null }
