package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AudioTrack
import com.example.model.PlaybackProgress
import com.example.model.PodcastShow
import com.example.model.SortOption
import com.example.model.UiState
import com.example.player.PlayerUiState
import com.example.ui.components.SonoraArtwork
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.GenreElectronic
import com.example.ui.theme.GenreHipHop
import com.example.ui.theme.GenreLoFi
import com.example.ui.theme.GenrePodcast
import com.example.ui.theme.GenreRnB
import com.example.ui.theme.GenreRock
import com.example.ui.theme.SpotyAmber
import com.example.ui.theme.SpotyGlassBorderSoft
import com.example.ui.theme.SpotyObsidian
import com.example.ui.theme.SpotyOnBrand
import com.example.ui.theme.SpotyOrange
import com.example.ui.theme.SpotySurfaceContainer
import com.example.ui.theme.SpotyViolet
import com.example.viewmodel.ExploreFilterState

private data class CategoryTile(
    val title: String,
    val categoryKey: String,
    val accent: Color
)

private val exploreCategories = listOf(
    CategoryTile("Eletrônica", "Eletrônica", GenreElectronic),
    CategoryTile("Hip-Hop & Trap", "Hip-Hop", GenreHipHop),
    CategoryTile("Lo-Fi & Foco", "Lo-Fi", GenreLoFi),
    CategoryTile("Rock", "Rock", GenreRock),
    CategoryTile("R&B & Soul", "R&B", GenreRnB),
    CategoryTile("Cultura & Tech", "Cultura & Tech", GenrePodcast)
)

private val categoryFilterOptions = listOf(
    "Todas", "Eletrônica", "Hip-Hop", "Lo-Fi", "Rock", "R&B", "Pop", "Cultura & Tech"
)

private val formatFilterOptions = listOf(
    "ALL" to "Todos formatos",
    "COMMUNITY" to "Comunidade",
    "AUDIUS" to "Completas (Audius)",
    "ITUNES" to "Prévias (30s)",
    "PODCAST" to "Só Podcasts"
)

@Composable
fun ExploreScreen(
    exploreState: ExploreFilterState,
    recentSearches: List<String>,
    playerState: PlayerUiState,
    likedTrackIds: Set<String>,
    followedPodcastIds: Set<String>,
    playbackProgressMap: Map<String, PlaybackProgress>,
    selectedPodcast: PodcastShow?,
    podcastEpisodesState: UiState<List<AudioTrack>>,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSelectRecentSearch: (String) -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectFormat: (String) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onClearFilters: () -> Unit,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onEnqueue: (AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onStartRadio: (AudioTrack) -> Unit,
    onGoToArtist: (String) -> Unit,
    onShareTrack: (AudioTrack) -> Unit,
    onOpenPodcast: (PodcastShow) -> Unit,
    onToggleFollowPodcast: (PodcastShow) -> Unit,
    onClosePodcast: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedPodcast != null) {
        PodcastDetailView(
            show = selectedPodcast,
            episodesState = podcastEpisodesState,
            playerState = playerState,
            likedTrackIds = likedTrackIds,
            isFollowed = followedPodcastIds.contains(selectedPodcast.id),
            playbackProgressMap = playbackProgressMap,
            onBack = onClosePodcast,
            onToggleFollow = { onToggleFollowPodcast(selectedPodcast) },
            onPlayTracks = onPlayTracks,
            onPlayNext = onPlayNext,
            onEnqueue = onEnqueue,
            onToggleLike = onToggleLike,
            onAddToPlaylist = onAddToPlaylist,
            onShareTrack = onShareTrack,
            modifier = modifier
        )
        return
    }

    val keyboardController = LocalSoftwareKeyboardController.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showFiltersRow by remember { mutableStateOf(false) }

    LaunchedEffect(exploreState.selectedFormat) {
        if (exploreState.selectedFormat == "PODCAST") {
            selectedTab = 1
        } else if (exploreState.selectedFormat == "AUDIUS" || exploreState.selectedFormat == "ITUNES" || exploreState.selectedFormat == "COMMUNITY") {
            selectedTab = 0
        }
    }

    val filteredTracks = exploreState.filteredTracks
    val filteredPodcasts = exploreState.filteredPodcasts
    val showResults = exploreState.query.isNotBlank() ||
        exploreState.selectedCategory != "Todas" ||
        exploreState.selectedFormat != "ALL"
    val hasMiniPlayer = playerState.currentTrack != null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to SpotyViolet.copy(alpha = 0.14f),
                        0.28f to SpotyObsidian,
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        text = stringResource(R.string.explore_title),
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = exploreState.query,
                        onValueChange = onQueryChange,
                        placeholder = { Text(stringResource(R.string.explore_search_hint)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = SpotyAmber
                            )
                        },
                        trailingIcon = {
                            if (exploreState.query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Limpar busca")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SpotySurfaceContainer.copy(alpha = 0.9f),
                            unfocusedContainerColor = SpotySurfaceContainer.copy(alpha = 0.8f),
                            focusedBorderColor = SpotyOrange,
                            unfocusedBorderColor = SpotyGlassBorderSoft
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                onSearchSubmit()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("explore_search_input")
                    )
                }
            }

            // Sort & Filter Control Bar
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box {
                        Surface(
                            color = SpotySurfaceContainer.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, SpotyGlassBorderSoft),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { showSortMenu = true }
                                .testTag("explore_sort_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = null,
                                    tint = SpotyAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${stringResource(R.string.explore_sort_label)} ${exploreState.sortOption.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.label,
                                            color = if (exploreState.sortOption == option) SpotyAmber
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        showSortMenu = false
                                        onSelectSort(option)
                                    }
                                )
                            }
                        }
                    }

                    Surface(
                        color = if (showFiltersRow || exploreState.activeFilterCount > 0) {
                            SpotyOrange.copy(alpha = 0.18f)
                        } else {
                            SpotySurfaceContainer.copy(alpha = 0.9f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (showFiltersRow || exploreState.activeFilterCount > 0) SpotyOrange.copy(alpha = 0.45f)
                            else SpotyGlassBorderSoft
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { showFiltersRow = !showFiltersRow }
                            .testTag("explore_filter_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = null,
                                tint = if (exploreState.activeFilterCount > 0) SpotyAmber
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (exploreState.activeFilterCount > 0) {
                                    "Filtros (${exploreState.activeFilterCount})"
                                } else {
                                    "Filtros"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (exploreState.activeFilterCount > 0) SpotyAmber
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (exploreState.activeFilterCount > 0) {
                        TextButton(onClick = onClearFilters) {
                            Text(
                                text = stringResource(R.string.explore_clear_filters),
                                style = MaterialTheme.typography.labelMedium,
                                color = SpotyAmber
                            )
                        }
                    }
                }
            }

            if (showFiltersRow || showResults) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(categoryFilterOptions) { cat ->
                                val selected = exploreState.selectedCategory == cat
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectCategory(cat) },
                                    label = { Text(cat) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SpotyOrange,
                                        selectedLabelColor = SpotyOnBrand,
                                        containerColor = SpotySurfaceContainer
                                    ),
                                    border = if (selected) null else BorderStroke(1.dp, SpotyGlassBorderSoft)
                                )
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(formatFilterOptions) { (formatId, label) ->
                                val selected = exploreState.selectedFormat == formatId
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectFormat(formatId) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SpotyAmber,
                                        selectedLabelColor = SpotyOnBrand,
                                        containerColor = SpotySurfaceContainer
                                    ),
                                    border = if (selected) null else BorderStroke(1.dp, SpotyGlassBorderSoft)
                                )
                            }
                        }
                    }
                }
            }

            if (!showResults) {
                if (recentSearches.isNotEmpty()) {
                    item {
                        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.explore_recent_searches),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                TextButton(onClick = onClearRecentSearches) {
                                    Text("Limpar", color = SpotyAmber)
                                }
                            }
                            recentSearches.forEach { term ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectRecentSearch(term) }
                                        .padding(vertical = 4.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = term,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconButton(onClick = { onRemoveRecentSearch(term) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remover busca",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Text(
                        text = stringResource(R.string.explore_categories),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }
                val pairs = exploreCategories.chunked(2)
                items(pairs) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        row.forEach { cat ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = SpotySurfaceContainer,
                                border = BorderStroke(1.dp, cat.accent.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(94.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { onSelectCategory(cat.categoryKey) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    cat.accent.copy(alpha = 0.50f),
                                                    cat.accent.copy(alpha = 0.12f)
                                                )
                                            )
                                        )
                                        .padding(16.dp)
                                ) {
                                    Text(
                                        text = cat.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.align(Alignment.BottomStart)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = Color.Transparent,
                        contentColor = SpotyAmber,
                        indicator = { tabPositions ->
                            if (selectedTab < tabPositions.size) {
                                TabRowDefaults.SecondaryIndicator(
                                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                    color = SpotyOrange
                                )
                            }
                        },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("${stringResource(R.string.explore_tab_music)} (${filteredTracks.size})") }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("${stringResource(R.string.explore_tab_podcasts)} (${filteredPodcasts.size})") }
                        )
                    }
                }

                if (exploreState.isLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = SpotyOrange)
                        }
                    }
                } else if (selectedTab == 0) {
                    if (filteredTracks.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.explore_no_results),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                            )
                        }
                    } else {
                        itemsIndexed(filteredTracks, key = { _, t -> t.id }) { idx, track ->
                            TrackRowItem(
                                track = track,
                                isPlayingNow = playerState.currentTrack?.id == track.id,
                                isActuallyPlaying = playerState.isPlaying,
                                isLiked = likedTrackIds.contains(track.firestoreDocId),
                                playbackProgress = playbackProgressMap[track.firestoreDocId],
                                onPlayClick = { onPlayTracks(filteredTracks, idx) },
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
                } else {
                    if (filteredPodcasts.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.explore_no_results),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                            )
                        }
                    } else {
                        items(filteredPodcasts, key = { it.id }) { show ->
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
                                        artworkUrl = show.artworkUrl,
                                        contentDescription = show.title,
                                        modifier = Modifier.size(64.dp),
                                        cornerRadius = 14.dp,
                                        isPodcast = true
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = show.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = show.author,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${show.genre} • ${show.episodeCount} episódios",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SpotyAmber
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
}

@Composable
fun PodcastDetailView(
    show: PodcastShow,
    episodesState: UiState<List<AudioTrack>>,
    playerState: PlayerUiState,
    likedTrackIds: Set<String>,
    isFollowed: Boolean,
    playbackProgressMap: Map<String, PlaybackProgress>,
    onBack: () -> Unit,
    onToggleFollow: () -> Unit,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onEnqueue: (AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onShareTrack: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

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
                Icon(
                    imageVector = Icons.Rounded.Podcasts,
                    contentDescription = null,
                    tint = SpotyAmber,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = show.genre,
                    style = MaterialTheme.typography.labelLarge,
                    color = SpotyAmber,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onToggleFollow,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isFollowed) SpotyOrange else SpotyGlassBorderSoft
                    ),
                    modifier = Modifier.padding(end = 10.dp)
                ) {
                    Icon(
                        imageVector = if (isFollowed) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                        contentDescription = null,
                        tint = if (isFollowed) SpotyAmber else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isFollowed) stringResource(R.string.podcast_following) else stringResource(R.string.podcast_follow),
                        color = if (isFollowed) SpotyAmber else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SonoraArtwork(
                    artworkUrl = show.artworkUrl,
                    contentDescription = show.title,
                    modifier = Modifier.size(104.dp),
                    cornerRadius = 20.dp,
                    isPodcast = true
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = show.title,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = show.author,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val eps = (episodesState as? UiState.Success)?.data.orEmpty()
                    if (eps.isNotEmpty()) {
                        Button(
                            onClick = { onPlayTracks(eps, 0) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SpotyOrange,
                                contentColor = SpotyOnBrand
                            ),
                            shape = RoundedCornerShape(22.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ouvir último", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.podcast_episodes),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }

        when (episodesState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = SpotyAmber)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.podcast_loading_episodes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Text(
                        text = episodesState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            is UiState.Success -> {
                val episodes = episodesState.data
                if (episodes.isEmpty()) {
                    item {
                        Text(
                            text = "Nenhum episódio de áudio encontrado neste feed RSS.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                } else {
                    itemsIndexed(episodes, key = { _, ep -> ep.id }) { idx, ep ->
                        TrackRowItem(
                            track = ep,
                            isPlayingNow = playerState.currentTrack?.id == ep.id,
                            isActuallyPlaying = playerState.isPlaying,
                            isLiked = likedTrackIds.contains(ep.firestoreDocId),
                            playbackProgress = playbackProgressMap[ep.firestoreDocId],
                            onPlayClick = { onPlayTracks(episodes, idx) },
                            onLikeClick = { onToggleLike(ep) },
                            onPlayNext = { onPlayNext(ep) },
                            onAddToQueue = { onEnqueue(ep) },
                            onAddToPlaylist = { onAddToPlaylist(ep) },
                            onShare = { onShareTrack(ep) },
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    }
                }
            }
        }
    }
}
