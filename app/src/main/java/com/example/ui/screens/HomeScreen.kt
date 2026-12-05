package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FolderSummary
import com.example.data.model.MediaItemModel
import com.example.data.model.PlaylistWithCount
import com.example.data.model.StorageOverview
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.MediaThumbnailBox
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPill
import com.example.ui.theme.LiquidGlassSurface
import com.example.ui.theme.LocalGlassPalette
import com.example.util.Formatters

@Composable
fun HomeScreen(
    videos: List<MediaItemModel>,
    audioTracks: List<MediaItemModel>,
    continueWatching: List<MediaItemModel>,
    recentlyPlayed: List<MediaItemModel>,
    recentlyAdded: List<MediaItemModel>,
    favorites: List<MediaItemModel>,
    folders: List<FolderSummary>,
    playlists: List<PlaylistWithCount>,
    hasMediaPermission: Boolean = true,
    onRequestMediaPermission: () -> Unit = {},
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAllVideos: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onCreatePlaylist: () -> Unit,
    onOpenNetworkDialog: () -> Unit,
    onImportVideos: () -> Unit,
    onAddFolder: () -> Unit,
    onOpenVault: () -> Unit,
    onClearHistory: () -> Unit,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onPlayAudio: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onFolderClick: (FolderSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 140.dp)
    ) {
        // Top Brand Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidGlassSurface(
                        modifier = Modifier.size(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        elevation = 8.dp,
                        highlightAccent = true
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.free_video_icon),
                            contentDescription = "FREE VIDEO Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.app_title),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Search,
                        contentDescription = "Search",
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("home_search_button")
                    )
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    )
                }
            }
        }

        // Quick Actions Liquid Glass Bar
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    LiquidGlassPill(
                        text = stringResource(R.string.import_media),
                        icon = Icons.Rounded.VideoLibrary,
                        selected = true,
                        onClick = onImportVideos,
                        modifier = Modifier.testTag("home_import_button")
                    )
                }
                item {
                    LiquidGlassPill(
                        text = stringResource(R.string.add_folder),
                        icon = Icons.Rounded.CreateNewFolder,
                        onClick = onAddFolder,
                        modifier = Modifier.testTag("home_add_folder_button")
                    )
                }
                item {
                    LiquidGlassPill(
                        text = stringResource(R.string.network_stream),
                        icon = Icons.Rounded.Language,
                        onClick = onOpenNetworkDialog,
                        modifier = Modifier.testTag("home_network_button")
                    )
                }
                item {
                    LiquidGlassPill(
                        text = stringResource(R.string.private_vault),
                        icon = Icons.Rounded.Lock,
                        onClick = onOpenVault,
                        modifier = Modifier.testTag("home_vault_button")
                    )
                }
            }
        }

        // Hero Banner / Continue Watching Spotlight
        item {
            if (continueWatching.isNotEmpty()) {
                val hero = continueWatching.first()
                SectionHeader(title = stringResource(R.string.continue_watching))
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("continue_watching_hero"),
                    shape = RoundedCornerShape(26.dp),
                    elevation = 14.dp,
                    highlightAccent = true,
                    onClick = { onPlayVideo(hero, continueWatching) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MediaThumbnailBox(
                            item = hero,
                            modifier = Modifier
                                .width(136.dp)
                                .aspectRatio(16f / 10f)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "RESUME PLAYBACK",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = hero.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${Formatters.formatDuration(hero.lastPositionMs)} of ${Formatters.formatDuration(hero.durationMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(palette.accent)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Resume", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                }
                            }
                        }
                    }
                }
            } else if (videos.isEmpty() && audioTracks.isEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                GlassEmptyState(
                    icon = Icons.Rounded.PlayArrow,
                    title = "Welcome to FREE VIDEO",
                    subtitle = if (hasMediaPermission) {
                        "No local videos or audio files found yet. Add a folder or play an HTTP/HTTPS stream."
                    } else {
                        "Allow media access so FREE VIDEO automatically displays all videos and audio on your device."
                    },
                    primaryLabel = if (hasMediaPermission) stringResource(R.string.import_media) else "Allow Media Access",
                    onPrimaryClick = if (hasMediaPermission) onImportVideos else onRequestMediaPermission,
                    secondaryLabel = stringResource(R.string.add_folder),
                    onSecondaryClick = onAddFolder
                )
            }
        }

        // Continue Watching Carousel (if > 1)
        if (continueWatching.size > 1) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(continueWatching.drop(1), key = { "cw_${it.uri}" }) { item ->
                        HorizontalMediaCard(item = item, onClick = { onPlayVideo(item, continueWatching) })
                    }
                }
            }
        }

        // Recently Played
        if (recentlyPlayed.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.recently_played), style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    }
                    TextButton(onClick = onClearHistory) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.clear_history), color = palette.textMuted, style = MaterialTheme.typography.labelMedium)
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(recentlyPlayed, key = { "rp_${it.uri}" }) { item ->
                        HorizontalMediaCard(
                            item = item,
                            onClick = {
                                if (item.mediaType == com.example.data.model.MediaType.AUDIO) {
                                    onPlayAudio(item, audioTracks.ifEmpty { listOf(item) })
                                } else {
                                    onPlayVideo(item, videos.ifEmpty { listOf(item) })
                                }
                            }
                        )
                    }
                }
            }
        }

        // All Videos Preview Carousel (auto-discovered device videos)
        item {
            SectionHeader(
                title = "${stringResource(R.string.all_videos)} (${videos.size})",
                actionLabel = when {
                    videos.isNotEmpty() -> "See All"
                    !hasMediaPermission -> "Allow Access"
                    else -> stringResource(R.string.import_media)
                },
                onActionClick = when {
                    videos.isNotEmpty() -> onOpenAllVideos
                    !hasMediaPermission -> onRequestMediaPermission
                    else -> onImportVideos
                }
            )
            if (videos.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(videos, key = { "av_${it.uri}" }) { video ->
                        HorizontalMediaCard(item = video, onClick = { onPlayVideo(video, videos) })
                    }
                }
            }
        }

        // Video Folders Carousel
        item {
            SectionHeader(
                title = "${stringResource(R.string.video_folders)} (${folders.size})",
                actionLabel = if (folders.isNotEmpty()) "Browse" else stringResource(R.string.add_folder),
                onActionClick = if (folders.isNotEmpty()) onOpenFolders else onAddFolder
            )
            if (folders.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(folders, key = { it.id }) { folder ->
                        LiquidGlassSurface(
                            modifier = Modifier
                                .width(164.dp)
                                .clickable { onFolderClick(folder) },
                            shape = RoundedCornerShape(20.dp),
                            elevation = 6.dp
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = palette.accent)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${folder.itemCount} items • ${Formatters.formatFileSize(folder.totalSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Music & Audio Section
        item {
            SectionHeader(
                title = "${stringResource(R.string.music_and_audio)} (${audioTracks.size})",
                actionLabel = "Open Music",
                onActionClick = onOpenMusic
            )
            if (audioTracks.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(audioTracks, key = { "au_${it.uri}" }) { track ->
                        LiquidGlassSurface(
                            modifier = Modifier.width(150.dp),
                            shape = RoundedCornerShape(20.dp),
                            onClick = { onPlayAudio(track, audioTracks) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(palette.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = palette.accent)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    track.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    Formatters.formatDuration(track.durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // Favorite Videos
        if (favorites.isNotEmpty()) {
            item {
                SectionHeader(title = "${stringResource(R.string.favorite_videos)} (${favorites.size})")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(favorites, key = { "fav_${it.uri}" }) { fav ->
                        HorizontalMediaCard(item = fav, onClick = { onPlayVideo(fav, favorites) })
                    }
                }
            }
        }

        // Playlists Section
        item {
            SectionHeader(
                title = "${stringResource(R.string.playlists)} (${playlists.size})",
                actionLabel = "+ New",
                onActionClick = onCreatePlaylist
            )
            if (playlists.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(playlists, key = { "pl_${it.id}" }) { pl ->
                        LiquidGlassSurface(
                            modifier = Modifier.width(172.dp),
                            shape = RoundedCornerShape(20.dp),
                            onClick = { onOpenPlaylist(pl.id) }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Icon(Icons.Rounded.PlaylistPlay, contentDescription = null, tint = palette.accent, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(pl.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${pl.itemCount} items • ${Formatters.formatDuration(pl.totalDurationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recently Added Media
        if (recentlyAdded.isNotEmpty()) {
            item {
                SectionHeader(title = stringResource(R.string.recently_added))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(recentlyAdded, key = { "ra_${it.uri}" }) { item ->
                        HorizontalMediaCard(
                            item = item,
                            onClick = {
                                if (item.mediaType == com.example.data.model.MediaType.AUDIO) {
                                    onPlayAudio(item, audioTracks.ifEmpty { listOf(item) })
                                } else {
                                    onPlayVideo(item, videos.ifEmpty { listOf(item) })
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalMediaCard(
    item: MediaItemModel,
    onClick: () -> Unit
) {
    val palette = LocalGlassPalette.current
    LiquidGlassSurface(
        modifier = Modifier.width(184.dp),
        shape = RoundedCornerShape(20.dp),
        elevation = 6.dp,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            MediaThumbnailBox(
                item = item,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.folderName,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StorageInfoGlassCard(
    overview: StorageOverview,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val usedBytes = (overview.totalDeviceBytes - overview.freeDeviceBytes).coerceAtLeast(0L)
    val usedFraction = if (overview.totalDeviceBytes > 0L) {
        (usedBytes.toFloat() / overview.totalDeviceBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f

    LiquidGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        elevation = 8.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Storage, contentDescription = null, tint = palette.accent)
                    Text("Device & Library Storage", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                }
                Text(
                    "${Formatters.formatFileSize(overview.freeDeviceBytes)} free",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { usedFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = palette.accent,
                trackColor = palette.glassBorderStart.copy(alpha = 0.25f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StorageStatPill("Videos", Formatters.formatFileSize(overview.videoLibraryBytes))
                StorageStatPill("Audio", Formatters.formatFileSize(overview.audioLibraryBytes))
                StorageStatPill("Vault", Formatters.formatFileSize(overview.vaultBytes))
                StorageStatPill("Cache", Formatters.formatFileSize(overview.cacheBytes))
            }
        }
    }
}

@Composable
private fun StorageStatPill(label: String, value: String) {
    val palette = LocalGlassPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
    }
}
