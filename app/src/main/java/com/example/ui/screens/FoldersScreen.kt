package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FileBrowserEntry
import com.example.data.model.FolderSummary
import com.example.data.model.MediaItemModel
import com.example.data.model.SortField
import com.example.data.model.SortOrder
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassMediaListRow
import com.example.ui.components.MediaCardAction
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPill
import com.example.ui.theme.LiquidGlassSurface
import com.example.ui.theme.LocalGlassPalette
import com.example.util.Formatters

@Composable
fun FoldersScreen(
    folders: List<FolderSummary>,
    allMedia: List<MediaItemModel>,
    selectedFolder: FolderSummary?,
    safEntries: List<FileBrowserEntry>,
    isBrowsingDirectory: Boolean,
    sortField: SortField,
    sortOrder: SortOrder,
    onSelectFolder: (FolderSummary?) -> Unit,
    onBrowseSafDirectory: (Uri?) -> Unit,
    onSortChange: (SortField, SortOrder) -> Unit,
    onAddSafFolder: () -> Unit,
    onRemoveSafFolder: (String) -> Unit,
    onPlayMedia: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onOpenSubtitleFile: (Uri) -> Unit,
    onMenuAction: (MediaItemModel, MediaCardAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    var searchQuery by remember { mutableStateOf("") }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var fileInfoTarget by remember { mutableStateOf<FileBrowserEntry?>(null) }

    // Hierarchical navigation stack for SAF folder trees: Pair(folderName, tree/docUri)
    var dirStack by remember(selectedFolder?.id) {
        mutableStateOf(
            if (selectedFolder?.isSafTree == true && selectedFolder.treeUri != null) {
                listOf(selectedFolder.name to selectedFolder.treeUri)
            } else {
                emptyList()
            }
        )
    }

    LaunchedEffect(selectedFolder?.id, dirStack) {
        val topUri = dirStack.lastOrNull()?.second
        if (selectedFolder?.isSafTree == true && topUri != null) {
            onBrowseSafDirectory(Uri.parse(topUri))
        } else {
            onBrowseSafDirectory(null)
        }
    }

    if (selectedFolder != null) {
        val currentFolderTitle = dirStack.lastOrNull()?.first ?: selectedFolder.name
        val navigateUp: () -> Unit = {
            if (dirStack.size > 1) {
                dirStack = dirStack.dropLast(1)
            } else {
                searchQuery = ""
                onSelectFolder(null)
            }
        }
        BackHandler { navigateUp() }

        val isSafBrowser = selectedFolder.isSafTree && dirStack.isNotEmpty()

        val sortedSubfolders = remember(safEntries, searchQuery, sortField, sortOrder, isSafBrowser) {
            if (!isSafBrowser) emptyList()
            else safEntries
                .filter { it.isDirectory && (searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true)) }
                .sortedWith(
                    if (sortOrder == SortOrder.ASC) compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                    else compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.name }
                )
        }

        val sortedSafFiles = remember(safEntries, searchQuery, sortField, sortOrder, isSafBrowser) {
            if (!isSafBrowser) emptyList()
            else {
                val matched = safEntries.filter {
                    !it.isDirectory && (searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true))
                }
                val comparator: Comparator<FileBrowserEntry> = when (sortField) {
                    SortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                    SortField.DATE -> compareBy { it.lastModifiedSec }
                    SortField.SIZE -> compareBy { it.sizeBytes }
                    SortField.DURATION -> compareBy { it.mediaItem?.durationMs ?: 0L }
                }
                if (sortOrder == SortOrder.ASC) matched.sortedWith(comparator) else matched.sortedWith(comparator.reversed())
            }
        }

        val folderMedia = remember(allMedia, selectedFolder, searchQuery, sortField, sortOrder, isSafBrowser, sortedSafFiles) {
            if (isSafBrowser) {
                sortedSafFiles.mapNotNull { it.mediaItem }
            } else {
                val base = allMedia.filter {
                    (it.folderName == selectedFolder.name || it.folderPath == selectedFolder.path) &&
                        (searchQuery.isBlank() || it.title.contains(searchQuery, ignoreCase = true) || it.displayName.contains(searchQuery, ignoreCase = true))
                }
                val comparator: Comparator<MediaItemModel> = when (sortField) {
                    SortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
                    SortField.DATE -> compareBy { it.dateAddedSec }
                    SortField.SIZE -> compareBy { it.sizeBytes }
                    SortField.DURATION -> compareBy { it.durationMs }
                }
                if (sortOrder == SortOrder.ASC) base.sortedWith(comparator) else base.sortedWith(comparator.reversed())
            }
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    LiquidGlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = navigateUp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            currentFolderTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val countLabel = if (isSafBrowser) {
                            "${sortedSubfolders.size} folder(s) • ${sortedSafFiles.size} file(s)"
                        } else {
                            "${folderMedia.size} file(s)"
                        }
                        Text(countLabel, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FolderSortMenuButton(
                        expanded = sortMenuExpanded,
                        onExpand = { sortMenuExpanded = true },
                        onDismiss = { sortMenuExpanded = false },
                        sortField = sortField,
                        sortOrder = sortOrder,
                        onSortChange = onSortChange
                    )
                    if (folderMedia.isNotEmpty()) {
                        LiquidGlassPill(
                            text = "Play All",
                            icon = Icons.Rounded.PlayArrow,
                            selected = true,
                            onClick = { onPlayMedia(folderMedia.first(), folderMedia) }
                        )
                    }
                }
            }

            if (isBrowsingDirectory) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    color = palette.accent,
                    trackColor = Color.Transparent
                )
            }

            FileBrowserSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it }
            )

            if (sortedSubfolders.isEmpty() && sortedSafFiles.isEmpty() && folderMedia.isEmpty()) {
                Spacer(Modifier.height(16.dp))
                GlassEmptyState(
                    icon = Icons.Rounded.Folder,
                    title = "Empty Folder",
                    subtitle = if (searchQuery.isNotBlank()) "No files match your search." else "No supported media or subtitle files found in this folder."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 140.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(sortedSubfolders, key = { it.id }) { subDir ->
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            onClick = { dirStack = dirStack + (subDir.name to subDir.uri) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = palette.accent)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        subDir.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "Folder",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted
                                    )
                                }
                                IconButton(onClick = { fileInfoTarget = subDir }) {
                                    Icon(Icons.Rounded.Info, contentDescription = "Folder info", tint = palette.textMuted)
                                }
                            }
                        }
                    }

                    if (isSafBrowser) {
                        items(sortedSafFiles, key = { it.id }) { entry ->
                            val mediaItem = entry.mediaItem
                            if (mediaItem != null) {
                                GlassMediaListRow(
                                    item = mediaItem,
                                    isSelected = false,
                                    selectionMode = false,
                                    onClick = { onPlayMedia(mediaItem, folderMedia) },
                                    onLongClick = {},
                                    onMenuAction = { action -> onMenuAction(mediaItem, action) }
                                )
                            } else {
                                // Subtitle or non-media supported document (.srt / .vtt)
                                LiquidGlassSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(20.dp),
                                    onClick = { onOpenSubtitleFile(Uri.parse(entry.uri)) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(palette.accentSoft),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.ClosedCaption, contentDescription = null, tint = palette.accent)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                entry.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "Subtitle • ${Formatters.formatFileSize(entry.sizeBytes)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary
                                            )
                                        }
                                        IconButton(onClick = { fileInfoTarget = entry }) {
                                            Icon(Icons.Rounded.Info, contentDescription = "File info", tint = palette.textMuted)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(folderMedia, key = { it.uri }) { media ->
                            GlassMediaListRow(
                                item = media,
                                isSelected = false,
                                selectionMode = false,
                                onClick = { onPlayMedia(media, folderMedia) },
                                onLongClick = {},
                                onMenuAction = { action -> onMenuAction(media, action) }
                            )
                        }
                    }
                }
            }
        }

        fileInfoTarget?.let { info ->
            AlertDialog(
                onDismissRequest = { fileInfoTarget = null },
                containerColor = palette.backgroundMid,
                titleContentColor = palette.textPrimary,
                textContentColor = palette.textSecondary,
                title = { Text(if (info.isDirectory) "Folder Information" else "File Information") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Name: ${info.name}", color = palette.textPrimary, style = MaterialTheme.typography.bodyMedium)
                        if (!info.isDirectory) {
                            Text("Size: ${Formatters.formatFileSize(info.sizeBytes)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text("Type: ${info.mimeType}", style = MaterialTheme.typography.bodySmall)
                        if (info.lastModifiedSec > 0L) {
                            Text("Modified: ${Formatters.formatFullDate(info.lastModifiedSec)}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { fileInfoTarget = null }) {
                        Text("Close", color = palette.accent)
                    }
                }
            )
        }
        return
    }

    val filteredFolders = remember(folders, searchQuery, sortField, sortOrder) {
        val matching = if (searchQuery.isBlank()) folders else folders.filter {
            it.name.contains(searchQuery, ignoreCase = true) || it.path.contains(searchQuery, ignoreCase = true)
        }
        val comparator: Comparator<FolderSummary> = when (sortField) {
            SortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortField.DATE -> compareBy { it.latestAddedSec }
            SortField.SIZE -> compareBy { it.totalSizeBytes }
            SortField.DURATION -> compareBy { it.itemCount }
        }
        if (sortOrder == SortOrder.ASC) matching.sortedWith(comparator) else matching.sortedWith(comparator.reversed())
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
                text = "${stringResource(R.string.nav_folders)} (${filteredFolders.size})",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FolderSortMenuButton(
                    expanded = sortMenuExpanded,
                    onExpand = { sortMenuExpanded = true },
                    onDismiss = { sortMenuExpanded = false },
                    sortField = sortField,
                    sortOrder = sortOrder,
                    onSortChange = onSortChange
                )
                LiquidGlassPill(
                    text = stringResource(R.string.add_folder),
                    icon = Icons.Rounded.CreateNewFolder,
                    selected = true,
                    onClick = onAddSafFolder,
                    modifier = Modifier.testTag("folders_add_button")
                )
            }
        }

        FileBrowserSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it }
        )

        if (filteredFolders.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            GlassEmptyState(
                icon = Icons.Rounded.Folder,
                title = "No Folders Linked Yet",
                subtitle = "Grant persistent access to a device folder (Movies, Downloads, SD Card) using Android's Storage Access Framework.",
                primaryLabel = stringResource(R.string.add_folder),
                onPrimaryClick = onAddSafFolder
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 140.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredFolders, key = { it.id }) { folder ->
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        onClick = {
                            searchQuery = ""
                            onSelectFolder(folder)
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.accentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = palette.accent, modifier = Modifier.size(26.dp))
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    folder.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${folder.itemCount} items • ${Formatters.formatFileSize(folder.totalSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            if (folder.isSafTree && folder.treeUri != null) {
                                IconButton(onClick = { onRemoveSafFolder(folder.treeUri) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Unlink folder",
                                        tint = palette.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FileBrowserSearchBar(
    query: String,
    onQueryChange: (String) -> Unit
) {
    val palette = LocalGlassPalette.current
    LiquidGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        elevation = 4.dp
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(R.string.search_hint), color = palette.textMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accent) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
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
                .testTag("folders_search_input")
        )
    }
}

@Composable
private fun FolderSortMenuButton(
    expanded: Boolean,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    sortField: SortField,
    sortOrder: SortOrder,
    onSortChange: (SortField, SortOrder) -> Unit
) {
    Box {
        LiquidGlassIconButton(
            icon = Icons.AutoMirrored.Rounded.Sort,
            contentDescription = "Sort",
            onClick = onExpand
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss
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
                        onDismiss()
                    }
                )
            }
        }
    }
}
