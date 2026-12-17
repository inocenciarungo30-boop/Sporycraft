package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AudioTrack
import com.example.model.EqPreset
import com.example.model.LyricsUiState
import com.example.model.SourceType
import com.example.player.PlayerUiState
import com.example.player.RepeatModeState
import com.example.ui.components.SonoraArtwork
import com.example.ui.components.SourceTypeBadge
import com.example.ui.components.SpotycraftGlassCard
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.SpotyAmber
import com.example.ui.theme.SpotyBrandGradient
import com.example.ui.theme.SpotyGlassBorder
import com.example.ui.theme.SpotyGlassBorderSoft
import com.example.ui.theme.SpotyGlassFill
import com.example.ui.theme.SpotyHeartCoral
import com.example.ui.theme.SpotyObsidian
import com.example.ui.theme.SpotyOnBrand
import com.example.ui.theme.SpotyOrange
import com.example.ui.theme.SpotySurfaceContainer
import com.example.ui.theme.SpotySurfaceHigh
import com.example.ui.theme.SpotyTealGlow
import com.example.ui.theme.SpotyViolet
import java.util.Locale
import kotlin.math.sin

private val eqBandLabels = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")
private val speedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
private val sleepOptionsMinutes = listOf(5, 15, 30, 45, 60)

@Composable
fun NowPlayingScreen(
    playerState: PlayerUiState,
    lyricsState: LyricsUiState,
    isLiked: Boolean,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onOpenEqualizer: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onStartSleepTimer: (Int?) -> Unit,
    onToggleSleepAfterTrack: () -> Unit,
    onToggleAbLoop: () -> Unit,
    onStartRadio: (AudioTrack) -> Unit,
    onGoToArtist: (String) -> Unit,
    onShareTrack: (AudioTrack) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onClearUpcomingQueue: () -> Unit,
    onClearError: () -> Unit
) {
    BackHandler(onBack = onCollapse)

    val track = playerState.currentTrack ?: return
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(0f) }

    val durationMs = playerState.durationMs.coerceAtLeast(1L)
    val liveProgress = (playerState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val displayedProgress = if (isScrubbing) scrubProgress else liveProgress
    val displayedPositionMs = if (isScrubbing) {
        (scrubProgress * durationMs).toLong()
    } else {
        playerState.positionMs
    }

    if (showQueueSheet) {
        QueueSheet(
            queue = playerState.queue,
            currentIndex = playerState.currentIndex,
            onDismiss = { showQueueSheet = false },
            onSelectTrack = { idx ->
                onJumpToQueueIndex(idx)
                showQueueSheet = false
            },
            onRemoveTrack = onRemoveFromQueue,
            onMoveItem = onMoveQueueItem,
            onClearUpcoming = onClearUpcomingQueue
        )
    }

    if (showSleepSheet) {
        SleepTimerSheet(
            remainingSec = playerState.sleepTimerRemainingSec,
            afterCurrentTrack = playerState.sleepAfterCurrentTrack,
            onDismiss = { showSleepSheet = false },
            onSelectMinutes = { mins ->
                onStartSleepTimer(mins)
                showSleepSheet = false
            },
            onToggleAfterTrack = {
                onToggleSleepAfterTrack()
                showSleepSheet = false
            }
        )
    }

    if (showSpeedSheet) {
        SpeedSheet(
            currentSpeed = playerState.playbackSpeed,
            onDismiss = { showSpeedSheet = false },
            onSelectSpeed = { speed ->
                onSelectSpeed(speed)
                showSpeedSheet = false
            }
        )
    }

    if (showLyricsSheet) {
        RealTimeSynchronizedLyricsSheet(
            track = track,
            lyricsState = lyricsState,
            currentPositionMs = playerState.positionMs,
            durationMs = playerState.durationMs,
            isPlaying = playerState.isPlaying,
            onTogglePlayPause = onTogglePlayPause,
            onNext = onNext,
            onPrevious = onPrevious,
            onSeekTo = onSeekTo,
            onDismiss = { showLyricsSheet = false }
        )
    }

    // Deep atmospheric backdrop
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        SpotyViolet.copy(alpha = 0.42f),
                        SpotyOrange.copy(alpha = 0.20f),
                        SpotyTealGlow.copy(alpha = 0.55f),
                        SpotyObsidian
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SpotycraftGlassCard(
                cornerRadius = 32.dp,
                containerColor = Color(0x9E141522),
                borderColor = SpotyGlassBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Header inside glass card
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = onCollapse,
                            modifier = Modifier.testTag("now_playing_collapse")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.cd_minimize),
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.player_now_playing),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = track.album.ifBlank { track.genre },
                                style = MaterialTheme.typography.labelSmall,
                                color = SpotyAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onShareTrack(track) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.player_share),
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            IconButton(
                                onClick = { onAddToPlaylist(track) },
                                modifier = Modifier.testTag("now_playing_add_playlist")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                    contentDescription = stringResource(R.string.player_add_to_playlist)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Artwork with floating bottom-right Coral Heart Like button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .aspectRatio(1f)
                    ) {
                        SonoraArtwork(
                            artworkUrl = track.artworkUrl,
                            contentDescription = track.title,
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 26.dp,
                            isPodcast = track.sourceType == SourceType.PODCAST
                        )

                        Surface(
                            shape = CircleShape,
                            color = Color(0xCC11131D),
                            border = BorderStroke(1.dp, SpotyGlassBorder),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            IconButton(
                                onClick = { onToggleLike(track) },
                                modifier = Modifier.testTag("now_playing_like_button")
                            ) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = stringResource(R.string.cd_like_track),
                                    tint = if (isLiked) SpotyHeartCoral else Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Centered Track Title & Clickable Artist
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SourceTypeBadge(track.sourceType)
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyLarge,
                            color = SpotyAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onGoToArtist(track.artist)
                                    onCollapse()
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Quick Enhanced Action Pills: Lyrics, Radio, A-B Loop
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        Surface(
                            color = if (lyricsState is LyricsUiState.Synced || lyricsState is LyricsUiState.Plain) {
                                SpotyOrange.copy(alpha = 0.22f)
                            } else {
                                SpotyGlassFill
                            },
                            border = BorderStroke(1.dp, SpotyGlassBorderSoft),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { showLyricsSheet = true }
                                .testTag("now_playing_lyrics_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lyrics,
                                    contentDescription = stringResource(R.string.player_lyrics),
                                    tint = SpotyAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.player_lyrics),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (track.sourceType != SourceType.LOCAL) {
                            Surface(
                                color = SpotyGlassFill,
                                border = BorderStroke(1.dp, SpotyGlassBorderSoft),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onStartRadio(track) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Radio,
                                        contentDescription = stringResource(R.string.player_radio),
                                        tint = SpotyAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Rádio",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        val abLabel = when {
                            playerState.abLoopStartMs != null && playerState.abLoopEndMs != null -> "A↔B Ativo"
                            playerState.abLoopStartMs != null -> "Marcar B"
                            else -> "Loop A–B"
                        }
                        val abActive = playerState.abLoopStartMs != null
                        Surface(
                            color = if (abActive) SpotyOrange.copy(alpha = 0.24f) else SpotyGlassFill,
                            border = BorderStroke(
                                1.dp,
                                if (abActive) SpotyAmber else SpotyGlassBorderSoft
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(onClick = onToggleAbLoop)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Loop,
                                    contentDescription = abLabel,
                                    tint = if (abActive) SpotyAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = abLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (abActive) SpotyAmber else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Acoustic Spectrum Visualizer
                    StudioSpectrumVisualizer(
                        isPlaying = playerState.isPlaying,
                        eqBands = playerState.eqBandsMillibels,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                    )

                    if (playerState.playbackError != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = SpotyHeartCoral.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, SpotyHeartCoral.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onClearError)
                        ) {
                            Text(
                                text = playerState.playbackError,
                                style = MaterialTheme.typography.bodySmall,
                                color = SpotyHeartCoral,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Scrubber
                    Slider(
                        value = displayedProgress,
                        onValueChange = {
                            isScrubbing = true
                            scrubProgress = it
                        },
                        onValueChangeFinished = {
                            isScrubbing = false
                            onSeekTo((scrubProgress * durationMs).toLong())
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = SpotyAmber,
                            inactiveTrackColor = SpotyGlassFill
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDurationMs(displayedPositionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatDurationMs(playerState.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Main Transport Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(onClick = onToggleShuffle) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = stringResource(R.string.cd_shuffle),
                                tint = if (playerState.shuffleEnabled) SpotyAmber
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (track.sourceType == SourceType.PODCAST) {
                            IconButton(onClick = { onSeekBy(-15_000L) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay10,
                                    contentDescription = "Voltar 15 segundos",
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        } else {
                            IconButton(onClick = onPrevious) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = stringResource(R.string.cd_prev_track),
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            shadowElevation = 12.dp,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(SpotyBrandGradient))
                                .clickable(onClick = onTogglePlayPause)
                                .testTag("now_playing_play_pause")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (playerState.isBuffering) {
                                    CircularProgressIndicator(
                                        color = SpotyOnBrand,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(28.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(R.string.cd_play_pause),
                                        tint = SpotyOnBrand,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }
                        }

                        if (track.sourceType == SourceType.PODCAST) {
                            IconButton(onClick = { onSeekBy(30_000L) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Forward30,
                                    contentDescription = "Avançar 30 segundos",
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        } else {
                            IconButton(onClick = onNext) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = stringResource(R.string.cd_next_track),
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        IconButton(onClick = onCycleRepeat) {
                            val icon = if (playerState.repeatMode == RepeatModeState.ONE) {
                                Icons.Rounded.RepeatOne
                            } else {
                                Icons.Rounded.Repeat
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = stringResource(R.string.cd_repeat),
                                tint = if (playerState.repeatMode != RepeatModeState.OFF) SpotyAmber
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Frosted Pill Utility Dock
                    Surface(
                        color = SpotyGlassFill,
                        border = BorderStroke(1.dp, SpotyGlassBorderSoft),
                        shape = RoundedCornerShape(30.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UtilityDockItem(
                                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                label = "Fila (${playerState.queue.size})",
                                accent = Color.White,
                                isActive = false,
                                onClick = { showQueueSheet = true }
                            )
                            UtilityDockItem(
                                icon = Icons.Rounded.Equalizer,
                                label = "EQ",
                                accent = SpotyAmber,
                                isActive = playerState.eqPreset != EqPreset.FLAT ||
                                    playerState.bassBoostStrength > 0 ||
                                    playerState.crossfadeSeconds > 0,
                                onClick = onOpenEqualizer,
                                modifier = Modifier.testTag("open_equalizer_button")
                            )
                            UtilityDockItem(
                                icon = Icons.Rounded.Speed,
                                label = "${playerState.playbackSpeed}x",
                                accent = SpotyOrange,
                                isActive = playerState.playbackSpeed != 1.0f,
                                onClick = { showSpeedSheet = true }
                            )
                            val sleepLabel = when {
                                playerState.sleepAfterCurrentTrack -> "Fim"
                                playerState.sleepTimerRemainingSec != null -> {
                                    val m = (playerState.sleepTimerRemainingSec + 59) / 60
                                    "${m}m"
                                }
                                else -> "Timer"
                            }
                            UtilityDockItem(
                                icon = Icons.Rounded.Bedtime,
                                label = sleepLabel,
                                accent = SpotyAmber,
                                isActive = playerState.sleepTimerRemainingSec != null || playerState.sleepAfterCurrentTrack,
                                onClick = { showSleepSheet = true }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Real-time Embedded Synchronized Lyrics Card
            EmbeddedSynchronizedLyricsCard(
                track = track,
                lyricsState = lyricsState,
                currentPositionMs = playerState.positionMs,
                onSeekTo = onSeekTo,
                onExpand = { showLyricsSheet = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun UtilityDockItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StudioSpectrumVisualizer(
    isPlaying: Boolean,
    eqBands: List<Int>,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "spectrum")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Canvas(modifier = modifier) {
        val barCount = 28
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)

        for (i in 0 until barCount) {
            val bandIdx = (i * 5) / barCount
            val eqGain = ((eqBands.getOrNull(bandIdx) ?: 0) + 1500) / 3000f
            val wave = if (isPlaying) {
                0.35f + 0.65f * ((sin(phase + i * 0.48f) + 1f) * 0.5f)
            } else {
                0.15f
            }
            val heightRatio = (wave * (0.55f + eqGain * 0.45f)).coerceIn(0.12f, 1f)
            val barHeight = size.height * heightRatio
            val left = i * (barWidth + gap)
            val top = (size.height - barHeight) / 2f

            val color = if (i % 2 == 0) SpotyAmber else SpotyOrange
            drawRoundRect(
                color = color.copy(alpha = if (isPlaying) 0.92f else 0.35f),
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}



@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EqualizerSheet(
    playerState: PlayerUiState,
    onDismiss: () -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onUpdateCustom: (bands: List<Int>, bassBoost: Int) -> Unit,
    onUpdateCrossfade: (Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var localBands by remember(playerState.eqBandsMillibels) {
        mutableStateOf(playerState.eqBandsMillibels)
    }
    var localBass by remember(playerState.bassBoostStrength) {
        mutableStateOf(playerState.bassBoostStrength)
    }
    var localCrossfade by remember(playerState.crossfadeSeconds) {
        mutableIntStateOf(playerState.crossfadeSeconds)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SpotySurfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.player_equalizer),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = playerState.eqPreset.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = SpotyAmber
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EqPreset.entries.filter { it != EqPreset.CUSTOM }.forEach { preset ->
                    FilterChip(
                        selected = playerState.eqPreset == preset,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SpotyOrange,
                            selectedLabelColor = SpotyOnBrand,
                            containerColor = SpotySurfaceHigh
                        ),
                        border = null
                    )
                }
            }

            Surface(
                color = SpotySurfaceHigh,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    eqBandLabels.forEachIndexed { index, label ->
                        val bandValue = localBands.getOrElse(index) { 0 }
                        val dbText = String.format(Locale.US, "%+.1f dB", bandValue / 100f)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.width(64.dp)
                            )
                            Slider(
                                value = bandValue.toFloat(),
                                onValueChange = { newVal ->
                                    val updated = localBands.toMutableList().apply {
                                        while (size < 5) add(0)
                                        this[index] = newVal.toInt()
                                    }
                                    localBands = updated
                                    onUpdateCustom(updated, localBass)
                                },
                                valueRange = -1500f..1500f,
                                colors = SliderDefaults.colors(
                                    thumbColor = SpotyAmber,
                                    activeTrackColor = SpotyAmber
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = dbText,
                                style = MaterialTheme.typography.labelSmall,
                                color = SpotyAmber,
                                modifier = Modifier.width(62.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                color = SpotySurfaceHigh,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.player_bass_boost),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "${localBass / 10}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = SpotyOrange
                        )
                    }
                    Slider(
                        value = localBass.toFloat(),
                        onValueChange = { newVal ->
                            localBass = newVal.toInt()
                            onUpdateCustom(localBands, localBass)
                        },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = SpotyOrange,
                            activeTrackColor = SpotyOrange
                        )
                    )
                }
            }

            Surface(
                color = SpotySurfaceHigh,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.player_crossfade),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (localCrossfade == 0) "Desativado" else "${localCrossfade}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = SpotyAmber
                        )
                    }
                    Slider(
                        value = localCrossfade.toFloat(),
                        onValueChange = { newVal ->
                            localCrossfade = newVal.toInt()
                            onUpdateCrossfade(localCrossfade)
                        },
                        valueRange = 0f..12f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = SpotyAmber,
                            activeTrackColor = SpotyAmber
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(
    queue: List<AudioTrack>,
    currentIndex: Int,
    onDismiss: () -> Unit,
    onSelectTrack: (Int) -> Unit,
    onRemoveTrack: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onClearUpcoming: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SpotySurfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${stringResource(R.string.player_queue)} (${queue.size})",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (queue.size > 1) {
                    TextButton(onClick = onClearUpcoming) {
                        Text("Limpar fila", color = SpotyHeartCoral)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(queue, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                    val isCurrent = idx == currentIndex
                    Surface(
                        color = if (isCurrent) SpotyOrange.copy(alpha = 0.16f) else SpotySurfaceHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTrack(idx) }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SonoraArtwork(
                                artworkUrl = track.artworkUrl,
                                contentDescription = track.title,
                                modifier = Modifier.size(44.dp),
                                cornerRadius = 8.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCurrent) SpotyAmber else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!isCurrent) {
                                if (idx > 0 && idx - 1 != currentIndex) {
                                    IconButton(onClick = { onMoveItem(idx, idx - 1) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowUpward,
                                            contentDescription = "Subir na fila",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (idx < queue.lastIndex && idx + 1 != currentIndex) {
                                    IconButton(onClick = { onMoveItem(idx, idx + 1) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowDownward,
                                            contentDescription = "Descer na fila",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(onClick = { onRemoveTrack(idx) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remover da fila",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepTimerSheet(
    remainingSec: Int?,
    afterCurrentTrack: Boolean,
    onDismiss: () -> Unit,
    onSelectMinutes: (Int?) -> Unit,
    onToggleAfterTrack: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SpotySurfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.player_sleep_timer),
                style = MaterialTheme.typography.headlineSmall
            )
            sleepOptionsMinutes.forEach { mins ->
                Surface(
                    color = SpotySurfaceHigh,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectMinutes(mins) }
                ) {
                    Text(
                        text = "$mins minutos",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            Surface(
                color = if (afterCurrentTrack) SpotyAmber.copy(alpha = 0.2f) else SpotySurfaceHigh,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleAfterTrack)
            ) {
                Text(
                    text = stringResource(R.string.player_sleep_end_of_track),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (afterCurrentTrack) SpotyAmber else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(16.dp)
                )
            }
            if (remainingSec != null || afterCurrentTrack) {
                Surface(
                    color = SpotyHeartCoral.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectMinutes(null) }
                ) {
                    Text(
                        text = stringResource(R.string.player_sleep_off),
                        style = MaterialTheme.typography.titleMedium,
                        color = SpotyHeartCoral,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeedSheet(
    currentSpeed: Float,
    onDismiss: () -> Unit,
    onSelectSpeed: (Float) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SpotySurfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.player_speed),
                style = MaterialTheme.typography.headlineSmall
            )
            speedOptions.forEach { spd ->
                val active = currentSpeed == spd
                Surface(
                    color = if (active) SpotyOrange.copy(alpha = 0.2f) else SpotySurfaceHigh,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSpeed(spd) }
                ) {
                    Text(
                        text = "${spd}x",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (active) SpotyAmber else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
