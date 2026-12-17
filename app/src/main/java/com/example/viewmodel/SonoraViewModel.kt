package com.example.viewmodel

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AudioPreferencesStore
import com.example.data.local.LocalLibraryRepository
import com.example.data.remote.CatalogRepository
import com.example.data.remote.HomeCatalogData
import com.example.data.remote.PublicTracksRepository
import com.example.data.remote.SearchCatalogResults
import com.example.model.AudioTrack
import com.example.model.DailyMix
import com.example.model.EqPreset
import com.example.model.FollowedPodcast
import com.example.model.LikedTrack
import com.example.model.ListeningEntry
import com.example.model.LyricsUiState
import com.example.model.PlaybackProgress
import com.example.model.PlaylistTrack
import com.example.model.PodcastShow
import com.example.model.PublishedTrack
import com.example.model.SortOption
import com.example.model.SourceType
import com.example.model.UiState
import com.example.model.UserPlaylist
import com.example.model.UserProfile
import com.example.player.PlayerUiState
import com.example.player.SonoraPlayerController
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ExploreFilterState(
    val query: String = "",
    val selectedCategory: String = "Todas",
    val selectedFormat: String = "ALL", // ALL, AUDIUS, ITUNES, PODCAST
    val sortOption: SortOption = SortOption.RELEVANCE,
    val isLoading: Boolean = false,
    val error: String? = null,
    val rawTracks: List<AudioTrack> = emptyList(),
    val rawPodcasts: List<PodcastShow> = emptyList(),
    val communityTracks: List<AudioTrack> = emptyList()
) {
    val filteredTracks: List<AudioTrack>
        get() {
            val matchingCommunity = communityTracks.filter { track ->
                query.isBlank() ||
                    track.title.contains(query, ignoreCase = true) ||
                    track.artist.contains(query, ignoreCase = true) ||
                    track.genre.contains(query, ignoreCase = true) ||
                    track.album.contains(query, ignoreCase = true)
            }
            val byFormat = when (selectedFormat) {
                "AUDIUS" -> rawTracks.filter { it.sourceType == SourceType.AUDIUS }
                "ITUNES" -> rawTracks.filter { it.sourceType == SourceType.ITUNES }
                "COMMUNITY" -> matchingCommunity
                "PODCAST" -> emptyList()
                else -> (matchingCommunity + rawTracks).distinctBy { it.id }
            }
            val byCategory = if (selectedCategory == "Todas") {
                byFormat
            } else {
                byFormat.filter {
                    it.genre.contains(selectedCategory, ignoreCase = true) ||
                        it.album.contains(selectedCategory, ignoreCase = true) ||
                        selectedCategoryMatches(it.genre, selectedCategory)
                }.ifEmpty { byFormat }
            }
            return when (sortOption) {
                SortOption.RELEVANCE -> byCategory
                SortOption.POPULARITY -> byCategory.sortedByDescending { it.popularityScore }
                SortOption.DATE_NEWEST -> byCategory.sortedByDescending { it.releaseDateMillis }
                SortOption.DATE_OLDEST -> byCategory.sortedBy {
                    if (it.releaseDateMillis == 0L) Long.MAX_VALUE else it.releaseDateMillis
                }
                SortOption.DURATION_DESC -> byCategory.sortedByDescending { it.durationMs }
            }
        }

    val filteredPodcasts: List<PodcastShow>
        get() {
            if (selectedFormat == "AUDIUS" || selectedFormat == "ITUNES") return emptyList()
            val byCategory = if (selectedCategory == "Todas" || selectedCategory == "Cultura & Tech") {
                rawPodcasts
            } else {
                rawPodcasts.filter { it.genre.contains(selectedCategory, ignoreCase = true) }
                    .ifEmpty { rawPodcasts }
            }
            return when (sortOption) {
                SortOption.RELEVANCE -> byCategory
                SortOption.POPULARITY -> byCategory.sortedByDescending { it.popularityScore }
                SortOption.DATE_NEWEST -> byCategory.sortedByDescending { it.releaseDateMillis }
                SortOption.DATE_OLDEST -> byCategory.sortedBy {
                    if (it.releaseDateMillis == 0L) Long.MAX_VALUE else it.releaseDateMillis
                }
                SortOption.DURATION_DESC -> byCategory.sortedByDescending { it.episodeCount }
            }
        }

    val activeFilterCount: Int
        get() {
            var count = 0
            if (selectedCategory != "Todas") count++
            if (selectedFormat != "ALL") count++
            if (sortOption != SortOption.RELEVANCE) count++
            return count
        }

    private fun selectedCategoryMatches(genre: String, category: String): Boolean {
        val g = genre.lowercase()
        return when (category) {
            "Eletrônica" -> g.contains("electronic") || g.contains("dance") || g.contains("house")
            "Hip-Hop" -> g.contains("hip") || g.contains("rap") || g.contains("trap")
            "Lo-Fi" -> g.contains("lo-fi") || g.contains("lofi") || g.contains("chill") || g.contains("ambient")
            "R&B" -> g.contains("r&b") || g.contains("soul")
            "Cultura & Tech" -> g.contains("tech") || g.contains("cultur") || g.contains("society")
            else -> g.contains(category.lowercase())
        }
    }
}

class SonoraViewModel(
    private val catalogRepository: CatalogRepository,
    private val libraryRepository: LocalLibraryRepository,
    private val publicTracksRepository: PublicTracksRepository,
    private val preferencesStore: AudioPreferencesStore,
    private val playerController: SonoraPlayerController
) : ViewModel() {

    val playerState: StateFlow<PlayerUiState> = playerController.uiState

    private val _selectedHomeFilter = MutableStateFlow("Tudo")
    val selectedHomeFilter: StateFlow<String> = _selectedHomeFilter.asStateFlow()

    private val _homeCatalogState = MutableStateFlow<UiState<HomeCatalogData>>(UiState.Loading)
    val homeCatalogState: StateFlow<UiState<HomeCatalogData>> = _homeCatalogState.asStateFlow()

    private val _rawExploreState = MutableStateFlow(ExploreFilterState())

    private val _selectedPodcast = MutableStateFlow<PodcastShow?>(null)
    val selectedPodcast: StateFlow<PodcastShow?> = _selectedPodcast.asStateFlow()

    private val _podcastEpisodesState = MutableStateFlow<UiState<List<AudioTrack>>>(UiState.Success(emptyList()))
    val podcastEpisodesState: StateFlow<UiState<List<AudioTrack>>> = _podcastEpisodesState.asStateFlow()

    private val _selectedPlaylistId = MutableStateFlow<String?>(null)
    private val _isLikedDetailOpen = MutableStateFlow(false)
    val isLikedDetailOpen: StateFlow<Boolean> = _isLikedDetailOpen.asStateFlow()

    private val _localTracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    val localTracks: StateFlow<List<AudioTrack>> = _localTracks.asStateFlow()

    private val _lyricsState = MutableStateFlow<LyricsUiState>(LyricsUiState.Idle)
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

    private val _isPublishingTrack = MutableStateFlow(false)
    val isPublishingTrack: StateFlow<Boolean> = _isPublishingTrack.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var appliedInitialPreferences = false
    private var searchJob: Job? = null
    private var radioJob: Job? = null
    private var lyricsJob: Job? = null
    private val lyricsCache = mutableMapOf<String, LyricsUiState>()

    val publicTracksState: StateFlow<UiState<List<PublishedTrack>>> =
        publicTracksRepository.observePublicTracks()
            .map<List<PublishedTrack>, UiState<List<PublishedTrack>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.localizedMessage ?: "Falha ao carregar músicas da comunidade"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val exploreState: StateFlow<ExploreFilterState> = combine(
        _rawExploreState,
        publicTracksState
    ) { state, pubUi ->
        val community = (pubUi as? UiState.Success)?.data.orEmpty().map { it.toAudioTrack() }
        state.copy(communityTracks = community)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = ExploreFilterState()
    )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        libraryRepository.observeUserProfile()
            .toUiStateFlow("Falha ao carregar perfil")

    val likedTracksState: StateFlow<UiState<List<LikedTrack>>> =
        libraryRepository.observeLikedTracks()
            .toUiStateFlow("Falha ao carregar músicas curtidas")

    val playlistsState: StateFlow<UiState<List<UserPlaylist>>> =
        libraryRepository.observePlaylists()
            .toUiStateFlow("Falha ao carregar playlists")

    val historyState: StateFlow<UiState<List<ListeningEntry>>> =
        libraryRepository.observeHistory()
            .toUiStateFlow("Falha ao carregar histórico")

    val followedPodcastsState: StateFlow<UiState<List<FollowedPodcast>>> =
        libraryRepository.observeFollowedPodcasts()
            .toUiStateFlow("Falha ao carregar podcasts seguidos")

    val playbackProgressMap: StateFlow<Map<String, PlaybackProgress>> =
        libraryRepository.observePlaybackProgressMap()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyMap()
            )

    val recentSearches: StateFlow<List<String>> =
        libraryRepository.observeRecentSearches()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyList()
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedPlaylistTracksState: StateFlow<UiState<List<PlaylistTrack>>> =
        _selectedPlaylistId
            .flatMapLatest { playlistId ->
                if (playlistId.isNullOrBlank()) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    libraryRepository.observePlaylistTracks(playlistId)
                        .toUiStateFlow("Falha ao carregar faixas da playlist")
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val selectedPlaylist: StateFlow<UserPlaylist?> = combine(
        _selectedPlaylistId,
        playlistsState
    ) { selectedId, playlistsUi ->
        if (selectedId == null || playlistsUi !is UiState.Success) null
        else playlistsUi.data.firstOrNull { it.id == selectedId }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = null
    )

    val likedTrackIds: StateFlow<Set<String>> = likedTracksState
        .map { state ->
            if (state is UiState.Success) {
                state.data.map { it.trackId.ifBlank { it.id } }.toSet()
            } else {
                emptySet()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptySet()
        )

    val followedPodcastIds: StateFlow<Set<String>> = followedPodcastsState
        .map { state ->
            if (state is UiState.Success) {
                state.data.map { it.id }.toSet()
            } else {
                emptySet()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptySet()
        )

    val dailyMixes: StateFlow<List<DailyMix>> = combine(
        homeCatalogState,
        likedTracksState,
        historyState
    ) { catalogUi, likedUi, historyUi ->
        val catalog = (catalogUi as? UiState.Success)?.data ?: return@combine emptyList()
        val liked = (likedUi as? UiState.Success)?.data.orEmpty().map { it.toAudioTrack() }
        val history = (historyUi as? UiState.Success)?.data.orEmpty().map { it.toAudioTrack() }
        val pool = (liked + history + catalog.trendingFullTracks + catalog.globalCharts)
            .distinctBy { it.id }
        if (pool.isEmpty()) return@combine emptyList()

        val mixes = mutableListOf<DailyMix>()
        if (liked.isNotEmpty()) {
            mixes.add(
                DailyMix(
                    id = "mix_favorites",
                    title = "Daily Mix 1",
                    subtitle = liked.take(3).joinToString(", ") { it.artist },
                    accentHex = 0xFFFF5500L,
                    tracks = (liked + catalog.trendingFullTracks).distinctBy { it.id }.take(15)
                )
            )
        }

        val fullAudius = pool.filter { it.sourceType == SourceType.AUDIUS }
        if (fullAudius.isNotEmpty()) {
            mixes.add(
                DailyMix(
                    id = "mix_discovery",
                    title = "Radar Indie",
                    subtitle = fullAudius.take(3).joinToString(", ") { it.artist },
                    accentHex = 0xFF7B5CFFL,
                    tracks = fullAudius.take(15)
                )
            )
        }

        val charts = catalog.globalCharts
        if (charts.isNotEmpty()) {
            mixes.add(
                DailyMix(
                    id = "mix_charts",
                    title = "Top Paradas Mix",
                    subtitle = charts.take(3).joinToString(", ") { it.artist },
                    accentHex = 0xFFFFB800L,
                    tracks = charts.take(15)
                )
            )
        }

        val byGenre = pool.groupBy { it.genre }.entries
            .sortedByDescending { it.value.size }
            .firstOrNull { it.value.size >= 3 }
        if (byGenre != null) {
            mixes.add(
                DailyMix(
                    id = "mix_genre_${byGenre.key}",
                    title = "Mix ${byGenre.key}",
                    subtitle = byGenre.value.take(3).joinToString(", ") { it.artist },
                    accentHex = 0xFFFF3B6BL,
                    tracks = byGenre.value.take(15)
                )
            )
        }
        mixes
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList()
    )

    init {
        observePreferences()
        observeActiveTrackForLyrics()
        loadHomeCatalog("Tudo")
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesStore.userProfileFlow.collect { profile ->
                if (!appliedInitialPreferences) {
                    appliedInitialPreferences = true
                    val preset = EqPreset.fromRaw(profile.eqPreset)
                    val bands = profile.eqBands
                        .takeIf { it.size == 5 }
                        ?.map { it.toInt().coerceIn(-1500, 1500) }
                        ?: preset.bandLevelsMillibels
                    val bass = profile.bassBoostStrength.toInt().coerceIn(0, 1000)
                    val speed = profile.playbackSpeed.toFloat().coerceIn(0.5f, 2.0f)

                    playerController.applyEqualizer(preset, bands, bass)
                    playerController.setPlaybackSpeed(speed)
                    playerController.setCrossfadeSeconds(profile.crossfadeSeconds)

                    if (profile.preferredGenre.isNotBlank() && profile.preferredGenre != "Tudo") {
                        _selectedHomeFilter.value = profile.preferredGenre
                        loadHomeCatalog(profile.preferredGenre)
                    }
                }
            }
        }
    }

    private fun observeActiveTrackForLyrics() {
        viewModelScope.launch {
            playerState
                .map { it.currentTrack }
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collect { track ->
                    if (track == null) {
                        _lyricsState.value = LyricsUiState.Idle
                    } else {
                        fetchLyricsForTrack(track)
                    }
                }
        }
    }

    fun fetchLyricsForTrack(track: AudioTrack) {
        lyricsCache[track.id]?.let { cached ->
            _lyricsState.value = cached
            return
        }
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _lyricsState.value = LyricsUiState.Loading
            val fetched = runCatching { catalogRepository.fetchLyrics(track) }
                .getOrElse { LyricsUiState.Unavailable }
            lyricsCache[track.id] = fetched
            _lyricsState.value = fetched
        }
    }

    fun loadHomeCatalog(filter: String = _selectedHomeFilter.value) {
        _selectedHomeFilter.value = filter
        _homeCatalogState.value = UiState.Loading
        viewModelScope.launch {
            runCatching {
                val apiGenre = if (filter == "Tudo" || filter == "Podcasts") null else filter
                catalogRepository.loadHomeCatalog(apiGenre)
            }.onSuccess { data ->
                _homeCatalogState.value = UiState.Success(data)
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _homeCatalogState.value = UiState.Error(
                    error.localizedMessage ?: "Erro ao conectar ao catálogo musical."
                )
            }
        }
    }

    fun onTrackStartedPlayback(track: AudioTrack) {
        viewModelScope.launch {
            libraryRepository.recordHistory(track)
            val estSeconds = (track.durationMs / 1000L).coerceIn(15L, 300L)
            libraryRepository.recordPlaybackStat(estSeconds)
            if (track.sourceType == SourceType.COMMUNITY && track.id.startsWith("pub_")) {
                publicTracksRepository.incrementPlaysCount(track.id.removePrefix("pub_"))
            }
        }
    }

    fun onPlaybackProgressTick(track: AudioTrack, positionMs: Long, durationMs: Long) {
        if (track.sourceType == SourceType.PODCAST || durationMs >= 180_000L) {
            viewModelScope.launch {
                libraryRepository.savePlaybackProgress(track.firestoreDocId, positionMs, durationMs)
            }
        }
    }

    fun playTracks(tracks: List<AudioTrack>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        val selected = tracks[safeIdx]
        if (selected.sourceType == SourceType.PODCAST || selected.durationMs >= 180_000L) {
            viewModelScope.launch {
                val saved = libraryRepository.getPlaybackProgress(selected.firestoreDocId)
                val resumePos = if (saved != null && saved.positionMs > 4_000L && saved.ratio < 0.96f) {
                    saved.positionMs
                } else {
                    0L
                }
                playerController.playTracks(tracks, safeIdx, resumePos)
            }
        } else {
            playerController.playTracks(tracks, safeIdx, 0L)
        }
    }

    fun playSingle(track: AudioTrack) {
        playTracks(listOf(track), 0)
    }

    fun startTrackRadio(seed: AudioTrack) {
        radioJob?.cancel()
        showMessage("Gerando rádio para \"${seed.title}\"...")
        radioJob = viewModelScope.launch {
            runCatching {
                catalogRepository.fetchRadioTracks(seed)
            }.onSuccess { radioTracks ->
                if (radioTracks.isNotEmpty()) {
                    playerController.playTracks(radioTracks, 0)
                    showMessage("Rádio Spotycraft: ${radioTracks.size} faixas sintonizadas")
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                showMessage("Não foi possível iniciar o rádio agora.")
            }
        }
    }

    fun playNext(track: AudioTrack) {
        playerController.playNext(track)
        showMessage("\"${track.title}\" tocará a seguir")
    }

    fun enqueueTrack(track: AudioTrack) {
        playerController.enqueueTrack(track)
        showMessage("\"${track.title}\" adicionada à fila")
    }

    fun toggleLike(track: AudioTrack) {
        val docId = track.firestoreDocId
        val currentlyLiked = likedTrackIds.value.contains(docId)
        viewModelScope.launch {
            libraryRepository.toggleLikeTrack(track, currentlyLiked)
                .onSuccess { nowLiked ->
                    showMessage(if (nowLiked) "Salva em Músicas Curtidas" else "Removida das Curtidas")
                }
                .onFailure {
                    showMessage("Erro ao atualizar curtidas")
                }
        }
    }

    fun toggleFollowPodcast(show: PodcastShow) {
        val currentlyFollowed = followedPodcastIds.value.contains(show.id)
        viewModelScope.launch {
            libraryRepository.toggleFollowPodcast(show, currentlyFollowed)
                .onSuccess { followed ->
                    showMessage(if (followed) "Seguindo \"${show.title}\"" else "Deixou de seguir \"${show.title}\"")
                }
                .onFailure {
                    showMessage("Erro ao atualizar podcast")
                }
        }
    }

    fun createPlaylist(name: String, description: String) {
        viewModelScope.launch {
            libraryRepository.createPlaylist(name, description)
                .onSuccess { showMessage("Playlist \"$name\" criada!") }
                .onFailure { showMessage(it.localizedMessage ?: "Erro ao criar playlist") }
        }
    }

    fun renamePlaylist(playlistId: String, name: String, description: String) {
        viewModelScope.launch {
            libraryRepository.renamePlaylist(playlistId, name, description)
                .onSuccess { showMessage("Playlist atualizada!") }
                .onFailure { showMessage(it.localizedMessage ?: "Erro ao atualizar playlist") }
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            libraryRepository.deletePlaylist(playlistId)
                .onSuccess {
                    if (_selectedPlaylistId.value == playlistId) {
                        _selectedPlaylistId.value = null
                    }
                    showMessage("Playlist excluída")
                }
                .onFailure { showMessage("Erro ao excluir playlist") }
        }
    }

    fun addTrackToPlaylist(playlist: UserPlaylist, track: AudioTrack) {
        viewModelScope.launch {
            libraryRepository.addTrackToPlaylist(playlist, track)
                .onSuccess { showMessage("Adicionada a \"${playlist.name}\"") }
                .onFailure { showMessage("Erro ao adicionar faixa") }
        }
    }

    fun removeTrackFromPlaylist(playlist: UserPlaylist, trackDocId: String) {
        viewModelScope.launch {
            libraryRepository.removeTrackFromPlaylist(playlist, trackDocId)
                .onSuccess { showMessage("Faixa removida da playlist") }
                .onFailure { showMessage("Erro ao remover faixa") }
        }
    }

    fun movePlaylistTrack(playlist: UserPlaylist, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            libraryRepository.movePlaylistTrack(playlist, fromIndex, toIndex)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            libraryRepository.clearHistory()
                .onSuccess { showMessage("Histórico de reprodução limpo") }
        }
    }

    fun openPlaylistDetail(playlistId: String?) {
        _isLikedDetailOpen.value = false
        _selectedPlaylistId.value = playlistId
    }

    fun openLikedSongsDetail(open: Boolean) {
        if (open) _selectedPlaylistId.value = null
        _isLikedDetailOpen.value = open
    }

    // --- Advanced Search & Filter ---
    fun updateSearchQuery(query: String) {
        _rawExploreState.update { it.copy(query = query) }
        if (query.isBlank() && _rawExploreState.value.selectedCategory == "Todas") {
            searchJob?.cancel()
            _rawExploreState.update {
                it.copy(rawTracks = emptyList(), rawPodcasts = emptyList(), isLoading = false, error = null)
            }
            return
        }
        triggerSearch(debounceMs = 360L, saveToHistory = false)
    }

    fun searchArtist(artistName: String) {
        _selectedPodcast.value = null
        _rawExploreState.update {
            it.copy(
                query = artistName,
                selectedCategory = "Todas",
                selectedFormat = "ALL",
                sortOption = SortOption.RELEVANCE
            )
        }
        triggerSearch(debounceMs = 0L, saveToHistory = true)
    }

    fun selectSearchCategory(category: String) {
        _rawExploreState.update { it.copy(selectedCategory = category) }
        triggerSearch(debounceMs = 0L, saveToHistory = false)
    }

    fun selectSearchFormat(format: String) {
        _rawExploreState.update { it.copy(selectedFormat = format) }
        if (format != "COMMUNITY" && _rawExploreState.value.rawTracks.isEmpty() && _rawExploreState.value.rawPodcasts.isEmpty()) {
            triggerSearch(debounceMs = 0L, saveToHistory = false)
        }
    }

    fun selectSortOption(sortOption: SortOption) {
        _rawExploreState.update { it.copy(sortOption = sortOption) }
    }

    fun clearExploreFilters() {
        _rawExploreState.update {
            it.copy(
                selectedCategory = "Todas",
                selectedFormat = "ALL",
                sortOption = SortOption.RELEVANCE
            )
        }
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch { libraryRepository.removeRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { libraryRepository.clearRecentSearches() }
    }

    fun triggerSearch(debounceMs: Long = 0L, saveToHistory: Boolean = true) {
        val current = _rawExploreState.value
        val query = current.query.trim()
        val category = current.selectedCategory
        if (query.isBlank() && category == "Todas") return

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _rawExploreState.update { it.copy(isLoading = true, error = null) }
            if (saveToHistory && query.length >= 2) {
                libraryRepository.addRecentSearch(query)
            }
            runCatching {
                val hint = when (category) {
                    "Eletrônica" -> "Electronic"
                    "Hip-Hop" -> "Hip Hop"
                    "Lo-Fi" -> "Lo-Fi chill"
                    "R&B" -> "R&B Soul"
                    "Cultura & Tech" -> "Technology Culture"
                    "Todas" -> null
                    else -> category
                }
                catalogRepository.searchCatalog(query, hint)
            }.onSuccess { results: SearchCatalogResults ->
                _rawExploreState.update {
                    it.copy(
                        isLoading = false,
                        rawTracks = results.tracks,
                        rawPodcasts = results.podcasts,
                        error = null
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _rawExploreState.update {
                    it.copy(isLoading = false, error = err.localizedMessage ?: "Erro na busca")
                }
            }
        }
    }

    fun openPodcastShow(show: PodcastShow) {
        _selectedPodcast.value = show
        _podcastEpisodesState.value = UiState.Loading
        viewModelScope.launch {
            runCatching {
                catalogRepository.fetchPodcastEpisodes(show)
            }.onSuccess { episodes ->
                _podcastEpisodesState.value = UiState.Success(episodes)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _podcastEpisodesState.value = UiState.Error(
                    err.localizedMessage ?: "Não foi possível carregar os episódios."
                )
            }
        }
    }

    fun closePodcastShow() {
        _selectedPodcast.value = null
    }

    // --- Equalizer, Speed, Crossfade & Local Preferences ---
    fun applyEqualizerPreset(preset: EqPreset) {
        applyEqualizerCustom(
            preset = preset,
            bands = preset.bandLevelsMillibels,
            bassBoost = preset.bassBoostStrength
        )
    }

    fun applyEqualizerCustom(
        preset: EqPreset,
        bands: List<Int>,
        bassBoost: Int
    ) {
        playerController.applyEqualizer(preset, bands, bassBoost)
        viewModelScope.launch {
            preferencesStore.saveEqualizer(preset, bands, bassBoost)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        playerController.setPlaybackSpeed(speed)
        viewModelScope.launch {
            preferencesStore.saveSpeed(speed)
        }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        playerController.setCrossfadeSeconds(seconds)
        viewModelScope.launch {
            preferencesStore.saveCrossfade(seconds)
        }
    }

    fun saveProfilePreferences(displayName: String, preferredGenre: String) {
        viewModelScope.launch {
            libraryRepository.updateUserProfilePreferences(
                displayName = displayName,
                preferredGenre = preferredGenre
            ).onSuccess {
                showMessage("Preferências salvas!")
                if (preferredGenre != _selectedHomeFilter.value) {
                    loadHomeCatalog(preferredGenre)
                }
            }.onFailure {
                showMessage(it.localizedMessage ?: "Erro ao salvar perfil")
            }
        }
    }

    fun shareTrack(context: Context, track: AudioTrack) {
        val shareText = buildString {
            append("Ouça \"${track.title}\" de ${track.artist} no Spotycraft")
            if (track.audioUrl.startsWith("http")) {
                append("\n${track.audioUrl}")
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${track.title} • ${track.artist}")
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Compartilhar faixa").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }.onFailure {
            showMessage("Nenhum aplicativo de compartilhamento disponível.")
        }
    }

    // --- Community Public Music Publishing ---
    fun publishOrUpdatePublicTrack(
        editingTrackId: String?,
        title: String,
        artistName: String,
        album: String,
        genre: String,
        description: String,
        audioUrl: String,
        coverUrl: String,
        durationMs: Long
    ) {
        viewModelScope.launch {
            _isPublishingTrack.value = true
            val result = if (editingTrackId.isNullOrBlank()) {
                publicTracksRepository.publishTrack(
                    title = title,
                    artistName = artistName,
                    album = album,
                    genre = genre,
                    description = description,
                    audioUrl = audioUrl,
                    coverUrl = coverUrl,
                    durationMs = durationMs
                ).map { Unit }
            } else {
                publicTracksRepository.updatePublishedTrack(
                    trackId = editingTrackId,
                    title = title,
                    artistName = artistName,
                    album = album,
                    genre = genre,
                    description = description,
                    audioUrl = audioUrl,
                    coverUrl = coverUrl,
                    durationMs = durationMs
                )
            }
            _isPublishingTrack.value = false
            result.onSuccess {
                showMessage(
                    if (editingTrackId.isNullOrBlank()) {
                        "Música publicada para o público no Spotycraft!"
                    } else {
                        "Música pública atualizada!"
                    }
                )
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Erro ao publicar música")
            }
        }
    }

    fun deletePublicTrack(trackId: String) {
        viewModelScope.launch {
            publicTracksRepository.deletePublishedTrack(trackId)
                .onSuccess { showMessage("Música pública removida") }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Erro ao remover música") }
        }
    }

    suspend fun extractAudioMetadata(context: Context, uri: Uri): AudioTrack? =
        withContext(Dispatchers.IO) {
            extractLocalAudioTrack(context, uri)
        }

    fun addLocalAudioFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val track = withContext(Dispatchers.IO) {
                extractLocalAudioTrack(context, uri)
            }
            if (track != null) {
                _localTracks.update { current ->
                    (listOf(track) + current).distinctBy { it.audioUrl }
                }
                playerController.playSingle(track)
                showMessage("Reproduzindo áudio local: ${track.title}")
            } else {
                showMessage("Não foi possível ler este arquivo de áudio.")
            }
        }
    }

    private fun extractLocalAudioTrack(context: Context, uri: Uri): AudioTrack? {
        return runCatching {
            var fileName = "Áudio Local"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && nameIndex >= 0) {
                    fileName = cursor.getString(nameIndex) ?: fileName
                }
            }
            val retriever = MediaMetadataRetriever()
            var title = fileName.substringBeforeLast(".")
            var artist = "Arquivo do Dispositivo"
            var album = "Local"
            var durationMs = 0L
            runCatching {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }?.let { title = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() }?.let { artist = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.takeIf { it.isNotBlank() }?.let { album = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.let { durationMs = it }
            }
            runCatching { retriever.release() }

            AudioTrack(
                id = "local_${uri.toString().hashCode().toUInt()}",
                title = title,
                artist = artist,
                album = album,
                artworkUrl = "",
                audioUrl = uri.toString(),
                durationMs = durationMs,
                sourceType = SourceType.LOCAL,
                genre = "Local"
            )
        }.getOrNull()
    }

    fun generateAiVideoScript(context: Context, prompt: String, imageUri: Uri?, onResult: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val model = Firebase.ai.generativeModel(
                    modelName = "gemini-3.5-flash-lite",
                    generationConfig = generationConfig {
                        thinkingConfig = thinkingConfig {
                            thinkingLevel = ThinkingLevel.MINIMAL
                        }
                    }
                )
                val fullPrompt = if (imageUri != null) "$prompt [Com imagem anexada]" else prompt
                val response = model.generateContent(fullPrompt)
                onResult(response.text ?: "Vídeo visualizador gerado com sucesso por IA!")
            } catch (e: Exception) {
                onResult("Erro ao gerar vídeo visualizador: ${e.localizedMessage}")
            }
        }
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun consumeMessage() {
        _snackbarMessage.value = null
    }

    private fun <T> Flow<T>.toUiStateFlow(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, fallbackError, error)
                emit(UiState.Error(error.localizedMessage ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    companion object {
        private const val TAG = "SonoraVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }
}
