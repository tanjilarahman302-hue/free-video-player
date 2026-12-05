package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.MediaItemModel
import com.example.data.model.PlaylistWithCount
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.MediaCardAction
import com.example.ui.components.MediaItemOverflowMenu
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPill
import com.example.ui.theme.LiquidGlassSurface
import com.example.ui.theme.LocalGlassPalette
import com.example.util.Formatters

private enum class MusicTab { ALL, FAVORITES, PLAYLISTS }

@Composable
fun MusicScreen(
    tracks: List<MediaItemModel>,
    currentPlayingUri: String?,
    playlists: List<PlaylistWithCount> = emptyList(),
    hasMediaPermission: Boolean = true,
    onRequestMediaPermission: () -> Unit = {},
    onImportAudio: () -> Unit,
    onPlayTrack: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onShufflePlay: (List<MediaItemModel>) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onMenuAction: (MediaItemModel, MediaCardAction) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenPlaylist: (Long) -> Unit = {},
    onCreatePlaylist: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(MusicTab.ALL) }

    val displayed = remember(tracks, selectedTab) {
        if (selectedTab == MusicTab.FAVORITES) tracks.filter { it.isFavorite } else tracks
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (selectedTab == MusicTab.PLAYLISTS) {
                    "${stringResource(R.string.playlists)} (${playlists.size})"
                } else {
                    "${stringResource(R.string.nav_music)} (${displayed.size})"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidGlassIconButton(
                    icon = Icons.Rounded.Equalizer,
                    contentDescription = stringResource(R.string.equalizer),
                    onClick = onOpenEqualizer
                )
                LiquidGlassIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Import Audio",
                    onClick = onImportAudio,
                    highlighted = true,
                    modifier = Modifier.testTag("music_import_button")
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                LiquidGlassPill(
                    text = "All Tracks",
                    selected = selectedTab == MusicTab.ALL,
                    onClick = { selectedTab = MusicTab.ALL }
                )
            }
            item {
                LiquidGlassPill(
                    text = "Favorites",
                    icon = Icons.Rounded.Favorite,
                    selected = selectedTab == MusicTab.FAVORITES,
                    onClick = { selectedTab = MusicTab.FAVORITES }
                )
            }
            item {
                LiquidGlassPill(
                    text = stringResource(R.string.playlists),
                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    selected = selectedTab == MusicTab.PLAYLISTS,
                    onClick = { selectedTab = MusicTab.PLAYLISTS },
                    modifier = Modifier.testTag("music_playlists_pill")
                )
            }
            if (selectedTab == MusicTab.PLAYLISTS) {
                item {
                    LiquidGlassPill(
                        text = "New Playlist",
                        icon = Icons.Rounded.Add,
                        onClick = onCreatePlaylist,
                        modifier = Modifier.testTag("music_new_playlist_pill")
                    )
                }
            } else if (displayed.isNotEmpty()) {
                item {
                    LiquidGlassPill(
                        text = "Shuffle",
                        icon = Icons.Rounded.Shuffle,
                        onClick = { onShufflePlay(displayed) }
                    )
                }
            }
        }

        if (selectedTab == MusicTab.PLAYLISTS) {
            if (playlists.isEmpty()) {
                Spacer(Modifier.height(16.dp))
                GlassEmptyState(
                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    title = "No Playlists Yet",
                    subtitle = "Create playlists or add songs and videos from any menu.",
                    primaryLabel = "Create Playlist",
                    onPrimaryClick = onCreatePlaylist
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 140.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(playlists, key = { "music_pl_${it.id}" }) { pl ->
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            onClick = { onOpenPlaylist(pl.id) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(palette.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                        contentDescription = null,
                                        tint = palette.accent
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pl.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pl.itemCount} items • ${Formatters.formatDuration(pl.totalDurationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Open playlist",
                                    tint = palette.textMuted
                                )
                            }
                        }
                    }
                }
            }
        } else if (displayed.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            GlassEmptyState(
                icon = Icons.Rounded.MusicNote,
                title = "No Audio Tracks Yet",
                subtitle = if (hasMediaPermission) {
                    "Supports MP3, AAC, WAV, FLAC, M4A, OGG & OPUS with background playback, lock-screen controls & hardware equalizer."
                } else {
                    "Allow audio access so FREE VIDEO automatically lists all songs and audio files from your phone."
                },
                primaryLabel = if (hasMediaPermission) "Import Audio Files" else "Allow Audio Access",
                onPrimaryClick = if (hasMediaPermission) onImportAudio else onRequestMediaPermission
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 140.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(displayed, key = { it.uri }) { track ->
                    val isActive = track.uri == currentPlayingUri
                    var artFailed by remember(track.uri, track.artworkUri) { mutableStateOf(false) }
                    var menuExpanded by remember { mutableStateOf(false) }

                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        highlightAccent = isActive,
                        onClick = { onPlayTrack(track, displayed) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) palette.accent else palette.accentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!track.artworkUri.isNullOrBlank() && !artFailed) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(Uri.parse(track.artworkUri))
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = track.title,
                                        contentScale = ContentScale.Crop,
                                        onError = { artFailed = true },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isActive) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = if (isActive) Color.White else palette.accent
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    track.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    buildString {
                                        append(track.artist.ifBlank { track.folderName })
                                        if (track.durationMs > 0L) append(" • ${Formatters.formatDuration(track.durationMs)}")
                                        if (track.sizeBytes > 0L) append(" • ${Formatters.formatFileSize(track.sizeBytes)}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onToggleFavorite(track) }) {
                                Icon(
                                    imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    tint = if (track.isFavorite) palette.accent else palette.textMuted
                                )
                            }
                            IconButton(onClick = { onPlayTrack(track, displayed) }) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play",
                                    tint = palette.accent
                                )
                            }
                            Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "More options",
                                        tint = palette.textMuted
                                    )
                                }
                                MediaItemOverflowMenu(
                                    expanded = menuExpanded,
                                    item = track,
                                    onDismiss = { menuExpanded = false },
                                    onAction = { action ->
                                        menuExpanded = false
                                        onMenuAction(track, action)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
