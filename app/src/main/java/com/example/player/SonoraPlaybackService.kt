package com.example.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object SonoraAudioFxBridge {
    private const val TAG = "SonoraAudioFx"
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET

    private var desiredBands: List<Int> = listOf(0, 0, 0, 0, 0)
    private var desiredBassStrength: Int = 0

    @Synchronized
    fun attachSession(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        if (attachedSessionId == audioSessionId && equalizer != null) return

        releaseEffects()
        attachedSessionId = audioSessionId

        runCatching {
            val eq = Equalizer(0, audioSessionId).apply {
                enabled = true
            }
            equalizer = eq
            applyBandsInternal(eq, desiredBands)
        }.onFailure {
            Log.w(TAG, "Hardware Equalizer unavailable on this audio session: ${it.message}")
        }

        runCatching {
            val bb = BassBoost(0, audioSessionId).apply {
                enabled = desiredBassStrength > 0
                if (strengthSupported) {
                    setStrength(desiredBassStrength.coerceIn(0, 1000).toShort())
                }
            }
            bassBoost = bb
        }.onFailure {
            Log.w(TAG, "Hardware BassBoost unavailable on this audio session: ${it.message}")
        }
    }

    @Synchronized
    fun updateEqualizer(bandsMillibels: List<Int>, bassStrength: Int) {
        desiredBands = bandsMillibels
        desiredBassStrength = bassStrength.coerceIn(0, 1000)

        equalizer?.let { eq ->
            runCatching { applyBandsInternal(eq, desiredBands) }
                .onFailure { Log.w(TAG, "Failed applying EQ bands: ${it.message}") }
        }
        bassBoost?.let { bb ->
            runCatching {
                bb.enabled = desiredBassStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(desiredBassStrength.toShort())
                }
            }.onFailure { Log.w(TAG, "Failed applying BassBoost: ${it.message}") }
        }
    }

    @Synchronized
    fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
    }

    private fun applyBandsInternal(eq: Equalizer, bandsMillibels: List<Int>) {
        val numBands = eq.numberOfBands.toInt()
        val range = eq.bandLevelRange
        val minLevel = range[0].toInt()
        val maxLevel = range[1].toInt()

        for (i in 0 until minOf(numBands, bandsMillibels.size)) {
            val clamped = bandsMillibels[i].coerceIn(minLevel, maxLevel).toShort()
            eq.setBandLevel(i.toShort(), clamped)
        }
    }
}

class SonoraPlaybackService : Service() {

    inner class LocalBinder : Binder() {
        fun getService(): SonoraPlaybackService = this@SonoraPlaybackService
    }

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var exoPlayer: ExoPlayer
        private set

    private var platformMediaSession: MediaSession? = null
    private var currentTitle: String = "Spotycraft"
    private var currentArtist: String = ""
    private var currentAlbum: String = ""
    private var currentArtworkUrl: String = ""
    private var currentArtworkBitmap: Bitmap? = null
    private var artworkFetchJob: Job? = null
    private var isForegroundStarted: Boolean = false

    private val internalListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            SonoraAudioFxBridge.attachSession(audioSessionId)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updatePlatformSessionState()
            refreshNotification(promoteToForeground = isPlaying)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updatePlatformSessionState()
            if (playbackState == Player.STATE_ENDED) {
                refreshNotification(promoteToForeground = false)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val meta = mediaItem?.mediaMetadata
            if (meta != null) {
                currentTitle = meta.title?.toString()?.takeIf { it.isNotBlank() } ?: currentTitle
                currentArtist = meta.artist?.toString().orEmpty()
                currentAlbum = meta.albumTitle?.toString().orEmpty()
                val artUri = meta.artworkUri?.toString().orEmpty()
                if (artUri != currentArtworkUrl) {
                    loadArtworkAsync(artUri)
                }
            }
            updatePlatformSessionMetadata()
            updatePlatformSessionState()
            refreshNotification(promoteToForeground = exoPlayer.isPlaying)
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Spotycraft/1.0")
            .setAllowCrossProtocolRedirects(true)

        exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        exoPlayer.addListener(internalListener)
        SonoraAudioFxBridge.attachSession(exoPlayer.audioSessionId)

        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        platformMediaSession = MediaSession(this, "SonoraMediaSession").apply {
            setSessionActivity(contentIntent)
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    exoPlayer.play()
                }

                override fun onPause() {
                    exoPlayer.pause()
                }

                override fun onSkipToNext() {
                    if (exoPlayer.hasNextMediaItem()) {
                        exoPlayer.seekToNextMediaItem()
                        exoPlayer.play()
                    }
                }

                override fun onSkipToPrevious() {
                    if (exoPlayer.currentPosition > 3500L) {
                        exoPlayer.seekTo(0L)
                    } else if (exoPlayer.hasPreviousMediaItem()) {
                        exoPlayer.seekToPreviousMediaItem()
                        exoPlayer.play()
                    }
                }

                override fun onSeekTo(pos: Long) {
                    exoPlayer.seekTo(pos.coerceAtLeast(0L))
                }

                override fun onStop() {
                    exoPlayer.pause()
                    stopForegroundService(removeNotification = true)
                }
            })
            isActive = true
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY_PAUSE -> {
                if (exoPlayer.isPlaying) {
                    exoPlayer.pause()
                } else {
                    exoPlayer.play()
                }
            }
            ACTION_NEXT -> {
                if (exoPlayer.hasNextMediaItem()) {
                    exoPlayer.seekToNextMediaItem()
                    exoPlayer.play()
                }
            }
            ACTION_PREVIOUS -> {
                if (exoPlayer.currentPosition > 3500L) {
                    exoPlayer.seekTo(0L)
                } else if (exoPlayer.hasPreviousMediaItem()) {
                    exoPlayer.seekToPreviousMediaItem()
                    exoPlayer.play()
                }
            }
            ACTION_STOP -> {
                exoPlayer.pause()
                stopForegroundService(removeNotification = true)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    fun updateNowPlayingInfo(
        title: String,
        artist: String,
        album: String,
        artworkUrl: String = ""
    ) {
        currentTitle = title.ifBlank { "Spotycraft" }
        currentArtist = artist
        currentAlbum = album
        if (artworkUrl != currentArtworkUrl) {
            loadArtworkAsync(artworkUrl)
        }
        updatePlatformSessionMetadata()
        refreshNotification(promoteToForeground = exoPlayer.playWhenReady || exoPlayer.isPlaying)
    }

    private fun loadArtworkAsync(url: String) {
        currentArtworkUrl = url
        artworkFetchJob?.cancel()
        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            currentArtworkBitmap = null
            return
        }
        artworkFetchJob = serviceScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 5000
                        readTimeout = 5000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Spotycraft/1.0")
                    }
                    conn.inputStream.use { stream ->
                        val raw = BitmapFactory.decodeStream(stream) ?: return@use null
                        val maxSide = 256
                        if (raw.width > maxSide || raw.height > maxSide) {
                            Bitmap.createScaledBitmap(raw, maxSide, maxSide, true).also {
                                if (it != raw) raw.recycle()
                            }
                        } else {
                            raw
                        }
                    }
                }.getOrNull()
            }
            if (currentArtworkUrl == url && loaded != null) {
                currentArtworkBitmap = loaded
                updatePlatformSessionMetadata()
                refreshNotification(promoteToForeground = exoPlayer.isPlaying)
            }
        }
    }

    private fun updatePlatformSessionMetadata() {
        val duration = exoPlayer.duration.takeIf { it > 0L } ?: -1L
        val builder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, currentTitle)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, currentArtist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, currentAlbum)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, duration)
        currentArtworkBitmap?.let { bmp ->
            builder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, bmp)
        }
        platformMediaSession?.setMetadata(builder.build())
    }

    private fun updatePlatformSessionState() {
        val stateCode = when {
            exoPlayer.playbackState == Player.STATE_BUFFERING -> PlaybackState.STATE_BUFFERING
            exoPlayer.isPlaying -> PlaybackState.STATE_PLAYING
            exoPlayer.playbackState == Player.STATE_ENDED -> PlaybackState.STATE_STOPPED
            else -> PlaybackState.STATE_PAUSED
        }
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_STOP

        val playbackState = PlaybackState.Builder()
            .setActions(actions)
            .setState(
                stateCode,
                exoPlayer.currentPosition.coerceAtLeast(0L),
                exoPlayer.playbackParameters.speed
            )
            .build()
        platformMediaSession?.setPlaybackState(playbackState)
    }

    private fun refreshNotification(promoteToForeground: Boolean) {
        if (exoPlayer.mediaItemCount == 0 && !promoteToForeground) return
        val notification = buildMediaNotification()
        if (promoteToForeground) {
            runCatching {
                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    0
                }
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
                isForegroundStarted = true
            }.onFailure { err ->
                Log.w(TAG, "Unable to promote playback service to foreground: ${err.message}")
            }
        } else if (isForegroundStarted) {
            val nm = getSystemService(NotificationManager::class.java)
            runCatching { nm?.notify(NOTIFICATION_ID, notification) }
            stopForegroundService(removeNotification = false)
        }
    }

    private fun stopForegroundService(removeNotification: Boolean) {
        if (!isForegroundStarted) return
        isForegroundStarted = false
        val flags = if (removeNotification) {
            ServiceCompat.STOP_FOREGROUND_REMOVE
        } else {
            ServiceCompat.STOP_FOREGROUND_DETACH
        }
        runCatching { ServiceCompat.stopForeground(this, flags) }
    }

    private fun buildMediaNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val prevIntent = serviceActionIntent(ACTION_PREVIOUS, 101)
        val playPauseIntent = serviceActionIntent(ACTION_TOGGLE_PLAY_PAUSE, 102)
        val nextIntent = serviceActionIntent(ACTION_NEXT, 103)

        val isPlaying = exoPlayer.isPlaying || exoPlayer.playWhenReady
        val playPauseIcon = if (isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val playPauseLabel = if (isPlaying) "Pausar" else "Reproduzir"

        val mediaStyle = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        platformMediaSession?.sessionToken?.let { token ->
            mediaStyle.setMediaSession(token)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        currentArtworkBitmap?.let { bmp ->
            builder.setLargeIcon(bmp)
        }

        return builder
            .setSmallIcon(R.drawable.ic_music_note)
            .setContentTitle(currentTitle)
            .setContentText(currentArtist.ifBlank { getString(R.string.app_name) })
            .setContentIntent(openAppIntent)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_media_previous),
                    "Anterior",
                    prevIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, playPauseIcon),
                    playPauseLabel,
                    playPauseIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_media_next),
                    "Próxima",
                    nextIntent
                ).build()
            )
            .setStyle(mediaStyle)
            .build()
    }

    private fun serviceActionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, SonoraPlaybackService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Reprodução de áudio",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Controles do reprodutor Spotycraft"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!::exoPlayer.isInitialized || !exoPlayer.playWhenReady || exoPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        artworkFetchJob?.cancel()
        serviceScope.cancel()
        SonoraAudioFxBridge.releaseEffects()
        stopForegroundService(removeNotification = true)
        platformMediaSession?.run {
            isActive = false
            release()
        }
        platformMediaSession = null
        if (::exoPlayer.isInitialized) {
            exoPlayer.removeListener(internalListener)
            exoPlayer.release()
        }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "SonoraPlaybackSvc"
        private const val CHANNEL_ID = "sonora_playback_channel"
        private const val NOTIFICATION_ID = 7001

        private const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.player.ACTION_TOGGLE_PLAY_PAUSE"
        private const val ACTION_NEXT = "com.example.player.ACTION_NEXT"
        private const val ACTION_PREVIOUS = "com.example.player.ACTION_PREVIOUS"
        private const val ACTION_STOP = "com.example.player.ACTION_STOP"
    }
}
