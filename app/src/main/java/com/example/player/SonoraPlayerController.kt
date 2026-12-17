package com.example.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.IBinder
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.model.AudioTrack
import com.example.model.EqPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class RepeatModeState {
    OFF, ALL, ONE
}

data class PlayerUiState(
    val currentTrack: AudioTrack? = null,
    val queue: List<AudioTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val playbackSpeed: Float = 1.0f,
    val crossfadeSeconds: Int = 0,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val eqBandsMillibels: List<Int> = EqPreset.FLAT.bandLevelsMillibels,
    val bassBoostStrength: Int = 0,
    val sleepTimerRemainingSec: Int? = null,
    val sleepAfterCurrentTrack: Boolean = false,
    val abLoopStartMs: Long? = null,
    val abLoopEndMs: Long? = null,
    val playbackError: String? = null
)

class SonoraPlayerController(
    context: Context,
    private val onTrackStarted: (AudioTrack) -> Unit = {},
    private val onProgressTick: (AudioTrack, Long, Long) -> Unit = { _, _, _ -> }
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var playbackService: SonoraPlaybackService? = null
    private var exoPlayer: ExoPlayer? = null
    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lastReportedTrackId: String? = null
    private var pendingTracks: Triple<List<AudioTrack>, Int, Long>? = null
    private var isConnecting: Boolean = false
    private var isBound: Boolean = false
    private var lastProgressSaveAtMs: Long = 0L
    private val retriedFallbackTrackIds = mutableSetOf<String>()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                startPositionTicker()
            } else {
                stopPositionTicker()
                val current = _uiState.value.currentTrack
                val pos = exoPlayer?.currentPosition ?: _uiState.value.positionMs
                val dur = exoPlayer?.duration?.takeIf { it > 0L } ?: _uiState.value.durationMs
                if (current != null && dur > 0L) {
                    onProgressTick(current, pos, dur)
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val isBuffering = playbackState == Player.STATE_BUFFERING
            _uiState.update { state ->
                val playerDur = exoPlayer?.duration?.takeIf { it > 0L } ?: state.durationMs
                state.copy(isBuffering = isBuffering, durationMs = playerDur)
            }
            if (playbackState == Player.STATE_ENDED) {
                exoPlayer?.volume = 1f
                if (_uiState.value.sleepAfterCurrentTrack) {
                    _uiState.update { it.copy(sleepAfterCurrentTrack = false) }
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val player = exoPlayer ?: return
            player.volume = 1f
            if (_uiState.value.abLoopStartMs != null || _uiState.value.abLoopEndMs != null) {
                _uiState.update { it.copy(abLoopStartMs = null, abLoopEndMs = null) }
            }
            if (_uiState.value.sleepAfterCurrentTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                player.pause()
                _uiState.update { it.copy(sleepAfterCurrentTrack = false) }
            }
            syncQueueSelectionFromPlayer(player)
        }

        override fun onPlayerError(error: PlaybackException) {
            val state = _uiState.value
            val failedTrack = state.currentTrack
            val player = exoPlayer

            // Automatic Audius discovery node fallback before surfacing playback error
            if (failedTrack != null &&
                player != null &&
                failedTrack.audioUrl.contains("api.audius.co") &&
                retriedFallbackTrackIds.add(failedTrack.id)
            ) {
                val fallbackUrl = failedTrack.audioUrl.replace("https://api.audius.co", "https://discoveryprovider.audius.co")
                val updatedTrack = failedTrack.copy(audioUrl = fallbackUrl)
                val newQueue = state.queue.toMutableList()
                val idx = state.currentIndex
                if (idx in newQueue.indices) {
                    newQueue[idx] = updatedTrack
                    _uiState.update {
                        it.copy(
                            queue = newQueue,
                            currentTrack = updatedTrack,
                            playbackError = null
                        )
                    }
                    player.replaceMediaItem(idx, updatedTrack.toMediaItem())
                    player.prepare()
                    player.play()
                    return
                }
            }

            _uiState.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    playbackError = "Falha ao reproduzir \"${failedTrack?.title ?: "faixa"}\" (${error.errorCodeName}). Toque em Próxima ou tente novamente."
                )
            }
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            isConnecting = false
            val localBinder = service as? SonoraPlaybackService.LocalBinder ?: return
            val boundService = localBinder.getService()
            val player = boundService.exoPlayer
            playbackService = boundService
            exoPlayer = player
            player.addListener(playerListener)
            player.setPlaybackSpeed(_uiState.value.playbackSpeed)
            player.shuffleModeEnabled = _uiState.value.shuffleEnabled
            player.repeatMode = when (_uiState.value.repeatMode) {
                RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
                RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
                RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
            }

            val pending = pendingTracks
            if (pending != null) {
                pendingTracks = null
                val (tracks, startIdx, startPosMs) = pending
                startPlaybackOnPlayer(boundService, player, tracks, startIdx, startPosMs)
            } else {
                syncQueueSelectionFromPlayer(player)
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isConnecting = false
            isBound = false
            exoPlayer?.removeListener(playerListener)
            exoPlayer = null
            playbackService = null
        }
    }

    private fun connectService() {
        if (isConnecting || exoPlayer != null) return
        isConnecting = true
        runCatching {
            val serviceIntent = Intent(appContext, SonoraPlaybackService::class.java)
            runCatching { appContext.startService(serviceIntent) }
            val bound = appContext.bindService(
                serviceIntent,
                serviceConnection,
                Context.BIND_AUTO_CREATE
            )
            isBound = bound
            if (!bound) {
                isConnecting = false
                _uiState.update {
                    it.copy(playbackError = "Não foi possível iniciar o serviço de reprodução.")
                }
            }
        }.onFailure { err ->
            isConnecting = false
            isBound = false
            _uiState.update {
                it.copy(playbackError = "Não foi possível iniciar o player: ${err.localizedMessage}")
            }
        }
    }

    private fun startPlaybackOnPlayer(
        service: SonoraPlaybackService,
        player: ExoPlayer,
        tracks: List<AudioTrack>,
        startIdx: Int,
        startPositionMs: Long
    ) {
        val mediaItems = tracks.map { it.toMediaItem() }
        val active = tracks[startIdx]
        service.updateNowPlayingInfo(active.title, active.artist, active.album, active.artworkUrl)
        player.volume = if (_uiState.value.crossfadeSeconds > 0) 0.15f else 1f
        player.setMediaItems(mediaItems, startIdx, startPositionMs.coerceAtLeast(0L))
        player.setPlaybackSpeed(_uiState.value.playbackSpeed)
        player.prepare()
        player.play()
    }

    fun playTracks(
        tracks: List<AudioTrack>,
        startIndex: Int = 0,
        startPositionMs: Long = 0L
    ) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        retriedFallbackTrackIds.clear()

        _uiState.update {
            it.copy(
                queue = tracks,
                currentIndex = safeIndex,
                currentTrack = tracks[safeIndex],
                durationMs = tracks[safeIndex].durationMs,
                positionMs = startPositionMs.coerceAtLeast(0L),
                abLoopStartMs = null,
                abLoopEndMs = null,
                playbackError = null
            )
        }

        val player = exoPlayer
        val service = playbackService
        if (player != null && service != null) {
            pendingTracks = null
            startPlaybackOnPlayer(service, player, tracks, safeIndex, startPositionMs)
        } else {
            pendingTracks = Triple(tracks, safeIndex, startPositionMs)
            connectService()
        }

        val selected = tracks[safeIndex]
        if (lastReportedTrackId != selected.id) {
            lastReportedTrackId = selected.id
            onTrackStarted(selected)
        }
    }

    fun playSingle(track: AudioTrack, startPositionMs: Long = 0L) {
        playTracks(listOf(track), 0, startPositionMs)
    }

    fun playNext(track: AudioTrack) {
        val player = exoPlayer
        val currentQueue = _uiState.value.queue.toMutableList()
        if (currentQueue.isEmpty() || player == null) {
            playSingle(track)
            return
        }
        val insertIndex = (_uiState.value.currentIndex + 1).coerceIn(0, currentQueue.size)
        currentQueue.add(insertIndex, track)
        player.addMediaItem(insertIndex, track.toMediaItem())
        _uiState.update { it.copy(queue = currentQueue) }
    }

    fun enqueueTrack(track: AudioTrack) {
        val player = exoPlayer
        val currentQueue = _uiState.value.queue.toMutableList()
        if (currentQueue.isEmpty() || player == null) {
            playSingle(track)
            return
        }
        currentQueue.add(track)
        player.addMediaItem(track.toMediaItem())
        _uiState.update { it.copy(queue = currentQueue) }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val queue = _uiState.value.queue.toMutableList()
        val currentIndex = _uiState.value.currentIndex
        if (fromIndex !in queue.indices || toIndex !in queue.indices) return
        if (fromIndex == toIndex || fromIndex == currentIndex || toIndex == currentIndex) return

        val moved = queue.removeAt(fromIndex)
        queue.add(toIndex, moved)
        exoPlayer?.moveMediaItem(fromIndex, toIndex)

        val newCurrent = when {
            fromIndex < currentIndex && toIndex >= currentIndex -> currentIndex - 1
            fromIndex > currentIndex && toIndex <= currentIndex -> currentIndex + 1
            else -> currentIndex
        }
        _uiState.update { it.copy(queue = queue, currentIndex = newCurrent) }
    }

    fun clearUpcomingQueue() {
        val currentIdx = _uiState.value.currentIndex
        val currentTrack = _uiState.value.currentTrack ?: return
        val player = exoPlayer
        if (player != null) {
            val count = player.mediaItemCount
            if (currentIdx + 1 < count) {
                player.removeMediaItems(currentIdx + 1, count)
            }
            if (currentIdx > 0) {
                player.removeMediaItems(0, currentIdx)
            }
        }
        _uiState.update {
            it.copy(
                queue = listOf(currentTrack),
                currentIndex = 0
            )
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val queue = _uiState.value.queue
        if (index !in queue.indices) return
        val selected = queue[index]
        playbackService?.updateNowPlayingInfo(selected.title, selected.artist, selected.album, selected.artworkUrl)
        exoPlayer?.seekToDefaultPosition(index)
        exoPlayer?.play()
        _uiState.update {
            it.copy(
                currentIndex = index,
                currentTrack = selected,
                abLoopStartMs = null,
                abLoopEndMs = null,
                playbackError = null
            )
        }
    }

    fun removeFromQueue(index: Int) {
        val queue = _uiState.value.queue.toMutableList()
        if (index !in queue.indices || index == _uiState.value.currentIndex) return
        queue.removeAt(index)
        exoPlayer?.removeMediaItem(index)
        val newCurrent = if (index < _uiState.value.currentIndex) {
            _uiState.value.currentIndex - 1
        } else {
            _uiState.value.currentIndex
        }
        _uiState.update { it.copy(queue = queue, currentIndex = newCurrent) }
    }

    fun togglePlayPause() {
        val player = exoPlayer
        if (player == null) {
            val queue = _uiState.value.queue
            if (queue.isNotEmpty()) {
                val idx = _uiState.value.currentIndex.coerceIn(0, queue.lastIndex)
                playTracks(queue, idx)
            }
            return
        }
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_IDLE && _uiState.value.queue.isNotEmpty()) {
                val idx = _uiState.value.currentIndex.coerceAtLeast(0)
                player.setMediaItems(_uiState.value.queue.map { it.toMediaItem() }, idx, 0L)
                player.prepare()
            }
            player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        exoPlayer?.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        val current = exoPlayer?.currentPosition ?: _uiState.value.positionMs
        val maxDur = exoPlayer?.duration?.takeIf { it > 0L } ?: _uiState.value.durationMs
        val target = (current + deltaMs).coerceIn(0L, maxDur.coerceAtLeast(current + deltaMs))
        seekTo(target)
    }

    fun nextTrack() {
        val player = exoPlayer ?: return
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            player.play()
        } else if (_uiState.value.queue.size > 1) {
            jumpToQueueIndex(0)
        }
    }

    fun previousTrack() {
        val player = exoPlayer ?: return
        if (player.currentPosition > 3500L) {
            player.seekTo(0L)
        } else if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
            player.play()
        } else if (_uiState.value.queue.size > 1) {
            jumpToQueueIndex(_uiState.value.queue.lastIndex)
        }
    }

    fun toggleShuffle() {
        val next = !_uiState.value.shuffleEnabled
        exoPlayer?.shuffleModeEnabled = next
        _uiState.update { it.copy(shuffleEnabled = next) }
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatModeState.OFF -> RepeatModeState.ALL
            RepeatModeState.ALL -> RepeatModeState.ONE
            RepeatModeState.ONE -> RepeatModeState.OFF
        }
        exoPlayer?.repeatMode = when (next) {
            RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
            RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
        }
        _uiState.update { it.copy(repeatMode = next) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        exoPlayer?.setPlaybackSpeed(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 12)
        if (clamped == 0) exoPlayer?.volume = 1f
        _uiState.update { it.copy(crossfadeSeconds = clamped) }
    }

    fun toggleAbLoopPoint() {
        val state = _uiState.value
        val currentPos = exoPlayer?.currentPosition ?: state.positionMs
        when {
            state.abLoopStartMs == null -> {
                _uiState.update { it.copy(abLoopStartMs = currentPos, abLoopEndMs = null) }
            }
            state.abLoopEndMs == null -> {
                val start = state.abLoopStartMs
                if (currentPos > start + 1500L) {
                    _uiState.update { it.copy(abLoopEndMs = currentPos) }
                    exoPlayer?.seekTo(start)
                } else {
                    _uiState.update { it.copy(abLoopStartMs = null, abLoopEndMs = null) }
                }
            }
            else -> {
                _uiState.update { it.copy(abLoopStartMs = null, abLoopEndMs = null) }
            }
        }
    }

    fun clearAbLoop() {
        _uiState.update { it.copy(abLoopStartMs = null, abLoopEndMs = null) }
    }

    fun applyEqualizer(
        preset: EqPreset,
        bandsMillibels: List<Int>,
        bassStrength: Int
    ) {
        SonoraAudioFxBridge.updateEqualizer(bandsMillibels, bassStrength)
        _uiState.update {
            it.copy(
                eqPreset = preset,
                eqBandsMillibels = bandsMillibels,
                bassBoostStrength = bassStrength.coerceIn(0, 1000)
            )
        }
    }

    fun startSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _uiState.update {
                it.copy(sleepTimerRemainingSec = null, sleepAfterCurrentTrack = false)
            }
            return
        }
        val totalSeconds = minutes * 60
        _uiState.update {
            it.copy(sleepTimerRemainingSec = totalSeconds, sleepAfterCurrentTrack = false)
        }
        sleepTimerJob = scope.launch {
            var remaining = totalSeconds
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining -= 1
                _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            if (isActive) {
                exoPlayer?.pause()
                _uiState.update { it.copy(sleepTimerRemainingSec = null) }
            }
        }
    }

    fun toggleSleepAfterTrack() {
        sleepTimerJob?.cancel()
        val next = !_uiState.value.sleepAfterCurrentTrack
        _uiState.update {
            it.copy(sleepAfterCurrentTrack = next, sleepTimerRemainingSec = null)
        }
    }

    fun clearPlaybackError() {
        _uiState.update { it.copy(playbackError = null) }
    }

    private fun syncQueueSelectionFromPlayer(player: ExoPlayer) {
        val idx = player.currentMediaItemIndex
        val queue = _uiState.value.queue
        if (idx in queue.indices) {
            val track = queue[idx]
            val dur = player.duration.takeIf { it > 0L } ?: track.durationMs
            playbackService?.updateNowPlayingInfo(track.title, track.artist, track.album, track.artworkUrl)
            _uiState.update {
                it.copy(
                    currentIndex = idx,
                    currentTrack = track,
                    durationMs = dur,
                    positionMs = player.currentPosition.coerceAtLeast(0L),
                    isPlaying = player.isPlaying
                )
            }
            if (lastReportedTrackId != track.id) {
                lastReportedTrackId = track.id
                onTrackStarted(track)
            }
        }
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            while (isActive) {
                val player = exoPlayer
                if (player != null) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
                    val state = _uiState.value

                    // A-B Loop enforcement
                    val loopA = state.abLoopStartMs
                    val loopB = state.abLoopEndMs
                    if (loopA != null && loopB != null && pos >= loopB) {
                        player.seekTo(loopA)
                    }

                    // Crossfade volume ramp (fade-in at start, fade-out near track end)
                    val cfMs = state.crossfadeSeconds * 1000L
                    if (cfMs > 0L && dur > cfMs * 2L) {
                        val fadeInRatio = (pos.toFloat() / (cfMs * 0.6f).coerceAtLeast(800f)).coerceIn(0.15f, 1f)
                        val remainingMs = (dur - pos).coerceAtLeast(0L)
                        val fadeOutRatio = if (remainingMs < cfMs && player.hasNextMediaItem()) {
                            (remainingMs.toFloat() / cfMs.toFloat()).coerceIn(0.12f, 1f)
                        } else {
                            1f
                        }
                        player.volume = minOf(fadeInRatio, fadeOutRatio)
                    } else if (player.volume < 0.99f) {
                        player.volume = 1f
                    }

                    val current = state.currentTrack
                    val now = System.currentTimeMillis()
                    if (current != null && dur > 0L && now - lastProgressSaveAtMs >= 4000L) {
                        lastProgressSaveAtMs = now
                        onProgressTick(current, pos, dur)
                    }

                    _uiState.update { it.copy(positionMs = pos, durationMs = dur) }
                }
                delay(300L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    fun release() {
        stopPositionTicker()
        sleepTimerJob?.cancel()
        exoPlayer?.removeListener(playerListener)
        exoPlayer = null
        playbackService = null
        if (isBound) {
            isBound = false
            runCatching { appContext.unbindService(serviceConnection) }
        }
    }

    private fun AudioTrack.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .apply {
                if (artworkUrl.isNotBlank()) {
                    setArtworkUri(Uri.parse(artworkUrl))
                }
            }
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(audioUrl))
            .setMediaMetadata(metadata)
            .build()
    }
}
