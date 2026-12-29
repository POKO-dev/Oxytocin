/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.viper

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySegmentItem
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySegmentedRail
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySlider
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import chromahub.rhythm.app.util.HapticType
import chromahub.rhythm.app.util.HapticUtils
import java.util.Locale

internal fun formatDb(value: Float): String = String.format(Locale.US, "%+.1f dB", value)

internal fun formatPercent(value: Float): String =
    String.format(Locale.US, "%d%%", (value * 100f).toInt())

internal fun formatHz(value: Int): String = String.format(Locale.US, "%d Hz", value)

internal fun viperContentColorFor(color: Color): Color =
    if (color.luminance() > 0.5f) Color.Black else Color.White

/**
 * Labelled slider used inside a ViPER settings item.
 */
@Composable
fun ViperSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueFormatted: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeColor: Color = InfinityTokens.palette().accent,
) {
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val resolvedAccent = if (enabled && hdr.uiHdrActive) {
        activeColor.toOxytocinHdrRole(OxytocinHdrRole.CONTROL_ACTIVE, hdr)
    } else if (enabled) {
        activeColor
    } else {
        palette.mutedForeground
    }
    val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) palette.foreground else palette.mutedForeground
            )
            Text(
                text = valueFormatted,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = resolvedAccent
            )
        }

        InfinitySlider(
            value = clamped,
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Labelled single-choice row used inside a ViPER settings item.
 *
 * Up to three options share one row; longer lists wrap onto additional rows so labels stay
 * readable on narrow screens.
 */
@Composable
fun ViperSegmentedRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeColor: Color = InfinityTokens.palette().accent,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val palette = InfinityTokens.palette()

    val select: (Int) -> Unit = { index ->
        if (enabled) {
            HapticUtils.performHapticFeedback(context, haptics, HapticType.LIGHT)
            onSelectIndex(index)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) palette.foreground else palette.mutedForeground,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        val items = remember(options, enabled) {
            options.mapIndexed { idx, opt ->
                InfinitySegmentItem(
                    id = idx,
                    label = opt,
                    disabled = !enabled,
                )
            }
        }
        InfinitySegmentedRail(
            items = items,
            selected = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0)),
            onSelect = { idx -> select(idx) },
            compact = true,
            fullWidth = options.size <= 3,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
