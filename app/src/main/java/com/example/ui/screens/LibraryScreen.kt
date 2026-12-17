package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AudioTrack
import com.example.model.FollowedPodcast
import com.example.model.LibrarySortOption
import com.example.model.LikedTrack
import com.example.model.ListeningEntry
import com.example.model.PlaybackProgress
import com.example.model.PlaylistTrack
import com.example.model.PodcastShow
import com.example.model.PublishedTrack
import com.example.model.UiState
import com.example.model.UserPlaylist
import com.example.model.UserProfile
import com.example.player.PlayerUiState
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.SonoraArtwork
import com.example.ui.components.SpotycraftGlassCard
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.SpotyAmber
import com.example.ui.theme.SpotyBrandGradient
import com.example.ui.theme.SpotyGlassBorderSoft
import com.example.ui.theme.SpotyHeartCoral
import com.example.ui.theme.SpotyObsidian
import com.example.ui.theme.SpotyOnBrand
import com.example.ui.theme.SpotyOrange
import com.example.ui.theme.SpotySurfaceContainer

private val libraryFilters = listOf("Tudo", "Playlists", "Publicadas", "Curtidas", "Podcasts", "Histórico", "Local")

@Composable
fun LibraryScreen(
    userProfile: UserProfile?,
    playlistsState: UiState<List<UserPlaylist>>,
    likedTracksState: UiState<List<LikedTrack>>,
    historyState: UiState<List<ListeningEntry>>,
    followedPodcastsState: UiState<List<FollowedPodcast>>,
    publicTracks: List<PublishedTrack>,
    localTracks: List<AudioTrack>,
    selectedPlaylist: UserPlaylist?,
    selectedPlaylistTracksState: UiState<List<PlaylistTrack>>,
    isLikedDetailOpen: Boolean,
    playbackProgressMap: Map<String, PlaybackProgress>,
    playerState: PlayerUiState,
    likedTrackIds: Set<String>,
    onOpenPlaylist: (String?) -> Unit,
    onOpenLikedSongs: (Boolean) -> Unit,
    onCreatePlaylist: (String, String) -> Unit,
    onRenamePlaylist: (String, String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRemoveFromPlaylist: (UserPlaylist, String) -> Unit,
    onMovePlaylistTrack: (UserPlaylist, Int, Int) -> Unit,
    onClearHistory: () -> Unit,
    onOpenPodcast: (PodcastShow) -> Unit,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onEnqueue: (AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onStartRadio: (AudioTrack) -> Unit,
    onGoToArtist: (String) -> Unit,
    onShareTrack: (AudioTrack) -> Unit,
    onPickLocalAudioUri: (Uri) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenPublishStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val likedTracks = (likedTracksState as? UiState.Success)?.data.orEmpty().map { it.toAudioTrack() }

    if (isLikedDetailOpen) {
        LikedSongsDetailView(
            likedTracks = likedTracks,
            playerState = playerState,
            playbackProgressMap = playbackProgressMap,
            onBack = { onOpenLikedSongs(false) },
            onPlayTracks = onPlayTracks,
            onPlayNext = onPlayNext,
            onEnqueue = onEnqueue,
            onToggleLike = onToggleLike,
            onAddToPlaylist = onAddToPlaylist,
            onStartRadio = onStartRadio,
            onGoToArtist = onGoToArtist,
            onShareTrack = onShareTrack,
            modifier = modifier
        )
        return
    }

    if (selectedPlaylist != null) {
        PlaylistDetailView(
            playlist = selectedPlaylist,
            tracksState = selectedPlaylistTracksState,
            playerState = playerState,
            likedTrackIds = likedTrackIds,
            playbackProgressMap = playbackProgressMap,
            onBack = { onOpenPlaylist(null) },
            onRename = { newName, newDesc ->
                onRenamePlaylist(selectedPlaylist.id, newName, newDesc)
            },
            onDelete = { onDeletePlaylist(selectedPlaylist.id) },
            onRemoveTrack = { trackDocId -> onRemoveFromPlaylist(selectedPlaylist, trackDocId) },
            onMoveTrack = { fromIdx, toIdx -> onMovePlaylistTrack(selectedPlaylist, fromIdx, toIdx) },
            onPlayTracks = onPlayTracks,
            onPlayNext = onPlayNext,
            onEnqueue = onEnqueue,
            onToggleLike = onToggleLike,
            onAddToPlaylist = onAddToPlaylist,
            onStartRadio = onStartRadio,
            onGoToArtist = onGoToArtist,
            onShareTrack = onShareTrack,
            modifier = modifier
        )
        return
    }

    var activeFilter by remember { mutableStateOf("Tudo") }
    var sortOption by remember { mutableStateOf(LibrarySortOption.RECENT) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val localAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onPickLocalAudioUri(uri)
        }
    }

    val rawPlaylists = (playlistsState as? UiState.Success)?.data.orEmpty()
    val playlists = remember(rawPlaylists, sortOption) {
        when (sortOption) {
            LibrarySortOption.RECENT -> rawPlaylists
            LibrarySortOption.ALPHABETICAL -> rawPlaylists.sortedBy { it.name.lowercase() }
        }
    }
    val historyTracks = (historyState as? UiState.Success)?.data.orEmpty().map { it.toAudioTrack() }
    val followedPodcasts = (followedPodcastsState as? UiState.Success)?.data.orEmpty()
    val communityAudio = remember(publicTracks) { publicTracks.map { it.toAudioTrack() } }
    val hasMiniPlayer = playerState.currentTrack != null

    if (showCreateDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, desc ->
                onCreatePlaylist(name, desc)
                showCreateDialog = false
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to SpotyOrange.copy(alpha = 0.12f),
                        0.26f to SpotyObsidian,
                        1.0f to SpotyObsidian
                    )
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 14.dp,
                bottom = if (hasMiniPlayer) 186.dp else 110.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.library_title),
                            style = MaterialTheme.typography.headlineLarge
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenProfile)
                                .padding(vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = SpotyAmber,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.profile_sync_badge),
                                style = MaterialTheme.typography.bodySmall,
                                color = SpotyAmber
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenPublishStudio,
                        modifier = Modifier.testTag("library_publish_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = stringResource(R.string.action_publish_music),
                            tint = SpotyAmber
                        )
                    }

                    IconButton(
                        onClick = { localAudioPicker.launch(arrayOf("audio/*")) },
                        modifier = Modifier.testTag("open_local_audio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = stringResource(R.string.library_open_local),
                            tint = SpotyAmber
                        )
                    }

                    IconButton(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("create_playlist_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.library_new_playlist),
                            tint = SpotyOrange
                        )
                    }
                }
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(libraryFilters) { filter ->
                        val selected = activeFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { activeFilter = filter },
                            label = { Text(filter) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SpotyOrange,
                                selectedLabelColor = SpotyOnBrand,
                                containerColor = SpotySurfaceContainer
                            ),
                            border = if (selected) null else BorderStroke(1.dp, SpotyGlassBorderSoft)
                        )
                    }
                }
            }

            if (activeFilter == "Tudo" || activeFilter == "Curtidas") {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = SpotySurfaceContainer,
                        border = BorderStroke(1.dp, SpotyOrange.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { onOpenLikedSongs(true) }
                    ) {
                        Row(
                            modifier = Modifier
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            SpotyOrange.copy(alpha = 0.25f),
                                            SpotySurfaceContainer
                                        )
                                    )
                                )
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Brush.linearGradient(SpotyBrandGradient)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Favorite,
                                    contentDescription = null,
                                    tint = SpotyOnBrand,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.library_liked_songs),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${likedTracks.size} faixas curtidas",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (likedTracks.isNotEmpty()) {
                                IconButton(onClick = { onPlayTracks(likedTracks.shuffled(), 0) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shuffle,
                                        contentDescription = stringResource(R.string.cd_shuffle),
                                        tint = SpotyAmber
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (activeFilter == "Tudo" || activeFilter == "Publicadas") {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.home_community_releases),
                            style = MaterialTheme.typography.titleLarge
                        )
                        OutlinedButton(
                            onClick = onOpenPublishStudio,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, SpotyGlassBorderSoft)
                        ) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp), tint = SpotyAmber)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Publicar", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                if (communityAudio.isEmpty() && activeFilter == "Publicadas") {
                    item {
                        Text(
                            text = "Nenhuma faixa publicada ainda. Toque em Publicar para enviar a sua!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                } else if (communityAudio.isNotEmpty() && (activeFilter == "Publicadas" || activeFilter == "Tudo")) {
                    val shownCommunity = if (activeFilter == "Tudo") communityAudio.take(3) else communityAudio
                    itemsIndexed(shownCommunity, key = { _, t -> "lib_pub_${t.id}" }) { idx, track ->
                        TrackRowItem(
                            track = track,
                            isPlayingNow = playerState.currentTrack?.id == track.id,
                            isActuallyPlaying = playerState.isPlaying,
                            isLiked = likedTrackIds.contains(track.firestoreDocId),
                            onPlayClick = { onPlayTracks(communityAudio, idx) },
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

            if (activeFilter == "Tudo" || activeFilter == "Playlists") {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.library_playlists),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    sortOption = if (sortOption == LibrarySortOption.RECENT) {
                                        LibrarySortOption.ALPHABETICAL
                                    } else {
                                        LibrarySortOption.RECENT
                                    }
                                }
                            ) {
                                Text(sortOption.label, color = SpotyAmber)
                            }
                            OutlinedButton(
                                onClick = { showCreateDialog = true },
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, SpotyGlassBorderSoft)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = SpotyAmber)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.action_create), color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }

                if (playlistsState is UiState.Loading) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = SpotyOrange)
                        }
                    }
                } else if (playlists.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.library_empty_playlists),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                } else {
                    items(playlists, key = { it.id }) { playlist ->
                        Surface(
                            color = SpotySurfaceContainer,
                            border = BorderStroke(1.dp, SpotyGlassBorderSoft),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onOpenPlaylist(playlist.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SonoraArtwork(
                                    artworkUrl = playlist.coverUrl,
                                    contentDescription = playlist.name,
                                    modifier = Modifier.size(56.dp),
                                    cornerRadius = 14.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playlist.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (playlist.description.isNotBlank()) {
                                            "${playlist.trackCount} faixas • ${playlist.description}"
                                        } else {
                                            "${playlist.trackCount} faixas"
                                        },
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

            if ((activeFilter == "Tudo" || activeFilter == "Podcasts") && followedPodcasts.isNotEmpty()) {
                item {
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
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Podcasts Seguidos",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                }
                items(followedPodcasts, key = { "pod_${it.id}" }) { pod ->
                    val show = pod.toPodcastShow()
                    Surface(
                        color = SpotySurfaceContainer,
                        border = BorderStroke(1.dp, SpotyGlassBorderSoft),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenPodcast(show) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SonoraArtwork(
                                artworkUrl = pod.artworkUrl,
                                contentDescription = pod.title,
                                modifier = Modifier.size(56.dp),
                                cornerRadius = 14.dp,
                                isPodcast = true
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pod.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${pod.author} • ${pod.genre}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else if (activeFilter == "Podcasts" && followedPodcasts.isEmpty()) {
                item {
                    Text(
                        text = "Siga podcasts na página do programa para acompanhá-los aqui.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            if (activeFilter == "Curtidas") {
                if (likedTracks.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.library_empty_likes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                } else {
                    itemsIndexed(likedTracks, key = { _, t -> "liked_${t.id}" }) { idx, track ->
                        TrackRowItem(
                            track = track,
                            isPlayingNow = playerState.currentTrack?.id == track.id,
                            isActuallyPlaying = playerState.isPlaying,
                            isLiked = true,
                            playbackProgress = playbackProgressMap[track.firestoreDocId],
                            onPlayClick = { onPlayTracks(likedTracks, idx) },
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

            if (activeFilter == "Tudo" || activeFilter == "Local") {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Áudios do Dispositivo",
                            style = MaterialTheme.typography.titleLarge
                        )
                        OutlinedButton(
                            onClick = { localAudioPicker.launch(arrayOf("audio/*")) },
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, SpotyGlassBorderSoft)
                        ) {
                            Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp), tint = SpotyAmber)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Importar", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                if (localTracks.isEmpty() && activeFilter == "Local") {
                    item {
                        Text(
                            text = "Toque em Importar para abrir arquivos MP3, FLAC, WAV ou M4A do seu dispositivo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                } else {
                    itemsIndexed(localTracks, key = { _, t -> t.id }) { idx, track ->
                        TrackRowItem(
                            track = track,
                            isPlayingNow = playerState.currentTrack?.id == track.id,
                            isActuallyPlaying = playerState.isPlaying,
                            isLiked = likedTrackIds.contains(track.firestoreDocId),
                            onPlayClick = { onPlayTracks(localTracks, idx) },
                            onLikeClick = { onToggleLike(track) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onEnqueue(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onShare = { onShareTrack(track) },
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    }
                }
            }

            if ((activeFilter == "Tudo" || activeFilter == "Histórico") && historyTracks.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Histórico Recente",
                            style = MaterialTheme.typography.titleLarge
                        )
                        TextButton(onClick = onClearHistory) {
                            Text("Limpar", color = SpotyHeartCoral)
                        }
                    }
                }
                itemsIndexed(historyTracks, key = { _, t -> "hist_${t.id}" }) { idx, track ->
                    TrackRowItem(
                        track = track,
                        isPlayingNow = playerState.currentTrack?.id == track.id,
                        isActuallyPlaying = playerState.isPlaying,
                        isLiked = likedTrackIds.contains(track.firestoreDocId),
                        playbackProgress = playbackProgressMap[track.firestoreDocId],
                        onPlayClick = { onPlayTracks(historyTracks, idx) },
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

            if (userProfile != null && activeFilter == "Tudo") {
                item {
                    SpotycraftGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(onClick = onOpenProfile)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = stringResource(R.string.library_stats_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = SpotyAmber
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "${userProfile.tracksPlayedCount}",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = SpotyOrange
                                    )
                                    Text(
                                        text = "Faixas reproduzidas",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column {
                                    Text(
                                        text = "${userProfile.totalListeningSeconds / 60} min",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Tempo estimado",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = playerState.eqPreset.displayName.substringBefore(" "),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SpotyAmber
                                    )
                                    Text(
                                        text = "Equalizador ativo",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
fun LikedSongsDetailView(
    likedTracks: List<AudioTrack>,
    playerState: PlayerUiState,
    playbackProgressMap: Map<String, PlaybackProgress>,
    onBack: () -> Unit,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onEnqueue: (AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onStartRadio: (AudioTrack) -> Unit,
    onGoToArtist: (String) -> Unit,
    onShareTrack: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var filterQuery by remember { mutableStateOf("") }
    val filtered = remember(likedTracks, filterQuery) {
        if (filterQuery.isBlank()) likedTracks
        else likedTracks.filter {
            it.title.contains(filterQuery, ignoreCase = true) ||
                it.artist.contains(filterQuery, ignoreCase = true)
        }
    }
    val hasMiniPlayer = playerState.currentTrack != null

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = if (hasMiniPlayer) 186.dp else 110.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back)
                    )
                }
                Text(
                    text = stringResource(R.string.library_liked_songs),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(136.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(SpotyBrandGradient)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = SpotyOnBrand,
                        modifier = Modifier.size(62.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.library_liked_songs),
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "${likedTracks.size} faixas salvas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (likedTracks.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { onPlayTracks(filtered.ifEmpty { likedTracks }, 0) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SpotyOrange,
                                contentColor = SpotyOnBrand
                            ),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reproduzir", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onPlayTracks(likedTracks.shuffled(), 0) },
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, SpotyGlassBorderSoft)
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = SpotyAmber)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Aleatório", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = { Text("Filtrar nas curtidas...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = SpotyAmber) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.library_empty_likes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                )
            }
        } else {
            itemsIndexed(filtered, key = { _, t -> "liked_detail_${t.id}" }) { idx, track ->
                TrackRowItem(
                    track = track,
                    isPlayingNow = playerState.currentTrack?.id == track.id,
                    isActuallyPlaying = playerState.isPlaying,
                    isLiked = true,
                    playbackProgress = playbackProgressMap[track.firestoreDocId],
                    onPlayClick = { onPlayTracks(filtered, idx) },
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

@Composable
fun PlaylistDetailView(
    playlist: UserPlaylist,
    tracksState: UiState<List<PlaylistTrack>>,
    playerState: PlayerUiState,
    likedTrackIds: Set<String>,
    playbackProgressMap: Map<String, PlaybackProgress>,
    onBack: () -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: () -> Unit,
    onRemoveTrack: (String) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onEnqueue: (AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onStartRadio: (AudioTrack) -> Unit,
    onGoToArtist: (String) -> Unit,
    onShareTrack: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var filterQuery by remember { mutableStateOf("") }

    val allRawItems = (tracksState as? UiState.Success)?.data.orEmpty()
    val filteredRawItems = remember(allRawItems, filterQuery) {
        if (filterQuery.isBlank()) allRawItems
        else allRawItems.filter {
            it.title.contains(filterQuery, ignoreCase = true) ||
                it.artist.contains(filterQuery, ignoreCase = true)
        }
    }
    val tracks = remember(filteredRawItems) { filteredRawItems.map { it.toAudioTrack() } }
    val hasMiniPlayer = playerState.currentTrack != null

    if (showRenameDialog) {
        CreatePlaylistDialog(
            initialName = playlist.name,
            initialDescription = playlist.description,
            isRename = true,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName, newDesc ->
                onRename(newName, newDesc)
                showRenameDialog = false
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = SpotySurfaceContainer,
            title = { Text("Excluir playlist?") },
            text = { Text("Deseja excluir \"${playlist.name}\"? Essa ação não pode ser desfeita.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SpotyHeartCoral,
                        contentColor = SpotyOnBrand
                    )
                ) {
                    Text(stringResource(R.string.action_delete), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = if (hasMiniPlayer) 186.dp else 110.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { showRenameDialog = true }) {
                    Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_rename))
                }
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = SpotyHeartCoral
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SonoraArtwork(
                    artworkUrl = playlist.coverUrl,
                    contentDescription = playlist.name,
                    modifier = Modifier.size(148.dp),
                    cornerRadius = 22.dp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.headlineMedium
                )
                if (playlist.description.isNotBlank()) {
                    Text(
                        text = playlist.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                if (tracks.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { onPlayTracks(tracks, 0) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SpotyOrange,
                                contentColor = SpotyOnBrand
                            ),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reproduzir", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onPlayTracks(tracks.shuffled(), 0) },
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, SpotyGlassBorderSoft)
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = SpotyAmber)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Aleatório", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                if (allRawItems.size > 3) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        placeholder = { Text("Buscar na playlist...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = SpotyAmber) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        when (tracksState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = SpotyOrange)
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Text(
                        text = tracksState.message,
                        color = SpotyHeartCoral,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            is UiState.Success -> {
                if (filteredRawItems.isEmpty()) {
                    item {
                        Text(
                            text = if (allRawItems.isEmpty()) {
                                "Esta playlist ainda está vazia. Use o menu (⋮) em qualquer faixa para adicioná-la."
                            } else {
                                "Nenhuma faixa corresponde ao filtro."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                        )
                    }
                } else {
                    itemsIndexed(filteredRawItems, key = { _, item -> item.id }) { idx, plTrack ->
                        val audio = plTrack.toAudioTrack()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackRowItem(
                                track = audio,
                                isPlayingNow = playerState.currentTrack?.id == audio.id,
                                isActuallyPlaying = playerState.isPlaying,
                                isLiked = likedTrackIds.contains(audio.firestoreDocId),
                                playbackProgress = playbackProgressMap[audio.firestoreDocId],
                                onPlayClick = { onPlayTracks(tracks, idx) },
                                onLikeClick = { onToggleLike(audio) },
                                onPlayNext = { onPlayNext(audio) },
                                onAddToQueue = { onEnqueue(audio) },
                                onAddToPlaylist = { onAddToPlaylist(audio) },
                                onStartRadio = { onStartRadio(audio) },
                                onGoToArtist = { onGoToArtist(audio.artist) },
                                onShare = { onShareTrack(audio) },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 10.dp)
                            )
                            if (filterQuery.isBlank() && allRawItems.size > 1) {
                                if (idx > 0) {
                                    IconButton(onClick = { onMoveTrack(idx, idx - 1) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowUpward,
                                            contentDescription = "Subir faixa",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (idx < allRawItems.lastIndex) {
                                    IconButton(onClick = { onMoveTrack(idx, idx + 1) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowDownward,
                                            contentDescription = "Descer faixa",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { onRemoveTrack(plTrack.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.RemoveCircleOutline,
                                    contentDescription = "Remover da playlist",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
