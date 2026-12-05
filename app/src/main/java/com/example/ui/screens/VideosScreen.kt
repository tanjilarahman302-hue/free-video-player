package com.example.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LayoutMode
import com.example.data.model.MediaItemModel
import com.example.data.model.SortField
import com.example.data.model.SortOrder
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassMediaListRow
import com.example.ui.components.GlassVideoGridCard
import com.example.ui.components.MediaCardAction
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPill
import com.example.ui.theme.LiquidGlassSurface
import com.example.ui.theme.LocalGlassPalette
import com.example.util.Formatters

@Composable
fun VideosScreen(
    videos: List<MediaItemModel>,
    layoutMode: LayoutMode,
    sortField: SortField,
    sortOrder: SortOrder,
    searchQuery: String,
    selectedUris: Set<String>,
    isScanning: Boolean,
    hasMediaPermission: Boolean = true,
    onRequestMediaPermission: () -> Unit = {},
    onSearchChange: (String) -> Unit,
    onToggleLayout: () -> Unit,
    onSortChange: (SortField, SortOrder) -> Unit,
    onRefresh: () -> Unit,
    onImportVideos: () -> Unit,
    onOpenNetworkStream: () -> Unit,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: (List<MediaItemModel>) -> Unit,
    onClearSelection: () -> Unit,
    onFavorite: (MediaItemModel) -> Unit,
    onBulkFavorite: (List<MediaItemModel>) -> Unit,
    onBulkPlaylist: (List<MediaItemModel>) -> Unit,
    onBulkShare: (List<MediaItemModel>) -> Unit,
    onBulkVault: (List<MediaItemModel>) -> Unit,
    onBulkDelete: (List<MediaItemModel>) -> Unit,
    onSingleMenuAction: (MediaItemModel, MediaCardAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val filtered = remember(videos, searchQuery) {
        if (searchQuery.isBlank()) videos
        else videos.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.folderName.contains(searchQuery, ignoreCase = true)
        }
    }
    val selectionMode = selectedUris.isNotEmpty()
    val selectedItems = remember(filtered, selectedUris) {
        filtered.filter { it.uri in selectedUris }
    }
    val groupedVideos = remember(filtered) {
        filtered.groupBy { Formatters.formatDateGroupHeader(it.dateAddedSec) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (selectionMode) "${selectedUris.size} selected" else "${stringResource(R.string.nav_videos)} (${filtered.size})",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (selectionMode) {
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.SelectAll,
                        contentDescription = stringResource(R.string.select_all),
                        onClick = { onSelectAll(filtered) }
                    )
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Clear selection",
                        onClick = onClearSelection
                    )
                } else {
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Import Videos",
                        onClick = onImportVideos,
                        highlighted = true,
                        modifier = Modifier.testTag("videos_import_button")
                    )
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Language,
                        contentDescription = "Network Stream",
                        onClick = onOpenNetworkStream
                    )
                    LiquidGlassIconButton(
                        icon = if (layoutMode == LayoutMode.GRID) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = "Toggle Layout",
                        onClick = onToggleLayout
                    )
                    Box {
                        LiquidGlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort",
                            onClick = { sortMenuExpanded = true }
                        )
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            SortField.entries.forEach { field ->
                                val label = when (field) {
                                    SortField.NAME -> stringResource(R.string.sort_name)
                                    SortField.DATE -> stringResource(R.string.sort_date)
                                    SortField.SIZE -> stringResource(R.string.sort_size)
                                    SortField.DURATION -> stringResource(R.string.sort_duration)
                                }
                                DropdownMenuItem(
                                    text = {
                                        val dir = if (sortField == field) {
                                            if (sortOrder == SortOrder.ASC) " (Asc)" else " (Desc)"
                                        } else ""
                                        Text("$label$dir")
                                    },
                                    onClick = {
                                        val nextOrder = if (sortField == field && sortOrder == SortOrder.DESC) SortOrder.ASC else SortOrder.DESC
                                        onSortChange(field, nextOrder)
                                        sortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.refresh),
                        onClick = onRefresh
                    )
                }
            }
        }

        if (isScanning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                color = palette.accent,
                trackColor = Color.Transparent
            )
        }

        // Search box
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(18.dp),
            elevation = 4.dp
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.search_hint), color = palette.textMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accent) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = palette.textMuted)
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("videos_search_input")
            )
        }

        // Multi-select action bar
        if (selectionMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassPill(
                    text = "Favorite",
                    icon = Icons.Rounded.Favorite,
                    onClick = { onBulkFavorite(selectedItems) }
                )
                LiquidGlassPill(
                    text = "Playlist",
                    icon = Icons.Rounded.PlaylistAdd,
                    onClick = { onBulkPlaylist(selectedItems) }
                )
                LiquidGlassPill(
                    text = "Share",
                    icon = Icons.Rounded.Share,
                    onClick = { onBulkShare(selectedItems) }
                )
                LiquidGlassPill(
                    text = "Vault",
                    icon = Icons.Rounded.Lock,
                    onClick = { onBulkVault(selectedItems) }
                )
                LiquidGlassPill(
                    text = "Delete",
                    icon = Icons.Rounded.Delete,
                    onClick = { onBulkDelete(selectedItems) }
                )
            }
        }

        if (filtered.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            GlassEmptyState(
                icon = Icons.Rounded.VideoLibrary,
                title = "No Videos Found",
                subtitle = if (hasMediaPermission) {
                    "No videos matched on your device. You can also import videos or open an HTTP/HTTPS stream."
                } else {
                    "Allow media access so FREE VIDEO automatically lists all videos from your phone."
                },
                primaryLabel = if (hasMediaPermission) stringResource(R.string.import_media) else "Allow Media Access",
                onPrimaryClick = if (hasMediaPermission) onImportVideos else onRequestMediaPermission,
                secondaryLabel = if (hasMediaPermission) stringResource(R.string.network_stream) else stringResource(R.string.import_media),
                onSecondaryClick = if (hasMediaPermission) onOpenNetworkStream else onImportVideos
            )
        } else if (layoutMode == LayoutMode.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 165.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 140.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                groupedVideos.forEach { (dateLabel, groupItems) ->
                    item(
                        key = "grid_hdr_$dateLabel",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.accent
                            )
                            Text(
                                text = "${groupItems.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                    }
                    items(groupItems, key = { it.uri }) { video ->
                        GlassVideoGridCard(
                            item = video,
                            isSelected = video.uri in selectedUris,
                            selectionMode = selectionMode,
                            onClick = {
                                if (selectionMode) onToggleSelect(video.uri) else onPlayVideo(video, filtered)
                            },
                            onLongClick = { onToggleSelect(video.uri) },
                            onFavoriteClick = { onFavorite(video) },
                            onMenuAction = { action -> onSingleMenuAction(video, action) }
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 140.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                groupedVideos.forEach { (dateLabel, groupItems) ->
                    item(key = "list_hdr_$dateLabel") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.accent
                            )
                            Text(
                                text = "${groupItems.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                    }
                    items(groupItems, key = { it.uri }) { video ->
                        GlassMediaListRow(
                            item = video,
                            isSelected = video.uri in selectedUris,
                            selectionMode = selectionMode,
                            onClick = {
                                if (selectionMode) onToggleSelect(video.uri) else onPlayVideo(video, filtered)
                            },
                            onLongClick = { onToggleSelect(video.uri) },
                            onMenuAction = { action -> onSingleMenuAction(video, action) }
                        )
                    }
                }
            }
        }
    }
}
