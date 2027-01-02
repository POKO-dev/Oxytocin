---
description: Core product philosophy, visual/HDR/motion laws, architecture map, and workflow rules for Oxytocin.
---

# Oxytocin — Project Rules & Engineering Guide (`GEMINI.md`)

## 1. Identity & Baseline
- **App:** **Oxytocin** (`applicationId = "com.poko.infinityplayback"`, Kotlin namespace `chromahub.rhythm.app`), GPL-3.0-or-later Android local-first music player (`minSdk = 26`, `compileSdk = 37.2`, `targetSdk = 37`, baseline `v3.2.0` / `versionCode = 30200`).
- **Branding:** User-facing copy is **Oxytocin** everywhere (e.g., **Recap** instead of Rewind, **Dopamine Haptics** instead of Tactile Haptics, **Oxytocin** on idle widgets). Never surface legacy "Rhythm" branding or re-introduce removed Rhythm Material-3-Expressive / Tuner pages.
- **Sibling / Upstream Reference:** **Mochy Music** (`realidkroo/Mochy-Music`, or `/home/antigravity/Mochy-Music` when mounted) is **strictly read-only reference**. Preserve GPL-3.0 attribution when adapting algorithms, never modify Mochy files, and translate any UI ideas into Oxytocin's own Infinity glass, HDR, and motion language rather than copying foreign themes.

---

## 2. Working Philosophy (Non-Negotiable)
1. **Quality over speed — never rush.** Take the time to audit callers, callees, edge cases, and every visual state. Never ship half-baked, generic, or "AI-generated-looking" UI (flat boxes, uncalibrated gradients, clunky radio lists, or default Material 3 chrome).
2. **Preserve resting UI and existing animations.** Unless explicitly asked to redesign a surface, keep resting layouts, proportions, spring physics, and blur layers identical. After any edit, audit adjacent behaviors to confirm nothing regressed (e.g., lost directional motion blur, broken Haze backdrop capture, HDR color-space snap, or layout shift).
3. **Zero dead toggles or phantom search items.** Every setting exposed in UI or `SettingsSearch.kt` must be wired to real runtime behavior. When adding or removing an `AppSettings` key, update its backing preference, `StateFlow`, setter, backup/restore reload block in `AppSettings.kt`, and `SettingsSearch.kt` together.
4. **Experimental features are opt-in and zero-cost when off.** New experimental visuals or gestures default to `false` and must not alter resting appearance or add per-frame work when disabled.
5. **Plan before large changes.** For multi-file UI, audio, lyrics, or architectural work, audit read-only first and align on a clear plan when requested. Communicate concisely and plainly.

---

## 3. Git, Build & Device-Testing Workflow
- **Local-first — NEVER commit, tag, or push unless the user explicitly gives the word.** Keep work local until tested on device and approved.
- **No APK spam between intermediate steps.** During multi-step work, verify each step with fast Kotlin compile and unit-test tasks (`./gradlew compileGithubDebugKotlin testGithubDebugUnitTest`), and build **one** test APK at the end only when requested.
- **Never commit `.apk` files, build outputs, or temporary package-ID edits.**
- **Side-by-Side Test APK Recipe (when the user asks for a test APK):**
  1. Temporarily set a distinct test `applicationId` (e.g., `com.poko.infinityplayback.test...`) in `app/build.gradle.kts` — note that `defaultConfig` **and** both `fdroid` and `github` product flavors set `applicationId`, so update them consistently.
  2. Temporarily set `app_name` in `app/src/main/res/values/strings.xml` (e.g., `Oxytocin 3.2.1 Test`) so it is distinguishable alongside the production install.
  3. Build the arm64-v8a APK, then **immediately restore `app/build.gradle.kts` and `app/src/main/res/values/strings.xml`** and verify `git diff -- app/build.gradle.kts app/src/main/res/values/strings.xml` is empty.
- **Release CI Invariants (`.github/workflows/android.yml`):** Tag builds (`v*`) enforce `package: name='com.poko.infinityplayback'`, `v${versionName} == tag`, non-debuggable/non-testOnly flags, production signing certificate SHA-256, and extract release notes from the matching `## <versionName>` heading in `CHANGELOG.md`.

---

## 4. Hardware Target & 120 Hz Performance Laws
- **Reference Target:** **Snapdragon 8 Elite, 120 Hz LTPO OLED, HDR10+ / 12-bit wide-gamut panel.**
- **Never downgrade visual fidelity or frame rate as a shortcut.** Achieve locked 120 fps through clean architecture:
  - Gate hidden sheets and offscreen player layers via `PlayerSheetPerformancePolicies`.
  - Never read high-frequency state (playback clock, scroll pixel offset, drag progress, audio telemetry) directly in broad `@Composable` scopes; read them inside `graphicsLayer {}`, `drawWithContent {}`, `ColorProducer`, or `derivedStateOf` to avoid 10–60 Hz tree recompositions.
  - Stabilize lambdas passed to list rows and lyrics lines (`remember` / `rememberUpdatedState`).
  - Always respect `LocalOxytocinReducedMotion.current` when Android reduced-motion accessibility is active.
- **Haze & Backdrop Blur Rules (`dev.chrisbanes.haze`):**
  - **Never self-capture:** a `hazeChild` / `hazeBlur` must never sit inside its own `hazeSource` subtree.
  - Keep `hazeSource` containers mounted across state transitions so frosted glass never flashes opaque.
  - Never feed raw `TextureView` video directly into Haze without static artwork layered underneath (`CanvasArtworkPlayer` + `AppleMusicCanvasProvider` in-memory frame peek).

---

## 5. Visual Design, Enhanced Materials, HDR & Motion Laws

### Surfaces & Chrome
- **No flat Material 3 `TopAppBar`s:** Screens use floating headers with progressive scroll-edge blur (`OxytocinScreenHeader`, `OxytocinScrollBlurEdge`, `CollapsibleHeaderScreen`).
- **Use Infinity / Oxytocin primitives** (`shared/presentation/infinity/`):
  - Surfaces & cards: `InfinitySurface` (`InfinitySurfaceVariant`), `InfinitySectionCard`, `Material3SettingsGroup`.
  - Controls: `InfinityPillButton`, `InfinityIconButton`, `InfinitySegmentedRail` (inline multi-choice segments via `settingsChoiceItem` in `OxytocinSettingsKit.kt`), `InfinitySwitch`, `InfinitySlider`, `InfinitySpinner`.
  - Overlays: `OxytocinFrostedPopover` (live-anchored, scrollable, supports drag-across finger selection with `PopoverChoices` and haptics), `OxytocinAlertDialog`, `OxytocinInWindowSheet`, `RhythmAdaptiveModalSheet`.
- **Palettes & Fonts (`Theme.kt`):** Curated fixed palettes (**Dark**, **AMOLED**, **Light**, **Sakura Pink**) + selectable/custom fonts (**Plus Jakarta Sans** default). Dynamic Monet / custom-color-scheme theming is intentionally disabled (`LocalRhythmDynamicTheme = null`); do not add Monet controls.

### Enhanced Materials (`enhancedTexturesEnabled`)
- Every new or modified UI element **must look polished and bug-free with Enhanced Materials both ON and OFF**, and respect `LocalEnhancedTexturesScope` (`"ENTIRE_APP"` vs `"BOTTOM_BAR"`).
- Components:
  - `Modifier.oxytocinGlassSheen(...)`: specular rim + directional frost sheen (suppressible via `LocalOxytocinSuppressGlassReflections`).
  - `buttonGlow`: accent edge light on controls (active only when scope is `"ENTIRE_APP"`; sheet glow opt-in via `glowOnSheet`).
  - `infinityBlurEnabled` (live backdrop blur) & `progressiveScrollBlur` (scroll-edge blur).
  - **Pill Physics (`pillPhysicsEnabled`, `Modifier.oxytocinPillPhysics`):** Spring press compression + optical press bloom applies **ONLY to pills and small standalone buttons** — **NEVER** apply it to the bottom navigation dock or segmented-rail containers.

### Real Hardware HDR & Wide Color (`OxytocinHdrEngine.kt`)
- **True linear/extended color pipeline** (`ColorSpaces.ExtendedSrgb`, `LinearExtendedSrgb`, `DisplayP3`, `Bt2020`) driven by `LocalOxytocinHdrConfig.current` and live display headroom (`rememberLiveDisplayHdrInfo`). Never fake HDR with sRGB contrast/saturation boosts.
- **HDR Scopes:**
  - `"UI_ONLY"` (`hdr.uiHdrActive == true`, `hdr.sceneHdrActive == false`): elevates UI chrome, active lyrics, audio quality badges, glows, and glass rims while keeping album art and ambient backdrops SDR.
  - `"EVERYTHING"` (`hdr.sceneHdrActive == true`): full HDR across UI, ambient backdrops, spatial stage, and artwork.
- **Mandatory HDR Coding Rules:**
  - Use semantic `OxytocinHdrRole` exposures (`LYRIC_ACTIVE`, `LYRIC_GLOW`, `QUALITY_BADGE`, `ACCENT_CONTROL`, `UI_GLOW`, `GLASS_RIM`, `TEXT_EMPHASIS`, `AMBIENT_BACKDROP`).
  - In Now Playing, scope player headroom with `hdrConfig.forPlayerRendering()` and secondary labels with `Color.toPlayerSupportingText(hdrConfig)`.
  - **Gradient stops:** Always fade HDR colors toward `hdrColor.hdrTransparent()` (extended color space), never plain sRGB `Color.Transparent`.
  - **Color animations:** Always use `animateHdrColorOnChange` / `HdrColorVectorConverter` (keeps animated colors in `ExtendedSrgb` without mid-animation sRGB clamping).
  - **Blurred super-whites:** Roll off super-white luminance as blur radius grows (see `LyricsHdrTuning` in `OxytocinLyricsRenderer.kt`) so blurred highlights never blow out into adjacent elements.

### Motion & Haptics (`InfinityMotion.kt`)
- Shared-bounds physical mini-player <-> full-player morph (`RhythmPlayerSheet.kt`, `InfinityMiniPlayer.kt`, `MiniPlayerMotion.kt`).
- Velocity-driven directional motion blur via `OxytocinMotionBlurCache.directional(..., decal = true)` on Home <-> Library transitions (`LocalNavigation.kt`), floating dock pill travel, segmented rail lens & scroll (`segmentScrollMotionBlur`), and frosted popovers.
- Tactile ticks via `performInfinityHaptic(view, InfinityHapticKind.*)` (`TICK`, `CONFIRM`, `SEGMENT`, etc.).

---

## 6. Codebase Architecture Map (`v3.2.0`)

- **Active Player & Mini-Player:**
  - Active full player: `shared/presentation/screens/player/InfinityPlayerScreen.kt` (hosted in `RhythmPlayerSheet.kt`). Includes `immersivePlayerArtworkEnabled` (Now Playing setting, off by default), `connectedArtworkPullEnabled` (`OxytocinConnectedArtworkBridge.kt`, Labs, off by default), inline lyrics preview card + split **Full lyrics** / **Close** pill, and `OxytocinSpatialStageSheet.kt`.
  - Active mini-player: `InfinityMiniPlayer.kt` + `OxytocinMiniPlayerGlow.kt` (beat/BPM-reactive glow driven by `OxytocinAudioTelemetry.kt`) + `MiniPlayerTitleMode` (marquee scroll default, 2-line wrap optional).
  - *Pitfall:* Legacy `PlayerScreen.kt` and `ExpressiveMiniPlayer.kt` still exist in the tree — always verify changes target the active **Infinity** player/mini-player.
- **Lyrics Stack:**
  - Embedded tag reader & parser (Mochy port): `util/lyrics/MochyEmbeddedLyrics.kt`, `MochyEmbeddedLyricsFile.kt`, `MochyEmbeddedLyricsParser.kt`.
  - Clock & timeline: `shared/presentation/components/lyrics/MochyLyricsPlaybackClock.kt`, `MochyEmbeddedLyricsTimeline.kt`, `OxytocinLyricsCore.kt`.
  - Renderer & list: `OxytocinLyricsRenderer.kt` (`OxytocinLyricsGlowLine`, `KaraokeSweepText` drawing `steadyWrap.text` with theme letterSpacing, `LyricsHdrTuning`), `MochyInfinityLyrics.kt` (single `LyricsBackdropBlend`, monotonic `activeScrollToken`, `songId`-scoped keys, outro hold at `target == lines.size`, seek revision resync).
  - Format parsers & repository: `LyricsParser.kt`, `RhythmLyricsParser.kt`, `SemanticLyrics.kt`, `LyricsRepositoryDelegate.kt`, `MusicRepositoryImpl.kt` (duration/quality-scored per-recording matching; never cache negative "No lyrics found" results when offline or when providers are disabled), `OrphanedLyricsCleaner.kt`.
- **Audio & DSP:**
  - `MediaPlaybackService.kt` & `RhythmPlayerEngine.kt` (Media3/ExoPlayer; `audioEngineSoftwareEnabled == false` restores default platform decoders; `disabledDecoderExtensions` toggles `"ffmpeg"` and `"midi"` renderers).
  - `EqualizerScreen.kt` (interactive monotone-cubic response curve with 0 dB haptic detent, double-tap band reset, 25-tick rotary dials, AutoEQ & parametric preamp/fit info), `ViperSettingsScreen.kt` / `ViperParamRows.kt`, Dopamine Haptics.
- **Library, Detail & Navigation:**
  - `LocalNavigation.kt` (floating bottom dock + 120 Hz transition blur), `LibraryScreen.kt` (HorizontalPager-coupled `InfinitySegmentedRail` + separate trailing actions pill reachable via tap or `onScrubPastLast` glide, `ExplorerTabContent.kt`), `OxytocinDetailPage.kt` (`AlbumDetailScreen`, `ArtistDetailScreen`, `PlaylistDetailScreen`), `ArtistSeparator.kt` + `ArtistChooserBottomSheet.kt`, `AddToPlaylistScreen.kt`, `RhythmStatsScreen.kt`, Recap (`screens/rerhythm/`).
- **Settings & First-Run Setup:**
  - Preferences SSOT: `shared/data/model/AppSettings.kt`.
  - Settings UI: `SettingsScreen.kt` (4 sections: **Appearance**, **Audio & Lyrics**, **Library & Offline**, **System & Updates**), `OxytocinSettingsKit.kt` (`MaterialsSettings`, `HdrAppearanceSettings`, `settingsChoiceItem`, `OxytocinSettingsOption`), `ThemeCustomizationSettingsScreen.kt`, `PlayerCustomizationSettingsScreen.kt`, `MiniPlayerCustomizationSettingsScreen.kt`, `LyricsSettingsScreen.kt`, `PlaybackSettingsScreen.kt`, `ExperimentalFeaturesScreen.kt`, `AboutScreen.kt` (includes **Replay Setup**), `SettingsSearch.kt`.
  - *Shared-symbol pitfall:* Legacy `OnboardingScreen.kt` still references `ColorSourceDialog`, `LyricsSourceDialog`, `UpdateChannelDialog`, and mini-player sheets — always `rg` for callers before removing legacy helpers.
  - Active first-run setup: `OxytocinQuickSetupScreen.kt` (triggered via `PermissionHandler.kt` on `onboarding_completed`). Must always preserve: live `ContextCompat.checkSelfPermission`, empty-whitelist fallback to `MediaScanMode.BLACKLIST`, SAF `MediaScannerConnection.scanFile`, `requestFullMediaRescanOnNextLaunch`, and `musicViewModel.refreshLibrary(showMediaScanLoader = false, fullRescanReason = ...)`.
  - *Current v3.2.0 baseline note:* Settings currently uses grouped cards + inline `InfinitySegmentedRail` choices (live interactive Before/After visual preview cards and a Grid/List hub view are not yet implemented), and `OxytocinQuickSetupScreen.kt` is currently a logo-free 2-step flow (`Welcome` → `Music access`) without an Enhanced Materials / HDR live-preview step.

---

## 7. Pre-Handoff Verification Matrix
Before telling the user a change is ready:
1. **Compile & Unit Tests:** Run `./gradlew compileGithubDebugKotlin testGithubDebugUnitTest` (key suites: `MochyLyricsEngineTest`, `MochyEmbeddedPlaybackTest`, `LyricsPlaybackRegressionTest`, `LyricsProviderPolicyTest`, `OxytocinHdrEngineTest`, `AudioTelemetryGlowTimingTest`, `PlayerSheetPerformancePoliciesTest`, `ArtistSeparatorTest`).
2. **Visual & State Audit:** Verify touched UI across:
   - Enhanced Materials **ON** (`ENTIRE_APP` & `BOTTOM_BAR`) and **OFF**
   - Pill Physics **ON** and **OFF** (pills/small buttons only)
   - HDR **ON** (`UI_ONLY` & `EVERYTHING`, `BEST` & `CUSTOM`) and **OFF**, plus Wide Color
   - Dark, AMOLED, Light, and Sakura Pink themes
   - Reduced Motion **ON** and **OFF**
