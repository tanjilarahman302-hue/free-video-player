package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PlaylistItemEntity
import com.example.data.model.DecryptedVaultItem
import com.example.data.model.FolderSummary
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaType
import com.example.data.model.PlaylistWithCount
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.RenameDialog
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPill
import com.example.ui.theme.LiquidGlassSurface
import com.example.ui.theme.LocalGlassPalette
import com.example.util.Formatters

@Composable
fun PlaylistDetailScreen(
    playlist: PlaylistWithCount?,
    items: List<PlaylistItemEntity>,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayItem: (Int) -> Unit = { onPlayAll() },
    onRenamePlaylist: (String) -> Unit,
    onDeletePlaylist: () -> Unit,
    onMoveItem: (from: Int, to: Int) -> Unit,
    onRemoveItem: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val palette = LocalGlassPalette.current
    var showRename by remember { mutableStateOf(false) }
    val isAutoPlaylist = playlist?.id == com.example.data.repository.MediaRepository.AUTO_AUDIO_PLAYLIST_ID

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                LiquidGlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(playlist?.name ?: "Playlist", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary, maxLines = 1)
                    Text("${items.size} items", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                }
            }
            if (!isAutoPlaylist) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.DriveFileRenameOutline,
                        contentDescription = "Rename Playlist",
                        onClick = { showRename = true }
                    )
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Delete,
                        contentDescription = "Delete Playlist",
                        onClick = {
                            onDeletePlaylist()
                            onBack()
                        }
                    )
                }
            }
        }

        if (items.isNotEmpty()) {
            LiquidGlassPill(
                text = "Play Entire Playlist",
                icon = Icons.Rounded.PlayArrow,
                selected = true,
                onClick = onPlayAll,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        if (items.isEmpty()) {
            GlassEmptyState(
                icon = Icons.Rounded.PlaylistPlay,
                title = "Playlist is Empty",
                subtitle = "Use the overflow menu or multi-select in Videos to add media to this playlist."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(items, key = { _, it -> it.id }) { idx, item ->
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        onClick = { onPlayItem(idx) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (item.mediaType == "AUDIO") Icons.Rounded.MusicNote else Icons.Rounded.Movie,
                                contentDescription = null,
                                tint = palette.accent
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(Formatters.formatDuration(item.durationMs), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            }
                            if (!isAutoPlaylist) {
                                IconButton(
                                    onClick = { if (idx > 0) onMoveItem(idx, idx - 1) },
                                    enabled = idx > 0
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up", tint = palette.textSecondary)
                                }
                                IconButton(
                                    onClick = { if (idx < items.lastIndex) onMoveItem(idx, idx + 1) },
                                    enabled = idx < items.lastIndex
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Down", tint = palette.textSecondary)
                                }
                                IconButton(onClick = { onRemoveItem(item.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = palette.textMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRename && playlist != null) {
        RenameDialog(
            currentName = playlist.name,
            onDismiss = { showRename = false },
            onConfirm = {
                onRenamePlaylist(it)
                showRename = false
            }
        )
    }
}

@Composable
fun PrivateVaultScreen(
    isUnlocked: Boolean,
    hasVaultPin: Boolean,
    biometricAllowed: Boolean,
    pinLockoutRemainingSec: Int,
    vaultItems: List<DecryptedVaultItem>,
    onBack: () -> Unit,
    onUnlockBiometricClick: () -> Unit,
    onVerifyPin: (String) -> Boolean,
    onSetPin: (String) -> Unit,
    onLockVault: () -> Unit,
    onImportToVault: () -> Unit,
    onPlayVaultItem: (DecryptedVaultItem) -> Unit,
    onRestoreVaultItem: (DecryptedVaultItem) -> Unit,
    onDeleteVaultItem: (DecryptedVaultItem) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val palette = LocalGlassPalette.current
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiquidGlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack
                )
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.private_vault), style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)
            }
            if (isUnlocked) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Lock Video",
                        highlighted = true,
                        onClick = onImportToVault,
                        modifier = Modifier.testTag("vault_add_button")
                    )
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Lock,
                        contentDescription = "Lock Vault",
                        onClick = onLockVault
                    )
                }
            }
        }

        if (!isUnlocked) {
            Spacer(Modifier.height(16.dp))
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(24.dp),
                elevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.padding(4.dp)
                    )
                    Text(
                        text = if (hasVaultPin) "Private Vault Locked" else "Secure Private Vault",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (hasVaultPin) {
                            "Enter your security PIN or authenticate with Biometrics to view and restore encrypted videos."
                        } else {
                            "Create a 4–6 digit PIN or authenticate with Biometrics to protect your encrypted videos."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )

                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { next ->
                            if (next.length <= 6 && next.all { it.isDigit() }) {
                                pinInput = next
                                pinError = null
                            }
                        },
                        enabled = pinLockoutRemainingSec <= 0,
                        label = { Text(if (hasVaultPin) "Enter PIN" else "Create 4–6 Digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            focusedLabelColor = palette.accent,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_pin_input")
                    )

                    if (pinLockoutRemainingSec > 0) {
                        Text(
                            text = "Too many incorrect attempts. Try again in ${pinLockoutRemainingSec}s.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (pinError != null) {
                        Text(
                            text = pinError!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (hasVaultPin) {
                                    if (!onVerifyPin(pinInput)) {
                                        pinError = "Incorrect PIN. Try again."
                                    } else {
                                        pinInput = ""
                                    }
                                } else {
                                    if (pinInput.length < 4) {
                                        pinError = "PIN must be 4 to 6 digits."
                                    } else {
                                        onSetPin(pinInput)
                                        pinInput = ""
                                    }
                                }
                            },
                            enabled = pinLockoutRemainingSec <= 0,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("vault_pin_submit")
                        ) {
                            Text(if (hasVaultPin) "Unlock with PIN" else "Set PIN & Unlock", color = Color.White)
                        }
                        if (biometricAllowed) {
                            OutlinedButton(
                                onClick = onUnlockBiometricClick,
                                modifier = Modifier.testTag("vault_biometric_button")
                            ) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = palette.accent)
                                Spacer(Modifier.width(6.dp))
                                Text("Biometric", color = palette.textPrimary)
                            }
                        }
                    }
                }
            }
        } else if (vaultItems.isEmpty()) {
            Spacer(Modifier.height(24.dp))
            GlassEmptyState(
                icon = Icons.Rounded.Lock,
                title = "Vault is Empty",
                subtitle = "Lock videos here or select 'Lock Video' from any video's three-dot menu.",
                primaryLabel = "Lock Video",
                onPrimaryClick = onImportToVault
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(vaultItems, key = { it.uri }) { item ->
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        onClick = { onPlayVaultItem(item) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (item.mediaType == MediaType.AUDIO) Icons.Rounded.MusicNote else Icons.Rounded.Movie,
                                contentDescription = null,
                                tint = palette.accent
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    buildString {
                                        if (item.durationMs > 0L) append("${Formatters.formatDuration(item.durationMs)} • ")
                                        append(Formatters.formatFileSize(item.sizeBytes))
                                        append(" • Encrypted")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onRestoreVaultItem(item) },
                                modifier = Modifier.testTag("vault_restore_button")
                            ) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = "Restore to normal library", tint = palette.accent)
                            }
                            IconButton(onClick = { onDeleteVaultItem(item) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete permanently", tint = palette.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlobalSearchScreen(
    allMedia: List<MediaItemModel>,
    folders: List<FolderSummary>,
    onBack: () -> Unit,
    onPlayItem: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onSelectFolder: (FolderSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val palette = LocalGlassPalette.current
    var query by remember { mutableStateOf("") }

    val matchedMedia = remember(allMedia, query) {
        if (query.isBlank()) allMedia.take(20)
        else allMedia.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.folderName.contains(query, ignoreCase = true)
        }
    }
    val matchedFolders = remember(folders, query) {
        if (query.isBlank()) emptyList()
        else folders.filter { it.name.contains(query, ignoreCase = true) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidGlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack
            )
            LiquidGlassSurface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(18.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.search_hint), color = palette.textMuted) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accent) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (matchedFolders.isNotEmpty()) {
                item {
                    Text("Folders", style = MaterialTheme.typography.titleMedium, color = palette.accent)
                }
                items(matchedFolders, key = { "sf_${it.id}" }) { folder ->
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        onClick = { onSelectFolder(folder) }
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = palette.accent)
                            Spacer(Modifier.width(10.dp))
                            Text(folder.name, color = palette.textPrimary, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }

            items(matchedMedia, key = { "sm_${it.uri}" }) { item ->
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    onClick = { onPlayItem(item, matchedMedia) }
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (item.mediaType == MediaType.AUDIO) Icons.Rounded.MusicNote else Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = palette.accent
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, color = palette.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.folderName, color = palette.textMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(Formatters.formatDuration(item.durationMs), color = palette.textSecondary, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
