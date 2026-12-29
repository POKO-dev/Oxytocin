# Codex Handoff — Oxytocin 3.1.1

Repo state = tested build checkpoint (see `CHANGELOG.md`). Three workstreams remain.

## Ground rules
- Target: Snapdragon 8 Elite, 120 Hz, HDR10+/12-bit. Never downgrade fidelity.
- Keep resting UI and existing animations identical; only fix/add.
- HDR via `OxytocinHdrConfig` everywhere; respect Enhanced Textures on/off.
- Pill physics only on pills/small buttons. No flat M3 top bars.
- `/home/antigravity/Mochy-Music` (or upstream Mochy) is reference only; never modify.
- Do not tag or push releases until the user has tested.
- Side-by-side test APK: package `com.poko.infinityplayback.test311`, name `Oxytocin 3.1.1 Test`. Temporarily edit `app/build.gradle.kts` and `strings.xml`, and restore both afterwards.

## 1. Lyrics (very broken) — root causes and fixes
1. `OxytocinLyricsRenderer.kt` ~L787-791 `KaraokeSweepText`: sets `letterSpacing = Unspecified` (theme headlineSmall is -0.25sp) and draws raw `leadText` instead of `steadyWrap.text`, so row height jumps on activate. Keep the theme letterSpacing and draw `steadyWrap.text`.
2. `MochyInfinityLyrics.kt` ~L331-339, 456-477, 543-551: `edgeBlend` vs `blend` applies `lyricsEdgeFade` outside each row's graphicsLayer. That clips the 1.06 scale, 10dp bleed and blur halo, and HDR luminance pops. Use a single `blend` and a list-level DstIn fade. `useSoftLight` (`InfinityPlayerScreen.kt` ~L1221, threshold 0.14) is false on most covers/HDR; raise the threshold to >0.24. Use `CompositingStrategy.ModulateAlpha` during the lyrics AnimatedContent transitions (`RhythmPlayerSheet.kt` ~L661-694).
3. `MochyInfinityLyrics.kt` ~L224, 238-240, 267-324: `autoScrollCount` decrement races with `collectLatest`, so `followPlayback=false` for 3.5 s on fast verses. Use a monotonic token.
4. Outro whip-scroll: `target !in lines.indices` scrolls to 0 when `target == lines.size`. Also fix the initial snap on async load, and scope item keys by songId.
5. Seek/clock: tap-to-seek snaps back (`CLOCK_SNAP_MS` 250). Use a ~450 ms hold window and a `snapToLyricTime` that does not double-count `lyricsTimeOffset`. Fix track-skip poisoning (`InfinityPlayerScreen.kt` ~L479-481: `resetForTrackChange(0L)`). Add an `externalSeekSignal` from the seekbar.
6. Parsers/data:
   - `RhythmLyricsParser.kt` ~L211-230, 412-414 turns `background=true` into TRANSLATION.
   - Unchecked `substring(prevTrimmedEnd+1, trimmedStart)` at `RhythmLyricsParser.kt` ~L832 and `LyricsParser.kt` ~L585.
   - `SemanticLyrics.kt` ~L639-657: `0uL-1uL` underflow, and same-timestamp words are dropped.
   - `OxytocinLyricsCore.kt` ~L412-478 `normalizeEnhancedLine` clamps overlapping duet endtimes.
   - No TTML branch in `parseRaw`.
   - `isUnsynced` is false for 1-line lyrics.
   - Parenthetical-only lines like `(Ooh)` collapse to 0px (`BackingVocalLine`, `rememberBackingExpand`).
   - `partitionWords` drops tokens straddling brackets (`you(oh)`).
   - `MusicRepositoryImpl.kt` ~L4557-4691 caches "No lyrics found" even when offline or APIs are disabled, hardcodes `"APPLE_MUSIC"`, and has a dead `lyricallyBackup`.
   - `MusicViewModel.kt` ~L8605-8645: `clearLyricsCacheAndRefetch` race.
   - `OxytocinHdrEngine.kt` ~L550: converter flips Srgb/ExtendedSrgb mid-animation.
7. UI:
   - Add a `BackHandler` for the plain lyrics view (Back currently leaves `showLyricsView=true`).
   - The alignment tile cycles AUTO->START, so the first tap does nothing. Cycle AUTO->CENTER (`InfinityPlayerScreen.kt` ~L2148-2171).
   - Wire `keepScreenOnLyrics` and `tapLyricsToSeek` in Infinity.
   - Fix 10 Hz recomposition caused by unstable lambdas.
   - `PlayerInlineLyricsPeekCard` (~L2692+): duplicate line 0 in the intro, stale 0 ms flash, no loading state, drag not consumed.

Compile pitfalls: `RhythmLyricsLine` fields are `text: List<RhythmLyricsWord>?`, `timestamp`, `endtime`, `background: Boolean?`, `backgroundText`, `oppositeTurn`, `voiceTag` (not `.words`/`.lineTimestamp`). `InfinitySpinner` takes `modifier`, not `size`.

## 2. Settings — audit, cleanup, redesign with live before/after previews
- Remove dead screens and routes: `RhythmThemesSettingsScreen.kt`, `ExpressiveShapesSettingsScreen.kt`, `Screen.TunerRhythmThemes/TunerExpressiveShapes` (`LocalNavigation.kt`), and `onNavigateToRhythmThemes` (`ThemeCustomizationSettingsScreen.kt`, `SettingsScreen.kt`). Keep `ColorSourceDialog`, `LyricsSourceDialog` and `UpdateChannelDialog`; legacy `OnboardingScreen.kt` still imports them.
- Remove dead toggles, which have no readers:
  - `PlayerCustomizationSettingsScreen`: ~85% dead. Keep appleCanvasEnabled, appleCanvasNetworkMode and playerShowAudioQualityBadges.
  - `LyricsSettingsScreen`: tapLyricsToFullScreen, showLyricsBackgroundArtwork, autoHideLyricsControls, playerLyricsTransition, lyricBold, lyricNoAnimation, lyricsWordDisplayStyle. Wire keepScreenOnLyrics and tapLyricsToSeek instead.
  - `GesturesSettingsScreen`: gesturePlayerSwipeUpQueue, gestureArtworkDoubleTap/SingleTap, duplicate lyrics toggles.
  - Home header block (headerCollapseBehavior, homeHeaderDisplayMode, homeAppIconVisibility); Library albumHideAbout and duplicate bottomNavIconOnly; Labs enableAlbumEditing, forcePlayerCompactMode and audioDeviceLoggingEnabled; Notifications useCustomNotification and showCodecNotifications.
  - Dynamic color/colorSource/themeIntensity/rhythmThemes/expressiveShapes keys are dead (Theme.kt hardcodes palettes).
- Fix broken switches: `audioEngineSoftwareEnabled` is never read by `RhythmPlayerEngine.kt` (mediaCodecSelector ~L570-589; return default decoders when off). The per-extension `disabledDecoderExtensions` is ignored; only the master is read (~L739).
- De-duplicate cross-screen settings (bottomNavIconOnly, mini-player swipes, keepShuffleOnSelection, stopPlaybackOnAppClose, NativeCapabilities link, bluetoothLyrics/broadcastStatus). Clean ~25 phantom and mis-routed `SettingsSearch.kt` items.
- Promote ViPER, audio routing and haptics out of Labs; move HDR/12-bit to Appearance.
- Redesign: add `OxytocinSettingsKit.kt` and `OxytocinSettingsPreviews.kt`. Previews are live, use the real engine, and show Before/After for Enhanced Materials, HDR, typography, lyrics, mini-player/dock, swipe row and crossfade. Add a Grid/List hub and nested sub-option pill clusters. Reference Mochy's `ui/screens/settings/` (SettingsGridView, SubSettingsScaffold, SettingsGroup, AudioLabKit, Customisation*Previews). Zero bugs, same animation philosophy.

## 3. Setup flow
Rework `OxytocinQuickSetupScreen.kt`: no logo (remove the white `ic_launcher_foreground` box), 4 steps:
1. Welcome.
2. Music access and folders/filters.
3. Enhanced Materials with live before/after previews and nested sub-toggles (`enhancedTexturesEnabled`, `enhancedTexturesScope`, `buttonGlow`, `pillPhysicsEnabled`, `miniPlayerGlow`).
4. HDR display (`rememberLiveDisplayHdrInfo`, `experimentalHdrEnabled`, `hdrScope`, `applyBestHdrPreset`) and Start Listening.

Remove the "Extended Setup" button. Add "Replay Setup" in About (`resetOnboardingTourState(); setOnboardingCompleted(false)`).

Must preserve: live `ContextCompat.checkSelfPermission`; `finishQuickSetup` (empty whitelist -> `MediaScanMode.BLACKLIST`, `refreshLibrary(showMediaScanLoader=false, fullRescanReason=reason)`, `onFinish()` -> `completeOnboardingNow()`); SAF `MediaScannerConnection.scanFile`; `requestFullMediaRescanOnNextLaunch`. The entry point is `PermissionHandler.kt` (`onboarding_completed`), and `OnboardingScreen.kt` ~L452-459 renders QuickSetup.

## Verification checklist
- `./gradlew :app:compileDebugKotlin` and unit tests (including `MochyLyricsEngineTest` and `RhythmLyricsEntityDecodeTest`).
- Lyrics on word-synced, line-synced, unsynced, TTML, duet and background-vocal tracks, with HDR and non-HDR covers, plus tap-seek and track-skip.
- Fresh-install setup scan; settings previews with Enhanced Textures on and off.
- `build.gradle.kts` / `strings.xml` restored to the official package and name.
