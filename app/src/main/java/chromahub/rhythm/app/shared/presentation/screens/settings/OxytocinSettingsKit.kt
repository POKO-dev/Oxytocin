package chromahub.rhythm.app.shared.presentation.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import chromahub.rhythm.app.shared.data.model.AppSettings
import chromahub.rhythm.app.shared.presentation.components.Material3SettingsGroup
import chromahub.rhythm.app.shared.presentation.components.Material3SettingsItem
import chromahub.rhythm.app.shared.presentation.components.icons.MaterialSymbolIcon
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonSize
import chromahub.rhythm.app.shared.presentation.infinity.InfinityButtonTone
import chromahub.rhythm.app.shared.presentation.infinity.InfinityPillButton
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySegmentItem
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySegmentedRail
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySlider
import chromahub.rhythm.app.shared.presentation.infinity.rememberLiveDisplayHdrInfo
import java.util.Locale

@Composable
internal fun OxytocinSettingsOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    InfinityPillButton(
        onClick = onClick,
        modifier = Modifier.semantics {
            this.selected = selected
            role = Role.Button
        },
        enabled = enabled,
        tone = if (selected) InfinityButtonTone.ACCENT else InfinityButtonTone.SURFACE,
        size = InfinityButtonSize.SM,
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun <T> settingsChoiceItem(
    title: String,
    icon: MaterialSymbolIcon,
    value: T,
    choices: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
): Material3SettingsItem {
    return Material3SettingsItem(
        icon = icon,
        title = { Text(title) },
        description = {
            InfinitySegmentedRail(
                items = choices.map { (choice, label) -> InfinitySegmentItem(choice, label) },
                selected = value,
                onSelect = onSelect,
                compact = true,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
        },
    )
}

@Composable
internal fun MaterialsSettings(appSettings: AppSettings) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val enhanced by appSettings.enhancedTexturesEnabled.collectAsState()
    val scope by appSettings.enhancedTexturesScope.collectAsState()
    val glow by appSettings.buttonGlow.collectAsState()
    val physics by appSettings.pillPhysicsEnabled.collectAsState()
    val liveBlur by appSettings.infinityBlurEnabled.collectAsState()
    val scrollBlur by appSettings.progressiveScrollBlur.collectAsState()

    fun item(setting: SettingItem) = toMaterial3SettingsItem(context, setting, haptic)

    Material3SettingsGroup(
        title = "Surfaces & Textures",
        items = buildList {
            add(item(SettingItem(
                MaterialSymbolIcon("auto_awesome"),
                "Enhanced Materials",
                "Add texture and highlights to surfaces",
                toggleState = enhanced,
                onToggleChange = appSettings::setEnhancedTexturesEnabled,
            )))
            if (enhanced) {
                add(settingsChoiceItem(
                    title = "Texture Scope",
                    icon = MaterialSymbolIcon("layers"),
                    value = scope,
                    choices = listOf("ENTIRE_APP" to "Whole app", "BOTTOM_BAR" to "Dock & badges"),
                    onSelect = appSettings::setEnhancedTexturesScope,
                ))
                add(item(SettingItem(
                    MaterialSymbolIcon("flare"),
                    "Button Glow",
                    if (scope == "ENTIRE_APP") "Light the edges of buttons" else "Available with the Whole app scope",
                    toggleState = glow && scope == "ENTIRE_APP",
                    enabled = scope == "ENTIRE_APP",
                    onToggleChange = appSettings::setButtonGlow,
                )))
                add(item(SettingItem(
                    MaterialSymbolIcon("animation"),
                    "Pill Physics",
                    "Animate presses on pills and small buttons",
                    toggleState = physics,
                    onToggleChange = appSettings::setPillPhysicsEnabled,
                )))
            }
            add(item(SettingItem(
                MaterialSymbolIcon("blur_on"),
                "Live Backdrop Blur",
                "Blur content behind floating controls",
                toggleState = liveBlur,
                onToggleChange = appSettings::setInfinityBlurEnabled,
            )))
            add(item(SettingItem(
                MaterialSymbolIcon("blur_linear"),
                "Scroll Edge Blur",
                "Soften list edges while scrolling",
                toggleState = scrollBlur,
                onToggleChange = appSettings::setProgressiveScrollBlur,
            )))
        },
    )
}

@Composable
internal fun HdrAppearanceSettings(appSettings: AppSettings) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val enabled by appSettings.experimentalHdrEnabled.collectAsState()
    val preset by appSettings.hdrPresetMode.collectAsState()
    val scope by appSettings.hdrScope.collectAsState()
    val headroom by appSettings.hdrPeakHeadroom.collectAsState()
    val toneMapping by appSettings.hdrToneMapping.collectAsState()
    val glow by appSettings.hdrGlowIntensity.collectAsState()
    val lyricsAndBadges by appSettings.hdrLyricsBadges.collectAsState()
    val wideColor by appSettings.twelveBitColorEnabled.collectAsState()
    val gamut by appSettings.twelveBitColorGamut.collectAsState()
    val dithering by appSettings.twelveBitDithering.collectAsState()
    val display = rememberLiveDisplayHdrInfo(context)
    val maxHeadroom = maxOf(3.5f, (display.hdrSdrRatio ?: 3.5f).coerceAtMost(8.0f))

    fun item(setting: SettingItem) = toMaterial3SettingsItem(context, setting, haptic)

    Material3SettingsGroup(
        title = "Display Output",
        items = buildList {
            add(item(SettingItem(
                icon = MaterialSymbolIcon("hdr_on", filled = enabled),
                title = "HDR Display",
                description = display.summaryText,
                toggleState = enabled,
                onToggleChange = { hdrEnabled ->
                    appSettings.setExperimentalHdrEnabled(hdrEnabled)
                    if (hdrEnabled && preset == "BEST") appSettings.applyBestHdrPreset(display.hdrSdrRatio)
                },
                settingKey = "experimental_hdr_enabled",
            )))
            if (enabled) {
                add(settingsChoiceItem(
                    title = "Apply HDR To",
                    icon = MaterialSymbolIcon("layers"),
                    value = scope,
                    choices = listOf("UI_ONLY" to "UI only", "EVERYTHING" to "Everything"),
                    onSelect = appSettings::setHdrScope,
                ))
                add(settingsChoiceItem(
                    title = "HDR Tuning",
                    icon = MaterialSymbolIcon("auto_awesome"),
                    value = preset,
                    choices = listOf("BEST" to "Best settings", "CUSTOM" to "Custom"),
                    onSelect = {
                        if (it == "BEST") appSettings.applyBestHdrPreset(display.hdrSdrRatio)
                        else appSettings.setHdrPresetMode(it)
                    },
                ))
            }
            if (enabled && preset == "CUSTOM") {
                add(Material3SettingsItem(
                    icon = MaterialSymbolIcon("wb_sunny", filled = true),
                    title = { Text("Peak Brightness") },
                    description = {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(String.format(Locale.US, "%.2fx display brightness", headroom))
                            InfinitySlider(
                                value = headroom.coerceIn(1.2f, maxHeadroom),
                                onValueChange = appSettings::setHdrPeakHeadroom,
                                valueRange = 1.2f..maxHeadroom,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                ))
                add(settingsChoiceItem(
                    title = "Look",
                    icon = MaterialSymbolIcon("tonality"),
                    value = toneMapping,
                    choices = listOf("NATURAL" to "Natural", "CINEMA" to "Cinema", "VIVID" to "Vivid"),
                    onSelect = appSettings::setHdrToneMapping,
                ))
                add(Material3SettingsItem(
                    icon = MaterialSymbolIcon("auto_awesome", filled = true),
                    title = { Text("Glow & Highlight Strength") },
                    description = {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${(glow * 100).toInt()}%")
                            InfinitySlider(
                                value = glow,
                                onValueChange = appSettings::setHdrGlowIntensity,
                                valueRange = 0f..1f,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                ))
                add(item(SettingItem(
                    MaterialSymbolIcon("subtitles", filled = lyricsAndBadges),
                    "HDR Lyrics & Badges",
                    "Brighten active lyrics and audio quality badges",
                    toggleState = lyricsAndBadges,
                    onToggleChange = appSettings::setHdrLyricsBadges,
                )))
                add(item(SettingItem(
                    MaterialSymbolIcon("palette", filled = wideColor),
                    "Wide Color (10/12-bit)",
                    "Use a wider color gamut on supported displays",
                    toggleState = wideColor,
                    onToggleChange = appSettings::setTwelveBitColorEnabled,
                )))
                if (wideColor) {
                    add(settingsChoiceItem(
                        title = "Color Space",
                        icon = MaterialSymbolIcon("color_lens"),
                        value = gamut,
                        choices = listOf("DISPLAY_P3" to "Display P3", "BT2020" to "BT.2020", "EXTENDED_SRGB" to "Extended sRGB"),
                        onSelect = appSettings::setTwelveBitColorGamut,
                    ))
                    add(item(SettingItem(
                        MaterialSymbolIcon("gradient", filled = dithering),
                        "Smooth Gradients",
                        "Reduce color banding in dark backgrounds",
                        toggleState = dithering,
                        onToggleChange = appSettings::setTwelveBitDithering,
                    )))
                }
            }
        },
    )
}
