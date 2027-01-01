# Changelog

## 3.2.0

Changes since [Oxytocin 3.1.0](https://github.com/POKO-dev/Oxytocin/releases/tag/v3.1.0).

### Lyrics

- Rebuilt embedded lyric playback in the Infinity player using Mochy Music’s tag reader, lyric parser, and timing rules. Word and syllable highlights follow the live player clock.
- Improved timing when seeking, pausing, resuming, and skipping tracks. Lyrics recover from seeks at the new playback position, and later lines continue scrolling normally.
- Improved auto-scroll for overlapping vocals, instrumental gaps, and the end of a track. Long lines keep more consistent wrapping as they come into focus, and upcoming lines stay softly blurred.
- Improved LRC, enhanced LRC, and TTML handling, including fractional timestamps, backing vocals, translations, and files that provide line timing only.
- Added an inline lyrics preview that takes the place of the title, artist, and quality badge while it’s open. The lyrics pill splits into a wider **Full lyrics** button and a smaller **Close** button on the right.
- Refined the full lyrics view with dedicated playback, display, and back-to-player controls. Tap-to-seek, text size, alignment, translations, romanization, and keeping the screen awake are available through lyrics settings.
- Improved online lyric matching by considering the recording’s duration and the quality of the available timing. Changing source preferences now refreshes the current song’s lyrics.
- Saved and downloaded lyrics are matched to the specific recording, so different versions of a song are less likely to share the wrong lyrics. User edits and timing adjustments are saved per recording.

Thanks to [Mochy Music](https://github.com/realidkroo/Mochy-Music) for the embedded lyrics and playback timing work.

### Now Playing and mini-player

- Reworked the transition between the mini-player and full player so their artwork and shape move together when you pull or tap. Fixed a crash that could occur while resizing the player during the transition.
- Long mini-player titles now scroll by default while the bar stays fixed. **Wrap long song titles** gives the title two lines if you prefer stationary text.
- Refined the optional mini-player glow so it responds to the beat with a softer pulse. It follows live beat detection or the track’s BPM when available and stays within the mini-player.
- Added **Immersive artwork blend** in Now Playing settings. It shows more of the cover and adapts the transition into the surrounding player to the edges of each image. It’s off by default.
- Added **Connected artwork pull-down** in Experimental Labs. It links the player cover with the Library artwork as you pull the player down. It’s off by default.

### HDR and motion

- Tuned HDR across Now Playing and the mini-player, including titles, supporting text, transport controls, the seek bar, quality badges, and glow. Highlights follow the display’s available brightness headroom.
- Tuned lyric text, blur, and bloom separately. Sung words keep their definition, supporting text stays readable, and blurred text sheds excess brightness before it spills into neighboring lines.
- Improved album-art transitions and the blend between animated or static artwork and the Library interface, including with HDR enabled.
- Added optional **Pill Physics** under Enhanced Materials. Supported pills and small controls respond to touches and drags with spring motion and a soft press highlight.
- Refined directional motion blur across Home, Library, Settings, and player transitions. Enhanced Materials also adds motion blur when swiping supported segmented controls. Motion continues to respect Android’s reduced-animation settings.

### Library and navigation

- Reworked Library tabs so the selection follows your swipe. Fixed an issue where the Songs tab could go blank when switching pages.
- Moved Library actions into a separate pill beside the tabs. Tap it to open the available sorting, view, and settings controls, or deliberately glide past the last tab to reach it.
- Updated sorting and other supported pop-ups to stay anchored as they move. Long lists scroll, and dragging across choices highlights the option under your finger.
- Kept the Library title and controls stable when switching into Explorer. Refined folder sorting and the transitions between Library views.
- Reworked album, artist, and playlist pages with shared artwork headers, more consistent play and shuffle controls, and clearer track lists. Album disc selection now uses inline segments.
- Improved handling of tracks with multiple artists. Collaborators can be opened individually from supported artist labels.
- Reworked **Add to Playlist** with a clearer search, selection count, select-all and deselect-all actions, and better empty states. Refined the Library’s multi-select controls.
- Updated floating headers and scroll blur across Library, search, detail pages, and settings.

### Settings and setup

- Reorganized Settings into a grouped list for Appearance, Audio & Lyrics, Library & Offline, and System & Updates. Common multi-choice settings use inline segments.
- Moved **HDR Display** and wide-color controls to **Appearance → Theme & Typography**. Playback settings now provide direct access to audio routing, ViPER, device capabilities, and Dopamine Haptics.
- Updated Settings search to open the correct screens and removed results for obsolete or duplicate controls.
- Simplified first-run setup to **Welcome** and **Music access**. You can scan all music folders or choose specific folders before the library scan starts.
- Fixed cases where a fresh install could finish setup with an empty library or start overlapping scans. **Replay Setup** is available under **About**.

### Audio and equalizer

- Rebuilt the equalizer around an interactive response graph. Drag directly on the curve, double-tap to reset a band, or use the rotary band controls for fine adjustment. The graph gives tactile feedback as you cross 0 dB.
- Reorganized built-in presets, AutoEQ profiles, and custom presets. Parametric controls show the active preamp and fit information when available.
- Refined the ViPER controls and the Spatial Stage panel. Playback settings make it clearer when the selected audio route disables effects.
- Fixed decoder selection so turning off the software audio engine restores Android’s default decoder selection. The individual FFmpeg and MIDI extension switches now take effect. Removed the obsolete standalone FLAC and Opus switches.

### Listening Stats, Recap, and widgets

- Reworked Listening Stats with updated listening-time summaries, activity charts, top tracks and artists, and clearer switching between time ranges.
- Renamed **Rewind** to **Recap** and refreshed the hub, stories, and save and share screens.
- Renamed **Tactile Haptics** to **Dopamine Haptics** and updated idle widget labels to use the Oxytocin name.

### Reliability

- Improved animated-cover handoff between Library and Now Playing. Cached artwork is reused when available, and static artwork covers gaps while an animation loads.
- Fixed cases where a canceled or interrupted library scan could leave the refresh indicator running. Library cleanup now keeps saved lyrics associated with recordings still in your library.
- Reduced unnecessary rendering work from hidden player content, pop-ups, and blur layers. Improved compatibility of motion-blur effects on older Android versions.
