package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaType
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.MediaRepository
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class TrackOptionUi(
    val id: String,
    val label: String,
    val language: String?,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean,
    val isSupported: Boolean,
    val trackGroup: TrackGroup? = null
)

@Immutable
data class PlaybackUiState(
    val isConnected: Boolean = false,
    val currentItem: MediaItemModel? = null,
    val queue: List<MediaItemModel> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playbackError: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffleEnabled: Boolean = false,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val embeddedCueText: String = "",
    val externalSubtitlesName: String? = null,
    val externalCues: List<SubtitleCue> = emptyList(),
    val audioTracks: List<TrackOptionUi> = emptyList(),
    val subtitleTracks: List<TrackOptionUi> = emptyList(),
    val videoQualities: List<TrackOptionUi> = emptyList(),
    val sleepTimerRemainingMs: Long = 0L,
    val equalizerState: EqualizerState = EqualizerState()
)

@OptIn(UnstableApi::class)
class PlayerController(
    private val context: Context,
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val equalizerManager = AudioEqualizerManager()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val _mediaController = MutableStateFlow<MediaController?>(null)
    val mediaControllerFlow: StateFlow<MediaController?> = _mediaController.asStateFlow()

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private var tickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lastSavedPosMs: Long = -1L

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) {
                saveCurrentProgress()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _uiState.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = _mediaController.value?.duration?.coerceAtLeast(0L) ?: it.durationMs
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    playbackError = error.localizedMessage ?: "Unable to play this media source."
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val ctrl = _mediaController.value ?: return
            val idx = ctrl.currentMediaItemIndex
            val item = _uiState.value.queue.getOrNull(idx)
            _uiState.update {
                it.copy(
                    currentIndex = idx,
                    currentItem = item,
                    playbackError = null,
                    positionMs = ctrl.currentPosition.coerceAtLeast(0L),
                    durationMs = ctrl.duration.coerceAtLeast(item?.durationMs ?: 0L),
                    embeddedCueText = ""
                )
            }
            if (item?.subtitleUri != null) {
                scope.launch {
                    loadExternalSubtitle(Uri.parse(item.subtitleUri), persistForItem = false)
                }
            } else {
                _uiState.update { it.copy(externalCues = emptyList(), externalSubtitlesName = null) }
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _uiState.update {
                it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height)
            }
        }

        override fun onCues(cueGroup: CueGroup) {
            val text = cueGroup.cues.mapNotNull { it.text?.toString() }.joinToString("\n")
            _uiState.update { it.copy(embeddedCueText = text) }
        }

        override fun onTracksChanged(tracks: Tracks) {
            extractTrackOptions(tracks)
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _uiState.update { it.copy(repeatMode = repeatMode) }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _uiState.update { it.copy(playbackSpeed = playbackParameters.speed) }
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            scope.launch {
                val prefs = preferencesRepository.preferencesFlow.first()
                val eqState = equalizerManager.attachToSession(
                    audioSessionId,
                    prefs.equalizerEnabled,
                    prefs.equalizerPresetIndex
                )
                _uiState.update { it.copy(equalizerState = eqState) }
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val controller = future.get()
                controller.addListener(playerListener)
                _mediaController.value = controller
                _uiState.update {
                    it.copy(
                        isConnected = true,
                        isPlaying = controller.isPlaying,
                        repeatMode = controller.repeatMode,
                        shuffleEnabled = controller.shuffleModeEnabled,
                        playbackSpeed = controller.playbackParameters.speed
                    )
                }
                startPositionTicker()
            }
        }, MoreExecutors.directExecutor())
    }

    fun disconnect() {
        saveCurrentProgress()
        tickerJob?.cancel()
        _mediaController.value?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        _mediaController.value = null
        equalizerManager.release()
    }

    fun playQueue(
        items: List<MediaItemModel>,
        startIndex: Int = 0,
        resumeFromSavedPosition: Boolean = true
    ) {
        if (items.isEmpty()) return
        val ctrl = _mediaController.value ?: run {
            connect()
            return
        }
        scope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            val safeIndex = startIndex.coerceIn(0, items.lastIndex)
            val targetItem = items[safeIndex]

            val mediaItems = items.map { item ->
                val metadata = MediaMetadata.Builder()
                    .setTitle(item.title)
                    .setArtist(item.artist.ifBlank { item.folderName })
                    .setAlbumTitle(item.album.takeIf { it.isNotBlank() })
                    .setArtworkUri(item.artworkUri?.let { Uri.parse(it) })
                    .build()
                MediaItem.Builder()
                    .setMediaId(item.uri)
                    .setUri(Uri.parse(item.uri))
                    .setMediaMetadata(metadata)
                    .build()
            }

            val startPos = if (resumeFromSavedPosition && prefs.resumePlayback && targetItem.lastPositionMs > 2000L &&
                (targetItem.durationMs <= 0L || targetItem.lastPositionMs < targetItem.durationMs - 5000L)
            ) {
                targetItem.lastPositionMs
            } else {
                0L
            }

            _uiState.update {
                it.copy(
                    queue = items,
                    currentIndex = safeIndex,
                    currentItem = targetItem,
                    playbackError = null,
                    isBuffering = true,
                    externalCues = emptyList(),
                    externalSubtitlesName = null
                )
            }

            ctrl.setMediaItems(mediaItems, safeIndex, startPos)
            ctrl.setPlaybackSpeed(prefs.playbackSpeed)
            ctrl.prepare()
            ctrl.play()

            targetItem.subtitleUri?.let { subUri ->
                loadExternalSubtitle(Uri.parse(subUri), persistForItem = false)
            }
        }
    }

    fun retryCurrent() {
        val ctrl = _mediaController.value ?: return
        _uiState.update { it.copy(playbackError = null, isBuffering = true) }
        ctrl.prepare()
        ctrl.play()
    }

    fun togglePlayPause() {
        val ctrl = _mediaController.value ?: return
        if (ctrl.isPlaying) {
            ctrl.pause()
        } else {
            if (ctrl.playbackState == Player.STATE_ENDED) {
                ctrl.seekTo(0L)
            }
            ctrl.play()
        }
    }

    fun pauseIfVideoAndBackgroundAudioDisabled() {
        scope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            val current = _uiState.value.currentItem
            if (current?.mediaType == MediaType.VIDEO && !prefs.backgroundAudioForVideo) {
                _mediaController.value?.pause()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val ctrl = _mediaController.value ?: return
        val clamped = positionMs.coerceIn(0L, ctrl.duration.coerceAtLeast(0L))
        ctrl.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        val ctrl = _mediaController.value ?: return
        val target = (ctrl.currentPosition + deltaMs).coerceIn(0L, ctrl.duration.coerceAtLeast(0L))
        ctrl.seekTo(target)
        _uiState.update { it.copy(positionMs = target) }
    }

    fun skipNext() {
        val ctrl = _mediaController.value ?: return
        if (ctrl.hasNextMediaItem()) ctrl.seekToNextMediaItem()
    }

    fun skipPrevious() {
        val ctrl = _mediaController.value ?: return
        if (ctrl.currentPosition > 4000L || !ctrl.hasPreviousMediaItem()) {
            ctrl.seekTo(0L)
        } else {
            ctrl.seekToPreviousMediaItem()
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 2.0f)
        _mediaController.value?.setPlaybackSpeed(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
    }

    fun cycleRepeatMode() {
        val ctrl = _mediaController.value ?: return
        val next = when (ctrl.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        ctrl.repeatMode = next
    }

    fun toggleShuffle() {
        val ctrl = _mediaController.value ?: return
        ctrl.shuffleModeEnabled = !ctrl.shuffleModeEnabled
    }

    fun selectAudioTrack(option: TrackOptionUi) {
        val ctrl = _mediaController.value ?: return
        val group = option.trackGroup ?: return
        val params = ctrl.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group, option.trackIndex))
            .build()
        ctrl.trackSelectionParameters = params
    }

    fun selectSubtitleTrack(option: TrackOptionUi?) {
        val ctrl = _mediaController.value ?: return
        val builder = ctrl.trackSelectionParameters.buildUpon()
        if (option == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            option.trackGroup?.let { group ->
                builder.setOverrideForType(TrackSelectionOverride(group, option.trackIndex))
            }
        }
        ctrl.trackSelectionParameters = builder.build()
    }

    fun selectVideoQuality(option: TrackOptionUi?) {
        val ctrl = _mediaController.value ?: return
        val builder = ctrl.trackSelectionParameters.buildUpon()
        if (option == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        } else {
            option.trackGroup?.let { group ->
                builder.setOverrideForType(TrackSelectionOverride(group, option.trackIndex))
            }
        }
        ctrl.trackSelectionParameters = builder.build()
    }

    suspend fun loadExternalSubtitle(uri: Uri, persistForItem: Boolean = true): Result<String> {
        val result = SubtitleParser.parseFromUri(context, uri)
        return result.map { (name, cues) ->
            _uiState.update {
                it.copy(externalSubtitlesName = name, externalCues = cues)
            }
            if (persistForItem) {
                _uiState.value.currentItem?.let { item ->
                    mediaRepository.saveSubtitleForMedia(item.uri, uri.toString(), 0L)
                }
            }
            name
        }
    }

    fun clearExternalSubtitles() {
        _uiState.update { it.copy(externalSubtitlesName = null, externalCues = emptyList()) }
        scope.launch {
            _uiState.value.currentItem?.let { item ->
                mediaRepository.saveSubtitleForMedia(item.uri, null, 0L)
            }
        }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingMs = 0L) }
            return
        }
        var remaining = minutes * 60_000L
        _uiState.update { it.copy(sleepTimerRemainingMs = remaining) }
        sleepTimerJob = scope.launch {
            while (remaining > 0L && isActive) {
                delay(1000L)
                remaining -= 1000L
                _uiState.update { it.copy(sleepTimerRemainingMs = remaining.coerceAtLeast(0L)) }
            }
            _mediaController.value?.pause()
            _uiState.update { it.copy(sleepTimerRemainingMs = 0L) }
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        val newState = equalizerManager.setEnabled(enabled)
        _uiState.update { it.copy(equalizerState = newState) }
        scope.launch {
            preferencesRepository.setEqualizer(enabled, newState.selectedPresetIndex)
        }
    }

    fun selectEqualizerPreset(index: Int) {
        val newState = equalizerManager.selectPreset(index)
        _uiState.update { it.copy(equalizerState = newState) }
        scope.launch {
            preferencesRepository.setEqualizer(newState.isEnabled, index)
        }
    }

    fun setEqualizerBandLevel(bandIndex: Short, levelMb: Short) {
        val newState = equalizerManager.setBandLevel(bandIndex, levelMb)
        _uiState.update { it.copy(equalizerState = newState) }
    }

    fun stopAndClearQueue() {
        saveCurrentProgress()
        _mediaController.value?.stop()
        _mediaController.value?.clearMediaItems()
        _uiState.update {
            it.copy(
                currentItem = null,
                queue = emptyList(),
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L
            )
        }
    }

    private fun startPositionTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            var tickCounter = 0
            while (isActive) {
                val ctrl = _mediaController.value
                if (ctrl != null && ctrl.playbackState != Player.STATE_IDLE) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.coerceAtLeast(0L)
                    val buf = ctrl.bufferedPosition.coerceAtLeast(0L)
                    _uiState.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = if (dur > 0L) dur else it.durationMs,
                            bufferedPositionMs = buf
                        )
                    }
                    tickCounter++
                    if (tickCounter % 6 == 0 && ctrl.isPlaying) {
                        saveCurrentProgress()
                    }
                }
                delay(500L)
            }
        }
    }

    fun saveCurrentProgress() {
        val item = _uiState.value.currentItem ?: return
        val ctrl = _mediaController.value ?: return
        val pos = ctrl.currentPosition.coerceAtLeast(0L)
        val dur = ctrl.duration.coerceAtLeast(item.durationMs)
        if (kotlin.math.abs(pos - lastSavedPosMs) < 1000L && pos > 0L) return
        lastSavedPosMs = pos
        scope.launch(Dispatchers.IO) {
            mediaRepository.recordPlaybackProgress(item, pos, dur)
        }
    }

    private fun extractTrackOptions(tracks: Tracks) {
        val audio = mutableListOf<TrackOptionUi>()
        val subs = mutableListOf<TrackOptionUi>()
        val video = mutableListOf<TrackOptionUi>()

        tracks.groups.forEachIndexed { gIdx, group ->
            val mediaTrackGroup = group.mediaTrackGroup
            for (tIdx in 0 until group.length) {
                val format = mediaTrackGroup.getFormat(tIdx)
                val isSelected = group.isTrackSelected(tIdx)
                val isSupported = group.isTrackSupported(tIdx)
                val lang = format.language

                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> {
                        val label = buildString {
                            append(format.label ?: lang?.uppercase() ?: "Audio ${audio.size + 1}")
                            if (format.channelCount > 0) append(" • ${format.channelCount}ch")
                        }
                        audio.add(
                            TrackOptionUi(
                                id = "a_${gIdx}_$tIdx",
                                label = label,
                                language = lang,
                                groupIndex = gIdx,
                                trackIndex = tIdx,
                                isSelected = isSelected,
                                isSupported = isSupported,
                                trackGroup = mediaTrackGroup
                            )
                        )
                    }
                    C.TRACK_TYPE_TEXT -> {
                        val label = format.label ?: lang?.uppercase() ?: "Track ${subs.size + 1}"
                        subs.add(
                            TrackOptionUi(
                                id = "s_${gIdx}_$tIdx",
                                label = label,
                                language = lang,
                                groupIndex = gIdx,
                                trackIndex = tIdx,
                                isSelected = isSelected,
                                isSupported = isSupported,
                                trackGroup = mediaTrackGroup
                            )
                        )
                    }
                    C.TRACK_TYPE_VIDEO -> {
                        if (format.height > 0) {
                            val label = "${format.height}p (${format.width}×${format.height})"
                            video.add(
                                TrackOptionUi(
                                    id = "v_${gIdx}_$tIdx",
                                    label = label,
                                    language = null,
                                    groupIndex = gIdx,
                                    trackIndex = tIdx,
                                    isSelected = isSelected,
                                    isSupported = isSupported,
                                    trackGroup = mediaTrackGroup
                                )
                            )
                        }
                    }
                }
            }
        }

        _uiState.update {
            it.copy(
                audioTracks = audio,
                subtitleTracks = subs,
                videoQualities = video.distinctBy { v -> v.label }
            )
        }
    }
}
