package com.example.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AudioTrack
import com.example.model.LyricsUiState
import com.example.model.SourceType
import com.example.ui.components.AnimatedWaveformBars
import com.example.ui.components.SonoraArtwork
import com.example.ui.components.SpotycraftGlassCard
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.SpotyAmber
import com.example.ui.theme.SpotyBrandGradient
import com.example.ui.theme.SpotyGlassBorder
import com.example.ui.theme.SpotyGlassBorderSoft
import com.example.ui.theme.SpotyGlassFill
import com.example.ui.theme.SpotyOnBrand
import com.example.ui.theme.SpotyOrange
import com.example.ui.theme.SpotySurfaceHigh

@Composable
fun EmbeddedSynchronizedLyricsCard(
    track: AudioTrack,
    lyricsState: LyricsUiState,
    currentPositionMs: Long,
    onSeekTo: (Long) -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lines = when (lyricsState) {
        is LyricsUiState.Synced -> lyricsState.lines
        is LyricsUiState.Plain -> lyricsState.lines
        else -> emptyList()
    }

    val activeLineIndex = remember(lines, currentPositionMs) {
        if (lyricsState is LyricsUiState.Synced) {
            lines.indexOfLast { (it.timestampMs ?: Long.MAX_VALUE) <= currentPositionMs + 200L }
        } else {
            -1
        }
    }

    val listState = rememberLazyListState()

    LaunchedEffect(activeLineIndex) {
        if (activeLineIndex >= 1) {
            listState.animateScrollToItem((activeLineIndex - 1).coerceAtLeast(0))
        }
    }

    SpotycraftGlassCard(
        cornerRadius = 28.dp,
        containerColor = Color(0xC2161726),
        borderColor = SpotyOrange.copy(alpha = 0.35f),
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .clickable(onClick = onExpand)
            .testTag("embedded_lyrics_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = SpotyAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Letras em tempo real",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Surface(
                    color = SpotyOrange.copy(alpha = 0.20f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onExpand)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Expandir letras",
                            tint = SpotyAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "EXPANDIR",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = SpotyAmber
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (lyricsState) {
                is LyricsUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = SpotyOrange, modifier = Modifier.size(28.dp))
                    }
                }
                is LyricsUiState.Unavailable -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Letra instrumental ou indisponível",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is LyricsUiState.Synced, is LyricsUiState.Plain -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(lines) { idx, line ->
                            val isActive = idx == activeLineIndex
                            val isPassed = idx < activeLineIndex

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = line.timestampMs != null) {
                                        line.timestampMs?.let(onSeekTo)
                                    }
                                    .padding(vertical = 4.dp, horizontal = 4.dp)
                            ) {
                                if (isActive) {
                                    AnimatedWaveformBars(isPlaying = true, barColor = SpotyAmber)
                                }
                                Text(
                                    text = line.text,
                                    style = if (isActive) {
                                        MaterialTheme.typography.titleLarge
                                    } else {
                                        MaterialTheme.typography.bodyLarge
                                    },
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        isActive -> SpotyAmber
                                        isPassed -> Color.White.copy(alpha = 0.38f)
                                        else -> Color.White.copy(alpha = 0.70f)
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                else -> {
                    Spacer(modifier = Modifier.height(40.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RealTimeSynchronizedLyricsSheet(
    track: AudioTrack,
    lyricsState: LyricsUiState,
    currentPositionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    val lines = when (lyricsState) {
        is LyricsUiState.Synced -> lyricsState.lines
        is LyricsUiState.Plain -> lyricsState.lines
        else -> emptyList()
    }
    val activeLineIndex = remember(lines, currentPositionMs) {
        if (lyricsState is LyricsUiState.Synced) {
            lines.indexOfLast { (it.timestampMs ?: Long.MAX_VALUE) <= currentPositionMs + 250L }
        } else {
            -1
        }
    }

    LaunchedEffect(activeLineIndex) {
        if (activeLineIndex >= 1) {
            listState.animateScrollToItem((activeLineIndex - 2).coerceAtLeast(0))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xF210121C)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // Header: Track thumbnail + Title & Artist + Synced badge + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SonoraArtwork(
                        artworkUrl = track.artworkUrl,
                        contentDescription = track.title,
                        modifier = Modifier.size(46.dp),
                        cornerRadius = 10.dp,
                        isPodcast = track.sourceType == SourceType.PODCAST
                    )
                    Column {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AnimatedWaveformBars(isPlaying = isPlaying, barColor = SpotyAmber)
                            Text(
                                text = "Sincronizado em tempo real",
                                style = MaterialTheme.typography.labelSmall,
                                color = SpotyAmber
                            )
                        }
                    }
                }

                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Fechar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (lyricsState) {
                is LyricsUiState.Idle, is LyricsUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = SpotyOrange)
                            Text(
                                text = "Sincronizando versos com a faixa...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is LyricsUiState.Unavailable -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Letra indisponível para esta faixa no momento.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                is LyricsUiState.Synced, is LyricsUiState.Plain -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(vertical = 40.dp)
                    ) {
                        itemsIndexed(lines) { idx, line ->
                            val isActive = idx == activeLineIndex
                            val isPassed = idx < activeLineIndex

                            Surface(
                                color = if (isActive) SpotyOrange.copy(alpha = 0.18f) else Color.Transparent,
                                border = if (isActive) BorderStroke(1.dp, SpotyOrange.copy(alpha = 0.40f)) else null,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(enabled = line.timestampMs != null) {
                                        line.timestampMs?.let(onSeekTo)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (isActive) {
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(28.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(SpotyAmber)
                                        )
                                    }

                                    Text(
                                        text = line.text,
                                        style = if (isActive) {
                                            MaterialTheme.typography.headlineSmall
                                        } else {
                                            MaterialTheme.typography.titleLarge
                                        },
                                        fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = when {
                                            isActive -> SpotyAmber
                                            isPassed -> Color.White.copy(alpha = 0.35f)
                                            else -> Color.White.copy(alpha = 0.70f)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Bottom mini controller inside LyricsSheet
            Surface(
                color = SpotySurfaceHigh,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, SpotyGlassBorderSoft),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val progress = if (durationMs > 0L) {
                        (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    Slider(
                        value = progress,
                        onValueChange = { frac ->
                            onSeekTo((frac * durationMs).toLong())
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = SpotyAmber,
                            activeTrackColor = SpotyAmber,
                            inactiveTrackColor = SpotyGlassFill
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDurationMs(currentPositionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            IconButton(onClick = onPrevious, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = stringResource(R.string.cd_prev_track),
                                    tint = Color.White
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(SpotyBrandGradient))
                                    .clickable(onClick = onTogglePlayPause),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_play_pause),
                                    tint = SpotyOnBrand,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = stringResource(R.string.cd_next_track),
                                    tint = Color.White
                                )
                            }
                        }

                        Text(
                            text = formatDurationMs(durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
