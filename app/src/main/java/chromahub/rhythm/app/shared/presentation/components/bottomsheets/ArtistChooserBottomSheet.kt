/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.presentation.components.bottomsheets

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import chromahub.rhythm.app.R
import chromahub.rhythm.app.shared.data.model.Album
import chromahub.rhythm.app.shared.data.model.Artist
import chromahub.rhythm.app.shared.data.model.Song
import chromahub.rhythm.app.shared.presentation.components.icons.RhythmIcons
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurface
import chromahub.rhythm.app.shared.presentation.infinity.InfinitySurfaceVariant
import chromahub.rhythm.app.shared.presentation.infinity.InfinityTokens
import chromahub.rhythm.app.shared.presentation.infinity.LocalOxytocinHdrConfig
import chromahub.rhythm.app.shared.presentation.infinity.OxytocinHdrRole
import chromahub.rhythm.app.shared.presentation.infinity.infinityPress
import chromahub.rhythm.app.shared.presentation.infinity.oxytocinGlassSheen
import chromahub.rhythm.app.shared.presentation.infinity.toOxytocinHdrRole
import chromahub.rhythm.app.util.ArtistSeparator
import chromahub.rhythm.app.util.ImageUtils
import chromahub.rhythm.app.util.M3ImageUtils

/**
 * Resolves a real non-placeholder artwork URI for [artistName] from existing artist,
 * album, or song metadata before falling back to null.
 */
fun resolveRealArtistArtwork(
    artist: Artist?,
    albums: List<Album> = emptyList(),
    songs: List<Song> = emptyList(),
): Uri? {
    artist?.artworkUri?.takeUnless { ImageUtils.isGeneratedPlaceholderUri(it) }?.let { return it }
    val name = artist?.name?.trim().orEmpty()
    artist?.songs?.firstNotNullOfOrNull { s -> s.artworkUri?.takeUnless { ImageUtils.isGeneratedPlaceholderUri(it) } }?.let { return it }
    if (name.isNotBlank()) {
        albums.firstOrNull { album ->
            album.artworkUri != null &&
                !ImageUtils.isGeneratedPlaceholderUri(album.artworkUri) &&
                ArtistSeparator.splitCollaborationArtists(album.artist).any { it.equals(name, ignoreCase = true) }
        }?.artworkUri?.let { return it }
        songs.firstOrNull { song ->
            song.artworkUri != null &&
                !ImageUtils.isGeneratedPlaceholderUri(song.artworkUri) &&
                (ArtistSeparator.splitCollaborationArtists(song.artist).any { it.equals(name, ignoreCase = true) } ||
                    ArtistSeparator.splitCollaborationArtists(song.albumArtist).any { it.equals(name, ignoreCase = true) })
        }?.artworkUri?.let { return it }
    }
    return null
}

/**
 * Builds resolved [Artist] entries for every split collaboration artist in [rawArtist].
 */
fun resolveCollaborationArtistCandidates(
    rawArtist: String,
    artists: List<Artist>,
    albums: List<Album> = emptyList(),
    songs: List<Song> = emptyList(),
    userDelimiters: String = ArtistSeparator.DEFAULT_DELIMITERS,
    separatorEnabled: Boolean = true,
): List<Artist> {
    val names = ArtistSeparator.splitCollaborationArtists(rawArtist, userDelimiters, separatorEnabled)
    return names.map { name ->
        val matched = artists.firstOrNull { it.name.trim().equals(name.trim(), ignoreCase = true) }
        val resolvedArt = resolveRealArtistArtwork(
            artist = matched ?: Artist(id = name.trim(), name = name.trim()),
            albums = albums,
            songs = songs,
        )
        matched?.copy(artworkUri = resolvedArt ?: matched.artworkUri?.takeUnless { ImageUtils.isGeneratedPlaceholderUri(it) })
            ?: Artist(id = name.trim(), name = name.trim(), artworkUri = resolvedArt)
    }
}

/**
 * Oxytocin-styled modal sheet for choosing which individual artist to open when a track
 * credits multiple collaborators.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistChooserBottomSheet(
    candidateArtists: List<Artist>,
    onDismiss: () -> Unit,
    onArtistSelected: (Artist) -> Unit,
    haptic: androidx.compose.ui.hapticfeedback.HapticFeedback? = null,
    modifier: Modifier = Modifier,
    albums: List<Album> = emptyList(),
    songs: List<Song> = emptyList(),
    title: String? = null,
) {
    val context = LocalContext.current
    val palette = InfinityTokens.palette()
    val hdr = LocalOxytocinHdrConfig.current
    val listState = rememberLazyListState()
    val titleColor = if (hdr.uiHdrActive) {
        palette.foreground.toOxytocinHdrRole(OxytocinHdrRole.TEXT_EMPHASIS, hdr)
    } else palette.foreground

    RhythmAdaptiveModalSheet(
        onDismissRequest = onDismiss,
        modifier = modifier.fillMaxWidth(),
        lazyListState = listState,
        containerColor = palette.fallbackSheet,
        contentColor = palette.foreground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
        ) {
            Text(
                text = title ?: stringResource(R.string.playerscreen_select_artist),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = titleColor,
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
            )
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(
                    items = candidateArtists,
                    key = { "${it.id}_${it.name}" },
                ) { artist ->
                    val interactionSource = remember { MutableInteractionSource() }
                    val realArt = remember(artist, albums, songs) {
                        resolveRealArtistArtwork(artist, albums, songs)
                    }
                    val subtitle = remember(artist) {
                        buildList {
                            if (artist.numberOfTracks > 0) {
                                add("${artist.numberOfTracks} ${if (artist.numberOfTracks == 1) "track" else "tracks"}")
                            }
                            if (artist.numberOfAlbums > 0) {
                                add("${artist.numberOfAlbums} ${if (artist.numberOfAlbums == 1) "album" else "albums"}")
                            }
                        }.joinToString(" · ")
                    }
                    val rowShape = RoundedCornerShape(18.dp)
                    InfinitySurface(
                        variant = InfinitySurfaceVariant.CONTROL,
                        shape = rowShape,
                        borderWidth = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .oxytocinGlassSheen(shape = rowShape, subtle = true)
                            .infinityPress(interactionSource, pressedScale = 0.97f)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                            ) {
                                haptic?.let {
                                    chromahub.rhythm.app.util.HapticUtils.performHapticFeedback(
                                        context,
                                        it,
                                        chromahub.rhythm.app.util.HapticType.LIGHT,
                                    )
                                }
                                onDismiss()
                                onArtistSelected(artist)
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            M3ImageUtils.ArtistImage(
                                imageUrl = realArt,
                                artistName = artist.name,
                                shape = CircleShape,
                                applyExpressiveShape = false,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = artist.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = titleColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (subtitle.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.mutedForeground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier.size(28.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                chromahub.rhythm.app.shared.presentation.components.icons.Icon(
                                    imageVector = RhythmIcons.Forward,
                                    contentDescription = stringResource(R.string.playerscreen_open_artist),
                                    tint = palette.mutedForeground,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Renders an artist credit string where each individual collaborator is directly tappable
 * using [LinkAnnotation.Clickable] while preserving identical typography, color, and layout.
 */
@Composable
fun OxytocinTappableArtistText(
    rawArtist: String,
    style: TextStyle,
    color: Color,
    onArtistClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    userDelimiters: String = ArtistSeparator.DEFAULT_DELIMITERS,
    separatorEnabled: Boolean = true,
) {
    val spans = remember(rawArtist, userDelimiters, separatorEnabled) {
        ArtistSeparator.findCollaborationArtistSpans(rawArtist, userDelimiters, separatorEnabled)
    }
    if (spans.isEmpty()) {
        Text(
            text = rawArtist,
            style = style,
            color = color,
            textAlign = textAlign,
            maxLines = maxLines,
            overflow = overflow,
            modifier = modifier,
        )
        return
    }
    val linkStyles = remember(color) {
        TextLinkStyles(style = SpanStyle(color = color))
    }
    val annotated = remember(rawArtist, spans, linkStyles, onArtistClick) {
        buildAnnotatedString {
            var cursor = 0
            for (span in spans) {
                if (span.start > cursor) {
                    append(rawArtist.substring(cursor, span.start))
                }
                val artistTarget = span.name
                withLink(
                    LinkAnnotation.Clickable(
                        tag = "artist:$artistTarget",
                        styles = linkStyles,
                        linkInteractionListener = { onArtistClick(artistTarget) },
                    )
                ) {
                    append(rawArtist.substring(span.start, span.end))
                }
                cursor = span.end
            }
            if (cursor < rawArtist.length) {
                append(rawArtist.substring(cursor))
            }
        }
    }
    Text(
        text = annotated,
        style = style.copy(color = color),
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier,
    )
}
