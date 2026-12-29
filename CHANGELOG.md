# Changelog

## 3.1.1 WIP (since v3.1.0 / `bcb35638`)

Work-in-progress checkpoint. Matches the tested side-by-side APK `Oxytocin-3.1.1-test-arm64-v8a.apk`
(package `com.poko.infinityplayback.test311`, SHA-256 `fee3adbf52e907e6e16f898a5abbf1097eaaf6ed47d0d2d43ea51fb302f15747`; the APK is not committed).
Not released or tagged. Lyrics are still known-broken (see `docs/CODEX_HANDOFF_3.1.1.md`).

### Player / Motion / Visuals
- Physical shared-bounds mini-player -> full-player morph (`RhythmPlayerSheet`, `InfinityMiniPlayer`, `MiniPlayerMotion`, `InfinityPlayerScreen`).
- Soft beat-reactive mini-player glow with text contrast (`OxytocinMiniPlayerGlow`).
- Optional Pill Physics toggle under Enhanced Textures (`pillPhysicsEnabled`; pills and small buttons only, not the bottom bar or segments).
- Mochy-based lyrics renderer (`MochyInfinityLyrics`, `OxytocinLyricsCore`, `OxytocinLyricsRenderer`): back-to-player in lyrics, top queue pill, lyrics controls panel, immersive fullscreen lyrics.
- Experimental Connected Artwork Pull-Down toggle (off by default, in Labs; `connectedArtworkPullEnabled`, `OxytocinConnectedArtworkBridge`).
- Restored the v3.1.0 bottom-bar blur and 120 fps blur/text-blur Home <-> Library transitions.
- Unified floating headers with progressive scroll blur, no flat top bars (`OxytocinScreenHeader`, `OxytocinScrollBlurEdge`, `CollapsibleHeader`).
- Haze self-capture / persistent hazeSource fixes; `InfinitySpinner` loaders.

### Library / Detail / Audio
- Library top artwork layering fixes (static under animated canvas, no TextureView in Haze, in-memory canvas peek, smoother HDR/dark fade).
- `InfinitySegmentedRail` driven by the HorizontalPager; Songs tab no longer blanks.
- Fresh-install Quick Setup scan fix.
- Library options tray/popovers with motion blur, pill physics and sort-menu focus-pull.
- Multi-artist splitting (`ArtistSeparator` + tests), per-artist navigation, `ArtistChooserBottomSheet`.
- Rebuilt Artists / Albums / Playlists via `OxytocinDetailPage`; `AddToPlaylistScreen` fixes; M3 button cleanup.
- Rebuilt Equalizer: monotone-cubic curve, touch/drag, double-tap reset, +/-0.45 dB detent, 25-tick rotary dials.
- Rebuilt `RhythmStatsScreen` and `ReRhythmHub`; ViPER / multi-selection polish; Settings scroll-blur header fixes.
- `PlayerSheetPerformancePolicies` + test.
