package com.example.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.os.Build
import android.util.Rational
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.toRect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.AspectRatioMode
import com.example.data.preferences.AppPreferences
import com.example.player.PlaybackUiState
import com.example.player.SubtitleParser
import com.example.player.TrackOptionUi
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPill
import com.example.ui.theme.LiquidGlassSurface
import com.example.ui.theme.LocalGlassPalette
import com.example.util.Formatters
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class PlayerSheetType {
    NONE,
    SPEED,
    SUBTITLES,
    AUDIO_TRACKS,
    VIDEO_QUALITY,
    SLEEP_TIMER
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    mediaController: MediaController?,
    playbackState: PlaybackUiState,
    preferences: AppPreferences,
    isInPipMode: Boolean,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onRetry: () -> Unit,
    onImportSubtitle: () -> Unit,
    onSelectAudioTrack: (TrackOptionUi) -> Unit,
    onSelectSubtitleTrack: (TrackOptionUi?) -> Unit,
    onSelectVideoQuality: (TrackOptionUi?) -> Unit,
    onUpdateSubtitlePrefs: (Boolean, Float, Long, Float, Long) -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onUpdateAspectRatio: (AspectRatioMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findAppCompatActivity() }
    val palette = LocalGlassPalette.current
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(true) }
    var activeSheet by remember { mutableStateOf(PlayerSheetType.NONE) }

    var gestureOverlayLabel by remember { mutableStateOf<String?>(null) }
    var gestureOverlayIsBrightness by remember { mutableStateOf(true) }
    var gestureOverlayFraction by remember { mutableFloatStateOf(0.5f) }
    var doubleTapSeekBadge by remember { mutableStateOf<String?>(null) }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableFloatStateOf(0f) }

    val shouldAutoEnterPip by rememberUpdatedState(
        playbackState.isPlaying && preferences.autoEnterPip && !isInPipMode
    )

    // Immersive fullscreen bars management
    DisposableEffect(activity, isFullscreen, isInPipMode) {
        if (activity != null) {
            val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isFullscreen && !isInPipMode) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (activity != null) {
                val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Pre-Android 12 PiP onUserLeaveHint support
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Build.VERSION.SDK_INT < Build.VERSION_CODES.S && activity != null) {
        DisposableEffect(activity) {
            val listener = Runnable {
                if (shouldAutoEnterPip) {
                    activity.enterPictureInPictureMode(
                        buildSafePipParams(playbackState.videoWidth, playbackState.videoHeight, null, false)
                    )
                }
            }
            activity.addOnUserLeaveHintListener(listener)
            onDispose { activity.removeOnUserLeaveHintListener(listener) }
        }
    }

    // Auto-hide controls while playing
    LaunchedEffect(controlsVisible, playbackState.isPlaying, activeSheet, isLocked) {
        if (controlsVisible && playbackState.isPlaying && activeSheet == PlayerSheetType.NONE && !isLocked) {
            delay(3600L)
            controlsVisible = false
        }
    }

    LaunchedEffect(gestureOverlayLabel) {
        if (gestureOverlayLabel != null) {
            delay(1100L)
            gestureOverlayLabel = null
        }
    }

    LaunchedEffect(doubleTapSeekBadge) {
        if (doubleTapSeekBadge != null) {
            delay(850L)
            doubleTapSeekBadge = null
        }
    }

    BackHandler {
        if (activeSheet != PlayerSheetType.NONE) {
            activeSheet = PlayerSheetType.NONE
        } else if (isLocked) {
            isLocked = false
        } else {
            onBack()
        }
    }

    val pipModifier = Modifier.onGloballyPositioned { coords ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
            val rect = coords.boundsInWindow().let { b ->
                android.graphics.RectF(b.left, b.top, b.right, b.bottom).toRect()
            }
            val params = buildSafePipParams(
                playbackState.videoWidth,
                playbackState.videoHeight,
                rect,
                shouldAutoEnterPip
            )
            runCatching { activity.setPictureInPictureParams(params) }
        }
    }

    val resizeMode = when (preferences.aspectRatioMode) {
        AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
        AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        AspectRatioMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .then(pipModifier)
    ) {
        // Media3 PlayerView surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    subtitleView?.visibility = View.GONE
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                if (view.player !== mediaController) {
                    view.player = mediaController
                }
                view.resizeMode = resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        // Gesture detection layer (disabled in PiP)
        if (!isInPipMode) {
            var currentBrightness by remember {
                mutableFloatStateOf(
                    activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f
                )
            }
            val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked, preferences.doubleTapSeekEnabled, preferences.seekStepSeconds) {
                        detectTapGestures(
                            onTap = {
                                controlsVisible = !controlsVisible
                            },
                            onDoubleTap = { offset ->
                                if (!isLocked && preferences.doubleTapSeekEnabled) {
                                    val isRight = offset.x > size.width / 2f
                                    val deltaSec = preferences.seekStepSeconds
                                    val deltaMs = (if (isRight) deltaSec else -deltaSec) * 1000L
                                    onSeekBy(deltaMs)
                                    doubleTapSeekBadge = if (isRight) "+${deltaSec}s" else "-${deltaSec}s"
                                }
                            }
                        )
                    }
                    .pointerInput(isLocked, preferences.brightnessGestureEnabled, preferences.volumeGestureEnabled) {
                        detectVerticalDragGestures { change, dragAmount ->
                            if (isLocked) return@detectVerticalDragGestures
                            val onLeftSide = change.position.x < size.width / 2f
                            val deltaFraction = -dragAmount / size.height.coerceAtLeast(1)
                            if (onLeftSide && preferences.brightnessGestureEnabled && activity != null) {
                                currentBrightness = (currentBrightness + deltaFraction * 1.4f).coerceIn(0.05f, 1.0f)
                                val attrs = activity.window.attributes
                                attrs.screenBrightness = currentBrightness
                                activity.window.attributes = attrs
                                gestureOverlayIsBrightness = true
                                gestureOverlayFraction = currentBrightness
                                gestureOverlayLabel = "${(currentBrightness * 100).roundToInt()}%"
                            } else if (!onLeftSide && preferences.volumeGestureEnabled) {
                                val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                val step = if (dragAmount < -18f) 1 else if (dragAmount > 18f) -1 else 0
                                if (step != 0) {
                                    val nextVol = (currentVol + step).coerceIn(0, maxVolume)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                    gestureOverlayIsBrightness = false
                                    gestureOverlayFraction = nextVol.toFloat() / maxVolume
                                    gestureOverlayLabel = "${((nextVol.toFloat() / maxVolume) * 100).roundToInt()}%"
                                }
                            }
                        }
                    }
            )
        }

        // Custom Styled Subtitle Overlay (Embedded + External SRT/VTT with Sync Delay)
        if (preferences.subtitlesEnabled) {
            val activeExternal = remember(
                playbackState.externalCues,
                playbackState.positionMs,
                preferences.subtitleDelayMs
            ) {
                SubtitleParser.activeTextAt(
                    cues = playbackState.externalCues,
                    positionMs = playbackState.positionMs,
                    delayMs = preferences.subtitleDelayMs
                )
            }
            val captionText = activeExternal.ifBlank { playbackState.embeddedCueText }
            if (captionText.isNotBlank()) {
                val bottomPadDp = (preferences.subtitleBottomPaddingFraction * 360f).dp
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = bottomPadDp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = captionText,
                        color = Color(preferences.subtitleColorArgb),
                        fontSize = preferences.subtitleSizeSp.sp,
                        textAlign = TextAlign.Center,
                        style = TextStyle(
                            shadow = Shadow(
                                color = Color.Black,
                                offset = Offset(1.5f, 1.5f),
                                blurRadius = 4f
                            )
                        )
                    )
                }
            }
        }

        // Buffering Indicator
        if (playbackState.isBuffering) {
            CircularProgressIndicator(
                color = palette.accent,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Network / Playback Error Glass Banner with Retry
        if (playbackState.playbackError != null && !isInPipMode) {
            LiquidGlassSurface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = RoundedCornerShape(24.dp),
                highlightAccent = true
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = palette.accent, modifier = Modifier.size(36.dp))
                    Text("Playback Error", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text(playbackState.playbackError, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary, textAlign = TextAlign.Center)
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text("Retry", color = Color.White)
                    }
                }
            }
        }

        // Double-Tap Seek Badge
        AnimatedVisibility(
            visible = doubleTapSeekBadge != null && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            LiquidGlassSurface(shape = CircleShape, highlightAccent = true) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (doubleTapSeekBadge?.startsWith("+") == true) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                        contentDescription = null,
                        tint = palette.accent
                    )
                    Text(doubleTapSeekBadge.orEmpty(), style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
            }
        }

        // Brightness / Volume Gesture Glass Indicator
        AnimatedVisibility(
            visible = gestureOverlayLabel != null && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 72.dp)
        ) {
            LiquidGlassSurface(shape = CircleShape, highlightAccent = true) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (gestureOverlayIsBrightness) Icons.Rounded.BrightnessHigh else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = palette.accent
                    )
                    Text(
                        text = if (gestureOverlayIsBrightness) "Brightness ${gestureOverlayLabel.orEmpty()}" else "Volume ${gestureOverlayLabel.orEmpty()}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }

        // Locked State Unlock Pill
        if (isLocked && controlsVisible && !isInPipMode) {
            LiquidGlassPill(
                text = "Tap to Unlock",
                icon = Icons.Rounded.Lock,
                selected = true,
                onClick = { isLocked = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 28.dp)
                    .testTag("player_unlock_button")
            )
        }

        // Full Liquid Glass HUD Controls
        AnimatedVisibility(
            visible = controlsVisible && !isLocked && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.65f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    )
            ) {
                // Top Bar
                LiquidGlassSurface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            IconButton(onClick = onBack, modifier = Modifier.testTag("player_back_button")) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playbackState.currentItem?.title ?: "Player",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (playbackState.sleepTimerRemainingMs > 0L) {
                                    Text(
                                        text = "Sleep in ${Formatters.formatDuration(playbackState.sleepTimerRemainingMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.accent
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                                IconButton(onClick = {
                                    activity.enterPictureInPictureMode(
                                        buildSafePipParams(playbackState.videoWidth, playbackState.videoHeight, null, true)
                                    )
                                }) {
                                    Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "PiP", tint = Color.White)
                                }
                            }
                            IconButton(onClick = {
                                val next = when (preferences.aspectRatioMode) {
                                    AspectRatioMode.FIT -> AspectRatioMode.FILL
                                    AspectRatioMode.FILL -> AspectRatioMode.ZOOM
                                    AspectRatioMode.ZOOM -> AspectRatioMode.STRETCH
                                    AspectRatioMode.STRETCH -> AspectRatioMode.FIT
                                }
                                onUpdateAspectRatio(next)
                            }) {
                                Icon(Icons.Rounded.AspectRatio, contentDescription = "Aspect Ratio", tint = Color.White)
                            }
                            IconButton(onClick = {
                                if (activity != null) {
                                    val isLandscape = activity.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                                    activity.requestedOrientation = if (isLandscape) {
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                    } else {
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    }
                                }
                            }) {
                                Icon(Icons.Rounded.ScreenRotation, contentDescription = "Rotate Screen", tint = Color.White)
                            }
                            IconButton(onClick = { isFullscreen = !isFullscreen }) {
                                Icon(Icons.Rounded.Fullscreen, contentDescription = "Fullscreen", tint = Color.White)
                            }
                            IconButton(onClick = { isLocked = true }) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = "Lock Controls", tint = Color.White)
                            }
                        }
                    }
                }

                // Center Transport Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        onClick = onPrevious,
                        tint = Color.White
                    )
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Replay10,
                        contentDescription = "Rewind",
                        onClick = { onSeekBy(-preferences.seekStepSeconds * 1000L) },
                        tint = Color.White
                    )
                    LiquidGlassIconButton(
                        icon = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play or Pause",
                        onClick = onTogglePlayPause,
                        highlighted = true,
                        tint = Color.White,
                        size = 64.dp,
                        modifier = Modifier.testTag("player_play_pause_button")
                    )
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Forward10,
                        contentDescription = "Fast Forward",
                        onClick = { onSeekBy(preferences.seekStepSeconds * 1000L) },
                        tint = Color.White
                    )
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        onClick = onNext,
                        tint = Color.White
                    )
                }

                // Bottom Liquid Glass Control Panel
                LiquidGlassSurface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        val duration = playbackState.durationMs.coerceAtLeast(1L)
                        val sliderPos = if (isScrubbing) scrubPositionMs else playbackState.positionMs.toFloat()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                Formatters.formatDuration(sliderPos.toLong()),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                            Text(
                                "${preferences.aspectRatioMode.label} • ${playbackState.playbackSpeed}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent
                            )
                            Text(
                                Formatters.formatDuration(playbackState.durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }

                        Slider(
                            value = sliderPos.coerceIn(0f, duration.toFloat()),
                            onValueChange = {
                                isScrubbing = true
                                scrubPositionMs = it
                            },
                            onValueChangeFinished = {
                                onSeekTo(scrubPositionMs.toLong())
                                isScrubbing = false
                            },
                            valueRange = 0f..duration.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                            )
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                LiquidGlassPill(
                                    text = "${playbackState.playbackSpeed}x",
                                    icon = Icons.Rounded.Speed,
                                    selected = playbackState.playbackSpeed != 1.0f,
                                    onClick = { activeSheet = PlayerSheetType.SPEED }
                                )
                            }
                            item {
                                LiquidGlassPill(
                                    text = "Subtitles",
                                    icon = Icons.Rounded.ClosedCaption,
                                    selected = preferences.subtitlesEnabled,
                                    onClick = { activeSheet = PlayerSheetType.SUBTITLES }
                                )
                            }
                            item {
                                LiquidGlassPill(
                                    text = "Audio",
                                    icon = Icons.Rounded.Audiotrack,
                                    onClick = { activeSheet = PlayerSheetType.AUDIO_TRACKS }
                                )
                            }
                            if (playbackState.videoQualities.isNotEmpty()) {
                                item {
                                    LiquidGlassPill(
                                        text = "Quality",
                                        icon = Icons.Rounded.HighQuality,
                                        onClick = { activeSheet = PlayerSheetType.VIDEO_QUALITY }
                                    )
                                }
                            }
                            item {
                                LiquidGlassPill(
                                    text = when (playbackState.repeatMode) {
                                        Player.REPEAT_MODE_ONE -> "Repeat 1"
                                        Player.REPEAT_MODE_ALL -> "Repeat All"
                                        else -> "Repeat"
                                    },
                                    icon = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                    selected = playbackState.repeatMode != Player.REPEAT_MODE_OFF,
                                    onClick = onCycleRepeat
                                )
                            }
                            item {
                                LiquidGlassPill(
                                    text = "Shuffle",
                                    icon = Icons.Rounded.Shuffle,
                                    selected = playbackState.shuffleEnabled,
                                    onClick = onToggleShuffle
                                )
                            }
                            item {
                                LiquidGlassPill(
                                    text = "Timer",
                                    icon = Icons.Rounded.Bedtime,
                                    selected = playbackState.sleepTimerRemainingMs > 0L,
                                    onClick = { activeSheet = PlayerSheetType.SLEEP_TIMER }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Sheets for Speed, Subtitles, Audio Tracks, Quality, Sleep Timer
        if (activeSheet != PlayerSheetType.NONE) {
            ModalBottomSheet(
                onDismissRequest = { activeSheet = PlayerSheetType.NONE },
                containerColor = palette.backgroundMid,
                contentColor = palette.textPrimary
            ) {
                when (activeSheet) {
                    PlayerSheetType.SPEED -> {
                        val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Playback Speed", style = MaterialTheme.typography.titleLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(speeds) { spd ->
                                    LiquidGlassPill(
                                        text = "${spd}x",
                                        selected = kotlin.math.abs(playbackState.playbackSpeed - spd) < 0.02f,
                                        onClick = { onSpeedChange(spd) }
                                    )
                                }
                            }
                            Slider(
                                value = playbackState.playbackSpeed,
                                onValueChange = onSpeedChange,
                                valueRange = 0.25f..2.0f,
                                colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
                            )
                            Spacer(Modifier.height(16.dp))
                        }
                    }

                    PlayerSheetType.SUBTITLES -> {
                        val colors = listOf(0xFFFFFFFFL, 0xFFFACC15L, 0xFFFF5C93L, 0xFF22D3EEL, 0xFF34D399L)
                        Column(
                            modifier = Modifier
                                .padding(16.dp)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Subtitles & Sync", style = MaterialTheme.typography.titleLarge)
                                Switch(
                                    checked = preferences.subtitlesEnabled,
                                    onCheckedChange = {
                                        onUpdateSubtitlePrefs(
                                            it,
                                            preferences.subtitleSizeSp,
                                            preferences.subtitleColorArgb,
                                            preferences.subtitleBottomPaddingFraction,
                                            preferences.subtitleDelayMs
                                        )
                                    }
                                )
                            }

                            Button(
                                onClick = onImportSubtitle,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                            ) {
                                Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = Color.White)
                                Spacer(Modifier.width(8.dp))
                                Text("Import External .SRT / .VTT", color = Color.White)
                            }
                            playbackState.externalSubtitlesName?.let { name ->
                                Text("Active external: $name", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                            }

                            if (playbackState.subtitleTracks.isNotEmpty()) {
                                Text("Embedded Tracks", style = MaterialTheme.typography.titleSmall)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        LiquidGlassPill(
                                            text = "Off",
                                            selected = playbackState.subtitleTracks.none { it.isSelected },
                                            onClick = { onSelectSubtitleTrack(null) }
                                        )
                                    }
                                    items(playbackState.subtitleTracks, key = { it.id }) { track ->
                                        LiquidGlassPill(
                                            text = track.label,
                                            selected = track.isSelected,
                                            onClick = { onSelectSubtitleTrack(track) }
                                        )
                                    }
                                }
                            }

                            Text("Size: ${preferences.subtitleSizeSp.roundToInt()}sp", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = preferences.subtitleSizeSp,
                                onValueChange = {
                                    onUpdateSubtitlePrefs(
                                        preferences.subtitlesEnabled,
                                        it,
                                        preferences.subtitleColorArgb,
                                        preferences.subtitleBottomPaddingFraction,
                                        preferences.subtitleDelayMs
                                    )
                                },
                                valueRange = 12f..32f,
                                colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
                            )

                            Text("Vertical Position", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = preferences.subtitleBottomPaddingFraction,
                                onValueChange = {
                                    onUpdateSubtitlePrefs(
                                        preferences.subtitlesEnabled,
                                        preferences.subtitleSizeSp,
                                        preferences.subtitleColorArgb,
                                        it,
                                        preferences.subtitleDelayMs
                                    )
                                },
                                valueRange = 0.04f..0.35f,
                                colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Sync Delay: ${Formatters.formatDelayMs(preferences.subtitleDelayMs)}", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = {
                                        onUpdateSubtitlePrefs(
                                            preferences.subtitlesEnabled,
                                            preferences.subtitleSizeSp,
                                            preferences.subtitleColorArgb,
                                            preferences.subtitleBottomPaddingFraction,
                                            preferences.subtitleDelayMs - 500L
                                        )
                                    }) { Text("-0.5s", color = palette.accent) }
                                    TextButton(onClick = {
                                        onUpdateSubtitlePrefs(
                                            preferences.subtitlesEnabled,
                                            preferences.subtitleSizeSp,
                                            preferences.subtitleColorArgb,
                                            preferences.subtitleBottomPaddingFraction,
                                            0L
                                        )
                                    }) { Text("Reset", color = palette.textSecondary) }
                                    TextButton(onClick = {
                                        onUpdateSubtitlePrefs(
                                            preferences.subtitlesEnabled,
                                            preferences.subtitleSizeSp,
                                            preferences.subtitleColorArgb,
                                            preferences.subtitleBottomPaddingFraction,
                                            preferences.subtitleDelayMs + 500L
                                        )
                                    }) { Text("+0.5s", color = palette.accent) }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                colors.forEach { argb ->
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .clickable {
                                                onUpdateSubtitlePrefs(
                                                    preferences.subtitlesEnabled,
                                                    preferences.subtitleSizeSp,
                                                    argb,
                                                    preferences.subtitleBottomPaddingFraction,
                                                    preferences.subtitleDelayMs
                                                )
                                            }
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    }

                    PlayerSheetType.AUDIO_TRACKS -> {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Audio Tracks", style = MaterialTheme.typography.titleLarge)
                            if (playbackState.audioTracks.isEmpty()) {
                                Text("Single default audio track", color = palette.textSecondary)
                            } else {
                                LazyColumn(modifier = Modifier.height(220.dp)) {
                                    items(playbackState.audioTracks, key = { it.id }) { track ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    onSelectAudioTrack(track)
                                                    activeSheet = PlayerSheetType.NONE
                                                }
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(track.label, color = if (track.isSelected) palette.accent else palette.textPrimary, fontWeight = if (track.isSelected) FontWeight.Bold else FontWeight.Normal)
                                            if (track.isSelected) Text("Active", color = palette.accent)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    }

                    PlayerSheetType.VIDEO_QUALITY -> {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Video Quality", style = MaterialTheme.typography.titleLarge)
                            LiquidGlassPill(
                                text = "Auto (Adaptive)",
                                selected = playbackState.videoQualities.none { it.isSelected },
                                onClick = {
                                    onSelectVideoQuality(null)
                                    activeSheet = PlayerSheetType.NONE
                                }
                            )
                            playbackState.videoQualities.forEach { q ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onSelectVideoQuality(q)
                                            activeSheet = PlayerSheetType.NONE
                                        }
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(q.label, color = if (q.isSelected) palette.accent else palette.textPrimary)
                                    if (q.isSelected) Text("Selected", color = palette.accent)
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    }

                    PlayerSheetType.SLEEP_TIMER -> {
                        val presets = listOf(0, 10, 15, 30, 45, 60, 90)
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Sleep Timer", style = MaterialTheme.typography.titleLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(presets) { mins ->
                                    LiquidGlassPill(
                                        text = if (mins == 0) "Off" else "${mins}m",
                                        selected = if (mins == 0) playbackState.sleepTimerRemainingMs == 0L else false,
                                        onClick = {
                                            onStartSleepTimer(mins)
                                            activeSheet = PlayerSheetType.NONE
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    }

                    PlayerSheetType.NONE -> Unit
                }
            }
        }
    }
}

private fun buildSafePipParams(
    videoWidth: Int,
    videoHeight: Int,
    sourceRect: android.graphics.Rect?,
    autoEnter: Boolean
): PictureInPictureParams {
    val builder = PictureInPictureParams.Builder()
    if (videoWidth > 0 && videoHeight > 0) {
        val rawRatio = videoWidth.toFloat() / videoHeight.toFloat()
        val safeRational = when {
            rawRatio > 2.35f -> Rational(235, 100)
            rawRatio < (1f / 2.35f) -> Rational(100, 235)
            else -> Rational(videoWidth, videoHeight)
        }
        builder.setAspectRatio(safeRational)
    }
    if (sourceRect != null && !sourceRect.isEmpty) {
        builder.setSourceRectHint(sourceRect)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        builder.setAutoEnterEnabled(autoEnter)
    }
    return builder.build()
}

private fun Context.findAppCompatActivity(): AppCompatActivity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is AppCompatActivity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
