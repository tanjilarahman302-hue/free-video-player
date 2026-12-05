package com.example.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import android.net.Uri
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.MediaItemModel
import com.example.player.PlaybackUiState
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPill
import com.example.ui.theme.LiquidGlassSurface
import com.example.ui.theme.LocalGlassPalette
import com.example.util.Formatters

@Composable
fun AudioPlayerScreen(
    playbackState: PlaybackUiState,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onPlayQueueItem: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onSetEqualizerEnabled: (Boolean) -> Unit,
    onSelectEqualizerPreset: (Int) -> Unit,
    onSetEqualizerBand: (Short, Short) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val palette = LocalGlassPalette.current
    val current = playbackState.currentItem
    var showEqualizer by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubMs by remember { mutableFloatStateOf(0f) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack
                )
                Text("NOW PLAYING", style = MaterialTheme.typography.labelLarge, color = palette.accent)
                LiquidGlassIconButton(
                    icon = Icons.Rounded.Equalizer,
                    contentDescription = "Equalizer",
                    highlighted = showEqualizer || playbackState.equalizerState.isEnabled,
                    onClick = { showEqualizer = !showEqualizer }
                )
            }
        }

        // Frosted Glass Disc Artwork Card
        item {
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                shape = RoundedCornerShape(32.dp),
                elevation = 16.dp,
                highlightAccent = true
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val context = LocalContext.current
                    var artFailed by remember(current?.uri, current?.artworkUri) { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .size(180.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(palette.accent.copy(alpha = 0.55f), palette.backgroundMid)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!current?.artworkUri.isNullOrBlank() && !artFailed) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(Uri.parse(current!!.artworkUri))
                                    .crossfade(true)
                                    .build(),
                                contentDescription = current.title,
                                contentScale = ContentScale.Crop,
                                onError = { artFailed = true },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(72.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = current?.title ?: "No Track Selected",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = current?.let { item ->
                            buildString {
                                append(item.artist.ifBlank { item.folderName })
                                if (item.album.isNotBlank()) append(" • ${item.album}")
                                append(" • ${item.mimeType}")
                            }
                        } ?: "Select audio from Music tab",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (current != null) {
                        Spacer(Modifier.height(8.dp))
                        IconButton(onClick = { onToggleFavorite(current) }) {
                            Icon(
                                imageVector = if (current.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (current.isFavorite) palette.accent else palette.textMuted
                            )
                        }
                    }
                }
            }
        }

        // Scrubber & Transport Controls
        item {
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                shape = RoundedCornerShape(26.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val duration = playbackState.durationMs.coerceAtLeast(1L)
                    val sliderVal = if (isScrubbing) scrubMs else playbackState.positionMs.toFloat()

                    Slider(
                        value = sliderVal.coerceIn(0f, duration.toFloat()),
                        onValueChange = {
                            isScrubbing = true
                            scrubMs = it
                        },
                        onValueChangeFinished = {
                            onSeekTo(scrubMs.toLong())
                            isScrubbing = false
                        },
                        valueRange = 0f..duration.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(Formatters.formatDuration(sliderVal.toLong()), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Text(Formatters.formatDuration(playbackState.durationMs), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onToggleShuffle) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (playbackState.shuffleEnabled) palette.accent else palette.textMuted
                            )
                        }
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            onClick = onPrevious
                        )
                        LiquidGlassIconButton(
                            icon = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or Pause",
                            onClick = onTogglePlayPause,
                            highlighted = true,
                            size = 64.dp,
                            modifier = Modifier.testTag("audio_play_pause_button")
                        )
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            onClick = onNext
                        )
                        IconButton(onClick = onCycleRepeat) {
                            Icon(
                                if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                contentDescription = "Repeat",
                                tint = if (playbackState.repeatMode != Player.REPEAT_MODE_OFF) palette.accent else palette.textMuted
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassPill(
                            text = "${playbackState.playbackSpeed}x",
                            icon = Icons.Rounded.Speed,
                            onClick = {
                                val next = when {
                                    playbackState.playbackSpeed < 1.0f -> 1.0f
                                    playbackState.playbackSpeed < 1.25f -> 1.25f
                                    playbackState.playbackSpeed < 1.5f -> 1.5f
                                    playbackState.playbackSpeed < 2.0f -> 2.0f
                                    else -> 0.75f
                                }
                                onSpeedChange(next)
                            }
                        )
                        LiquidGlassPill(
                            text = if (playbackState.sleepTimerRemainingMs > 0L) {
                                Formatters.formatDuration(playbackState.sleepTimerRemainingMs)
                            } else "Timer 30m",
                            icon = Icons.Rounded.Bedtime,
                            selected = playbackState.sleepTimerRemainingMs > 0L,
                            onClick = {
                                if (playbackState.sleepTimerRemainingMs > 0L) onStartSleepTimer(0) else onStartSleepTimer(30)
                            }
                        )
                    }
                }
            }
        }

        // Hardware Equalizer Panel
        if (showEqualizer) {
            item {
                val eq = playbackState.equalizerState
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Hardware Equalizer", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            if (eq.isSupported) {
                                Switch(checked = eq.isEnabled, onCheckedChange = onSetEqualizerEnabled)
                            }
                        }

                        if (!eq.isSupported) {
                            Text(
                                "Start playing an audio track to attach the device Equalizer.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(eq.presets) { idx, name ->
                                    LiquidGlassPill(
                                        text = name,
                                        selected = idx == eq.selectedPresetIndex,
                                        onClick = { onSelectEqualizerPreset(idx) }
                                    )
                                }
                            }
                            eq.bands.forEach { band ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${band.centerFreqHz} Hz",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        modifier = Modifier.width(68.dp)
                                    )
                                    Slider(
                                        value = band.currentLevelMb.toFloat(),
                                        onValueChange = { onSetEqualizerBand(band.bandIndex, it.toInt().toShort()) },
                                        valueRange = band.minLevelMb.toFloat()..band.maxLevelMb.toFloat(),
                                        enabled = eq.isEnabled,
                                        colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Up Next Queue
        if (playbackState.queue.isNotEmpty()) {
            item {
                Text(
                    "Up Next (${playbackState.queue.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
            items(playbackState.queue, key = { "q_${it.uri}" }) { track ->
                val active = track.uri == current?.uri
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(18.dp),
                    highlightAccent = active,
                    onClick = { onPlayQueueItem(track, playbackState.queue) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            track.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (active) palette.accent else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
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
