package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.remote.HomeCatalogData
import com.example.model.AudioTrack
import com.example.model.DailyMix
import com.example.model.ListeningEntry
import com.example.model.PodcastShow
import com.example.model.PublishedTrack
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.player.PlayerUiState
import com.example.ui.components.AnimatedWaveformBars
import com.example.ui.components.SonoraArtwork
import com.example.ui.components.SourceTypeBadge
import com.example.ui.components.SpotycraftBrandLockup
import com.example.ui.components.SpotycraftGlassCard
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.SpotyAmber
import com.example.ui.theme.SpotyBrandGradient
import com.example.ui.theme.SpotyGlassBorder
import com.example.ui.theme.SpotyGlassBorderSoft
import com.example.ui.theme.SpotyObsidian
import com.example.ui.theme.SpotyOnBrand
import com.example.ui.theme.SpotyOrange
import com.example.ui.theme.SpotySurfaceContainer
import com.example.ui.theme.SpotySurfaceHigh
import com.example.ui.theme.SpotyViolet
import java.util.Calendar
import kotlin.math.absoluteValue

private data class HomeFilterChip(
    val id: String,
    val label: String
)

private val homeFilters = listOf(
    HomeFilterChip("Tudo", "Tudo"),
    HomeFilterChip("Electronic", "Eletrônica"),
    HomeFilterChip("Hip-Hop/Rap", "Hip-Hop"),
    HomeFilterChip("Lo-Fi", "Lo-Fi"),
    HomeFilterChip("Rock", "Rock"),
    HomeFilterChip("R&B/Soul", "R&B"),
    HomeFilterChip("Podcasts", "Podcasts")
)

@Composable
fun HomeScreen(
    userProfile: UserProfile?,
    homeCatalogState: UiState<HomeCatalogData>,
    selectedFilter: String,
    historyState: UiState<List<ListeningEntry>>,
    likedTracks: List<AudioTrack>,
    dailyMixes: List<DailyMix>,
    publicTracks: List<PublishedTrack>,
    playerState: PlayerUiState,
    likedTrackIds: Set<String>,
    onSelectFilter: (String) -> Unit,
    onRetryCatalog: () -> Unit,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onEnqueue: (AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onOpenLikedSongs: () -> Unit,
    onStartRadio: (AudioTrack) -> Unit,
    onGoToArtist: (String) -> Unit,
    onShareTrack: (AudioTrack) -> Unit,
    onOpenPodcast: (PodcastShow) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenPublishStudio: () -> Unit,
    onOpenAiVideoVisualizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val greetingRes = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> R.string.home_greeting_morning
            hour < 18 -> R.string.home_greeting_afternoon
            else -> R.string.home_greeting_evening
        }
    }

    val historyTracks = (historyState as? UiState.Success)?.data.orEmpty()
    val hasMiniPlayer = playerState.currentTrack != null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to SpotyOrange.copy(alpha = 0.14f),
                        0.18f to SpotyViolet.copy(alpha = 0.08f),
                        0.42f to SpotyObsidian,
                        1.0f to SpotyObsidian
                    )
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 12.dp,
                bottom = if (hasMiniPlayer) 186.dp else 110.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Spotycraft Header: Logo + Brand + EQ Pill + Profile Avatar
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        SpotycraftBrandLockup(logoSize = 36.dp, showWordmark = true)
                        Spacer(modifier = Modifier.height(2.dp))
                        val listenerName = userProfile?.displayName?.ifBlank { "Ouvinte" } ?: "Ouvinte"
                        Text(
                            text = "${stringResource(greetingRes)}, $listenerName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        color = SpotyOrange.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, SpotyOrange.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(onClick = onOpenPublishStudio)
                            .testTag("home_publish_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudUpload,
                                contentDescription = stringResource(R.string.action_publish_music),
                                tint = SpotyAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Publicar",
                                style = MaterialTheme.typography.labelMedium,
                                color = SpotyAmber
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Surface(
                        color = SpotySurfaceContainer.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, SpotyGlassBorderSoft),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(onClick = onOpenEqualizer)
                            .testTag("home_eq_shortcut")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Equalizer,
                                contentDescription = stringResource(R.string.cd_equalizer),
                                tint = SpotyAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = playerState.eqPreset.displayName.substringBefore(" "),
                                style = MaterialTheme.typography.labelMedium,
                                color = SpotyAmber
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Surface(
                        color = SpotyOrange.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, SpotyOrange.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(onClick = onOpenAiVideoVisualizer)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Gerar Vídeo IA",
                                tint = SpotyAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "IA Vídeo",
                                style = MaterialTheme.typography.labelMedium,
                                color = SpotyAmber
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        shape = CircleShape,
                        color = SpotySurfaceHigh,
                        border = BorderStroke(1.5.dp, Brush.linearGradient(SpotyBrandGradient)),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenProfile)
                            .testTag("home_profile_avatar")
                    ) {
                        val photo = userProfile?.photoUrl
                        if (!photo.isNullOrBlank()) {
                            SubcomposeAsyncImage(
                                model = photo,
                                contentDescription = stringResource(R.string.profile_title),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = (userProfile?.displayName?.firstOrNull() ?: 'S').uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SpotyAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Category Filter Pills
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(homeFilters, key = { it.id }) { chip ->
                        val selected = selectedFilter == chip.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectFilter(chip.id) },
                            label = {
                                Text(
                                    text = chip.label,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SpotyOrange,
                                selectedLabelColor = SpotyOnBrand,
                                containerColor = SpotySurfaceContainer.copy(alpha = 0.85f),
                                labelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            border = if (selected) null else BorderStroke(1.dp, SpotyGlassBorderSoft),
                            shape = RoundedCornerShape(22.dp)
                        )
                    }
                }
            }

            // Main Catalog Content
            when (homeCatalogState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = SpotyOrange)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Sintonizando catálogo em alta fidelidade...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        SpotycraftGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = homeCatalogState.message,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = onRetryCatalog,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SpotyOrange,
                                        contentColor = SpotyOnBrand
                                    ),
                                    shape = RoundedCornerShape(24.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.home_retry), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    val catalog = homeCatalogState.data
                    val allMusic = (catalog.trendingFullTracks + catalog.globalCharts)
                        .distinctBy { it.id }

                    // 2-Column Spotify Quick-Access Grid (Liked Songs pinned + recent/spotlight)
                    val quickAccessTracks = if (historyTracks.isNotEmpty()) {
                        historyTracks.take(if (likedTracks.isNotEmpty()) 5 else 6).map { it.toAudioTrack() }
                    } else {
                        allMusic.take(if (likedTracks.isNotEmpty()) 5 else 6)
                    }
                    if ((quickAccessTracks.isNotEmpty() || likedTracks.isNotEmpty()) && selectedFilter != "Podcasts") {
                        item {
                            QuickAccessGrid(
                                title = if (historyTracks.isNotEmpty()) "Ouvidas recentemente"
                                else stringResource(R.string.home_recent_plays),
                                tracks = quickAccessTracks,
                                likedCount = likedTracks.size,
                                currentTrackId = playerState.currentTrack?.id,
                                isPlaying = playerState.isPlaying,
                                onOpenLikedSongs = onOpenLikedSongs,
                                onPlayIndex = { idx -> onPlayTracks(quickAccessTracks, idx) }
                            )
                        }
                    }

                    // 3D Fanned Coverflow Spotlight Carousel
                    val spotlightTracks = allMusic.take(8)
                    if (spotlightTracks.isNotEmpty() && selectedFilter != "Podcasts") {
                        item {
                            CoverflowSpotlightCarousel(
                                tracks = spotlightTracks,
                                onPlayTracks = onPlayTracks,
                                onShuffleMix = {
                                    if (allMusic.isNotEmpty()) {
                                        onPlayTracks(allMusic.shuffled(), 0)
                                    }
                                }
                            )
                        }
                    }

                    // Made For You — Daily Mixes (Spotify Signature Feature)
                    if (dailyMixes.isNotEmpty() && selectedFilter != "Podcasts") {
                        item {
                            DailyMixesSection(
                                mixes = dailyMixes,
                                onPlayMix = { mix -> onPlayTracks(mix.tracks, 0) }
                            )
                        }
                    }

                    // Community Public Releases
                    if (selectedFilter != "Podcasts") {
                        item {
                            CommunityReleasesSection(
                                publicTracks = publicTracks,
                                onPlayCommunity = { idx ->
                                    val audioList = publicTracks.map { it.toAudioTrack() }
                                    onPlayTracks(audioList, idx)
                                },
                                onOpenPublishStudio = onOpenPublishStudio
                            )
                        }
                    }

                    // Trending Albums / Tracks for You Horizontal Cards
                    if (catalog.trendingFullTracks.isNotEmpty() && selectedFilter != "Podcasts") {
                        item {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_trending_full),
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    TextButton(onClick = { onPlayTracks(catalog.trendingFullTracks, 0) }) {
                                        Text("Tocar tudo", color = SpotyAmber)
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    itemsIndexed(
                                        catalog.trendingFullTracks,
                                        key = { _, item -> item.id }
                                    ) { idx, track ->
                                        Column(
                                            modifier = Modifier
                                                .width(156.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                                .clickable { onPlayTracks(catalog.trendingFullTracks, idx) }
                                        ) {
                                            Box {
                                                SonoraArtwork(
                                                    artworkUrl = track.artworkUrl,
                                                    contentDescription = track.title,
                                                    modifier = Modifier.size(156.dp),
                                                    cornerRadius = 18.dp
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(8.dp)
                                                ) {
                                                    SourceTypeBadge(track.sourceType)
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = track.title,
                                                style = MaterialTheme.typography.titleSmall,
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
                                    }
                                }
                            }
                        }
                    }

                    // Popular Podcasts Carousel
                    if (catalog.podcasts.isNotEmpty()) {
                        item {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Podcasts,
                                        contentDescription = null,
                                        tint = SpotyAmber,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.home_popular_podcasts),
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(catalog.podcasts, key = { it.id }) { show ->
                                        Column(
                                            modifier = Modifier
                                                .width(150.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                                .clickable { onOpenPodcast(show) }
                                        ) {
                                            SonoraArtwork(
                                                artworkUrl = show.artworkUrl,
                                                contentDescription = show.title,
                                                modifier = Modifier.size(150.dp),
                                                cornerRadius = 18.dp,
                                                isPodcast = true
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = show.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = show.author,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Global Charts List
                    if (catalog.globalCharts.isNotEmpty() && selectedFilter != "Podcasts") {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.home_global_charts),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                TextButton(onClick = { onPlayTracks(catalog.globalCharts, 0) }) {
                                    Text("Tocar tudo", color = SpotyAmber)
                                }
                            }
                        }
                        itemsIndexed(
                            catalog.globalCharts,
                            key = { _, item -> item.id }
                        ) { idx, track ->
                            TrackRowItem(
                                track = track,
                                isPlayingNow = playerState.currentTrack?.id == track.id,
                                isActuallyPlaying = playerState.isPlaying,
                                isLiked = likedTrackIds.contains(track.firestoreDocId),
                                onPlayClick = { onPlayTracks(catalog.globalCharts, idx) },
                                onLikeClick = { onToggleLike(track) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onEnqueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onStartRadio = { onStartRadio(track) },
                                onGoToArtist = { onGoToArtist(track.artist) },
                                onShare = { onShareTrack(track) },
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private sealed interface QuickAccessEntry {
    data class LikedCard(val count: Int) : QuickAccessEntry
    data class TrackTile(val track: AudioTrack, val index: Int) : QuickAccessEntry
}

@Composable
private fun QuickAccessGrid(
    title: String,
    tracks: List<AudioTrack>,
    likedCount: Int,
    currentTrackId: String?,
    isPlaying: Boolean,
    onOpenLikedSongs: () -> Unit,
    onPlayIndex: (Int) -> Unit
) {
    val entries = buildList<QuickAccessEntry> {
        if (likedCount > 0) {
            add(QuickAccessEntry.LikedCard(likedCount))
        }
        tracks.forEachIndexed { idx, track ->
            add(QuickAccessEntry.TrackTile(track, idx))
        }
    }.take(6)

    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))
        val rows = entries.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { entry ->
                        when (entry) {
                            is QuickAccessEntry.LikedCard -> {
                                Surface(
                                    color = SpotySurfaceContainer.copy(alpha = 0.9f),
                                    border = BorderStroke(1.dp, SpotyOrange.copy(alpha = 0.4f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(56.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(onClick = onOpenLikedSongs)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .background(Brush.linearGradient(SpotyBrandGradient)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Favorite,
                                                contentDescription = null,
                                                tint = SpotyOnBrand,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Text(
                                            text = "${stringResource(R.string.library_liked_songs)} (${entry.count})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = SpotyAmber,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 10.dp)
                                        )
                                    }
                                }
                            }

                            is QuickAccessEntry.TrackTile -> {
                                val track = entry.track
                                val active = track.id == currentTrackId
                                Surface(
                                    color = if (active) SpotySurfaceHigh else SpotySurfaceContainer.copy(alpha = 0.85f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) SpotyOrange.copy(alpha = 0.45f) else SpotyGlassBorderSoft
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(56.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onPlayIndex(entry.index) }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        SonoraArtwork(
                                            artworkUrl = track.artworkUrl,
                                            contentDescription = track.title,
                                            modifier = Modifier.size(56.dp),
                                            cornerRadius = 12.dp
                                        )
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (active) SpotyAmber else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 10.dp)
                                        )
                                        if (active) {
                                            AnimatedWaveformBars(
                                                isPlaying = isPlaying,
                                                modifier = Modifier.padding(end = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyMixesSection(
    mixes: List<DailyMix>,
    onPlayMix: (DailyMix) -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = SpotyAmber,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.home_daily_mixes),
                style = MaterialTheme.typography.titleLarge
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(mixes, key = { it.id }) { mix ->
                val accent = Color(mix.accentHex)
                val coverUrl = mix.tracks.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty()
                Column(
                    modifier = Modifier
                        .width(156.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onPlayMix(mix) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(156.dp)
                            .clip(RoundedCornerShape(18.dp))
                    ) {
                        SonoraArtwork(
                            artworkUrl = coverUrl,
                            contentDescription = mix.title,
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 18.dp
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            accent.copy(alpha = 0.65f)
                                        )
                                    )
                                )
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = mix.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = SpotyAmber,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = mix.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CoverflowSpotlightCarousel(
    tracks: List<AudioTrack>,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit,
    onShuffleMix: () -> Unit
) {
    val initialPage = if (tracks.size > 2) 1 else 0
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { tracks.size })
    val density = LocalDensity.current.density
    val activeTrack = tracks.getOrElse(pagerState.currentPage) { tracks.first() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            SpotyOrange.copy(alpha = 0.24f),
                            SpotyViolet.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = SpotyOrange.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, SpotyAmber.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.home_featured_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = SpotyAmber,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 82.dp),
                pageSpacing = (-8).dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp)
            ) { page ->
                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                val absOffset = pageOffset.absoluteValue.coerceIn(0f, 1.5f)
                val scale = lerp(1f, 0.80f, absOffset.coerceIn(0f, 1f))
                val alpha = lerp(1f, 0.58f, absOffset.coerceIn(0f, 1f))
                val rotationY = (pageOffset * -18f).coerceIn(-26f, 26f)
                val track = tracks[page]

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SpotySurfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (absOffset < 0.3f) SpotyGlassBorder else SpotyGlassBorderSoft
                    ),
                    shadowElevation = if (absOffset < 0.3f) 16.dp else 4.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(1f - absOffset.coerceIn(0f, 1f))
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                            this.rotationY = rotationY
                            cameraDistance = 12f * density
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .clickable { onPlayTracks(tracks, page) }
                ) {
                    SonoraArtwork(
                        artworkUrl = track.artworkUrl,
                        contentDescription = track.title,
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 24.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = activeTrack.title,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${activeTrack.artist} • ${activeTrack.genre}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { onPlayTracks(tracks, pagerState.currentPage) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SpotyOrange,
                        contentColor = SpotyOnBrand
                    ),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.home_play_now),
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    color = SpotySurfaceContainer.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, SpotyGlassBorder),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(onClick = onShuffleMix)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = SpotyAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.home_mix_queue),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityReleasesSection(
    publicTracks: List<PublishedTrack>,
    onPlayCommunity: (Int) -> Unit,
    onOpenPublishStudio: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = SpotyAmber,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.home_community_releases),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onOpenPublishStudio) {
                Text("+ Publicar", color = SpotyAmber)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (publicTracks.isEmpty()) {
            SpotycraftGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenPublishStudio)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(SpotyBrandGradient)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            tint = SpotyOnBrand
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Publique sua música para o público",
                            style = MaterialTheme.typography.titleSmall,
                            color = SpotyAmber
                        )
                        Text(
                            text = "Compartilhe suas faixas independentes com qualquer ouvinte no Spotycraft.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(publicTracks, key = { _, item -> "pub_${item.id}" }) { idx, pub ->
                    val audio = pub.toAudioTrack()
                    Column(
                        modifier = Modifier
                            .width(156.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onPlayCommunity(idx) }
                    ) {
                        Box {
                            SonoraArtwork(
                                artworkUrl = audio.artworkUrl,
                                contentDescription = audio.title,
                                modifier = Modifier.size(156.dp),
                                cornerRadius = 18.dp
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                            ) {
                                SourceTypeBadge(audio.sourceType)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = audio.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${audio.artist} • ${pub.playsCount} plays",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

