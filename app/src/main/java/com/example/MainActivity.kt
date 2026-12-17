package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.AudioPreferencesStore
import com.example.data.local.LocalLibraryRepository
import com.example.data.local.SonoraDatabase
import com.example.data.remote.CatalogRepository
import com.example.data.remote.PublicTracksRepository
import com.example.model.AudioTrack
import com.example.model.EqPreset
import com.example.model.UiState
import com.example.player.SonoraPlayerController
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.SpotycraftBrandLockup
import com.example.ui.screens.EqualizerSheet
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.ProfileSyncSheet
import com.example.ui.screens.PublishTrackSheet
import com.example.ui.theme.SonoraTheme
import com.example.ui.theme.SpotyAmber
import com.example.ui.theme.SpotyGlassBorder
import com.example.ui.theme.SpotyObsidian
import com.example.ui.theme.SpotyOrange
import com.example.ui.theme.SpotySurface
import com.example.viewmodel.SonoraViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.serialization.Serializable

@Serializable
sealed interface SonoraRoute {
    @Serializable
    data object Home : SonoraRoute

    @Serializable
    data object Explore : SonoraRoute

    @Serializable
    data object Library : SonoraRoute
}

private data class NavTabItem(
    val route: SonoraRoute,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val sonoraTabs = listOf(
    NavTabItem(
        route = SonoraRoute.Home,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "tab_home"
    ),
    NavTabItem(
        route = SonoraRoute.Explore,
        labelRes = R.string.nav_explore,
        selectedIcon = Icons.Filled.Search,
        unselectedIcon = Icons.Outlined.Search,
        testTag = "tab_explore"
    ),
    NavTabItem(
        route = SonoraRoute.Library,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Filled.LibraryMusic,
        unselectedIcon = Icons.Outlined.LibraryMusic,
        testTag = "tab_library"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SonoraTheme {
                SonoraAppShell()
            }
        }
    }
}

@Composable
fun SonoraAppShell() {
    val context = LocalContext.current

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Observe FirebaseAuth state without blocking app launch (no cold-start login gate)
    val firebaseAuth = remember(context) {
        runCatching {
            val appCtx = context.applicationContext
            if (FirebaseApp.getApps(appCtx).isEmpty()) {
                FirebaseApp.initializeApp(appCtx)
            }
            FirebaseAuth.getInstance()
        }.getOrNull()
    }
    var currentUser by remember(firebaseAuth) { mutableStateOf<FirebaseUser?>(firebaseAuth?.currentUser) }
    DisposableEffect(firebaseAuth) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        firebaseAuth?.addAuthStateListener(listener)
        onDispose {
            firebaseAuth?.removeAuthStateListener(listener)
        }
    }

    var viewModelRef by remember { mutableStateOf<SonoraViewModel?>(null) }
    val playerController = remember {
        SonoraPlayerController(
            context = context.applicationContext,
            onTrackStarted = { track ->
                viewModelRef?.onTrackStartedPlayback(track)
            },
            onProgressTick = { track, posMs, durMs ->
                viewModelRef?.onPlaybackProgressTick(track, posMs, durMs)
            }
        )
    }

    DisposableEffect(playerController) {
        onDispose {
            playerController.release()
        }
    }

    val sonoraViewModel: SonoraViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val prefs = AudioPreferencesStore(app)
                val dao = SonoraDatabase.getInstance(app).sonoraDao()
                SonoraViewModel(
                    catalogRepository = CatalogRepository(),
                    libraryRepository = LocalLibraryRepository(dao, prefs),
                    publicTracksRepository = PublicTracksRepository(app),
                    preferencesStore = prefs,
                    playerController = playerController
                )
            }
        }
    )
    viewModelRef = sonoraViewModel

    val playerState by sonoraViewModel.playerState.collectAsStateWithLifecycle()
    val userProfileUi by sonoraViewModel.userProfileState.collectAsStateWithLifecycle()
    val homeCatalogState by sonoraViewModel.homeCatalogState.collectAsStateWithLifecycle()
    val selectedHomeFilter by sonoraViewModel.selectedHomeFilter.collectAsStateWithLifecycle()
    val exploreState by sonoraViewModel.exploreState.collectAsStateWithLifecycle()
    val recentSearches by sonoraViewModel.recentSearches.collectAsStateWithLifecycle()
    val selectedPodcast by sonoraViewModel.selectedPodcast.collectAsStateWithLifecycle()
    val podcastEpisodesState by sonoraViewModel.podcastEpisodesState.collectAsStateWithLifecycle()
    val followedPodcastsState by sonoraViewModel.followedPodcastsState.collectAsStateWithLifecycle()
    val followedPodcastIds by sonoraViewModel.followedPodcastIds.collectAsStateWithLifecycle()
    val playbackProgressMap by sonoraViewModel.playbackProgressMap.collectAsStateWithLifecycle()
    val playlistsState by sonoraViewModel.playlistsState.collectAsStateWithLifecycle()
    val likedTracksState by sonoraViewModel.likedTracksState.collectAsStateWithLifecycle()
    val historyState by sonoraViewModel.historyState.collectAsStateWithLifecycle()
    val localTracks by sonoraViewModel.localTracks.collectAsStateWithLifecycle()
    val selectedPlaylist by sonoraViewModel.selectedPlaylist.collectAsStateWithLifecycle()
    val selectedPlaylistTracksState by sonoraViewModel.selectedPlaylistTracksState.collectAsStateWithLifecycle()
    val isLikedDetailOpen by sonoraViewModel.isLikedDetailOpen.collectAsStateWithLifecycle()
    val likedTrackIds by sonoraViewModel.likedTrackIds.collectAsStateWithLifecycle()
    val dailyMixes by sonoraViewModel.dailyMixes.collectAsStateWithLifecycle()
    val lyricsState by sonoraViewModel.lyricsState.collectAsStateWithLifecycle()
    val publicTracksState by sonoraViewModel.publicTracksState.collectAsStateWithLifecycle()
    val isPublishingTrack by sonoraViewModel.isPublishingTrack.collectAsStateWithLifecycle()
    val snackbarMessage by sonoraViewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            sonoraViewModel.consumeMessage()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRouteName = backStackEntry?.destination?.route.orEmpty()

    var isPlayerExpanded by rememberSaveable { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showPublishSheet by remember { mutableStateOf(false) }
    var showAiVideoSheet by remember { mutableStateOf(false) }
    var trackForPlaylistAdd by remember { mutableStateOf<AudioTrack?>(null) }
    var showCreatePlaylistFromSheet by remember { mutableStateOf(false) }

    val userProfile = (userProfileUi as? UiState.Success)?.data
    val playlists = (playlistsState as? UiState.Success)?.data.orEmpty()
    val likedAudioTracks = remember(likedTracksState) {
        (likedTracksState as? UiState.Success)?.data.orEmpty().map { it.toAudioTrack() }
    }
    val publicTracks = (publicTracksState as? UiState.Success)?.data.orEmpty()
    val myPublishedTracks = remember(publicTracks, currentUser?.uid) {
        val uid = currentUser?.uid ?: return@remember emptyList()
        publicTracks.filter { it.publisherId == uid }
    }

    val navigateToTab: (SonoraRoute) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(SonoraRoute.Home) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (showEqualizerSheet) {
        EqualizerSheet(
            playerState = playerState,
            onDismiss = { showEqualizerSheet = false },
            onSelectPreset = { sonoraViewModel.applyEqualizerPreset(it) },
            onUpdateCustom = { bands, bass ->
                sonoraViewModel.applyEqualizerCustom(EqPreset.CUSTOM, bands, bass)
            },
            onUpdateCrossfade = { sonoraViewModel.setCrossfadeSeconds(it) }
        )
    }

    if (showAiVideoSheet) {
        com.example.ui.screens.AiVideoVisualizerSheet(
            activeTrack = playerState.currentTrack,
            onDismiss = { showAiVideoSheet = false },
            onGenerateAiVideoScript = { prompt, imageUri, onResult ->
                sonoraViewModel.generateAiVideoScript(context, prompt, imageUri, onResult)
            }
        )
    }

    if (showProfileSheet) {
        ProfileSyncSheet(
            userProfile = userProfile,
            playerState = playerState,
            currentUser = currentUser,
            onDismiss = { showProfileSheet = false },
            onSavePreferences = { name, genre ->
                sonoraViewModel.saveProfilePreferences(name, genre)
            },
            onOpenPublishStudio = { showPublishSheet = true }
        )
    }

    if (showPublishSheet) {
        PublishTrackSheet(
            currentUser = currentUser,
            myPublishedTracks = myPublishedTracks,
            isSubmitting = isPublishingTrack,
            onDismiss = { showPublishSheet = false },
            onExtractLocalMetadata = { uri -> sonoraViewModel.extractAudioMetadata(context, uri) },
            onPreviewStreamUrl = { track -> sonoraViewModel.playSingle(track) },
            onPublish = { editingId, title, artist, album, genre, desc, audioUrl, coverUrl, durMs ->
                sonoraViewModel.publishOrUpdatePublicTrack(
                    editingTrackId = editingId,
                    title = title,
                    artistName = artist,
                    album = album,
                    genre = genre,
                    description = desc,
                    audioUrl = audioUrl,
                    coverUrl = coverUrl,
                    durationMs = durMs
                )
            },
            onDeletePublished = { id -> sonoraViewModel.deletePublicTrack(id) }
        )
    }

    trackForPlaylistAdd?.let { targetTrack ->
        AddToPlaylistSheet(
            track = targetTrack,
            playlists = playlists,
            onDismiss = { trackForPlaylistAdd = null },
            onSelectPlaylist = { pl ->
                sonoraViewModel.addTrackToPlaylist(pl, targetTrack)
                trackForPlaylistAdd = null
            },
            onCreateNewPlaylist = {
                showCreatePlaylistFromSheet = true
            }
        )
    }

    if (showCreatePlaylistFromSheet) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistFromSheet = false },
            onConfirm = { name, desc ->
                sonoraViewModel.createPlaylist(name, desc)
                showCreatePlaylistFromSheet = false
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val useNavigationRail = screenWidth >= 600.dp

        Scaffold(
            containerColor = SpotyObsidian,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = if (useNavigationRail) 12.dp else 84.dp)
                )
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val isDesktopMode = screenWidth >= 900.dp

                if (isDesktopMode) {
                    com.example.ui.components.SpotycraftDesktopSidebar(
                        currentRouteName = currentRouteName,
                        playlists = playlists,
                        activeTrack = playerState.currentTrack,
                        onSelectTab = navigateToTab,
                        onOpenPlaylist = { pl ->
                            sonoraViewModel.openPlaylistDetail(pl.id)
                            navigateToTab(SonoraRoute.Library)
                        },
                        onOpenLikedSongs = {
                            sonoraViewModel.openLikedSongsDetail(true)
                            navigateToTab(SonoraRoute.Library)
                        },
                        onOpenProfile = { showProfileSheet = true },
                        onOpenEqualizer = { showEqualizerSheet = true }
                    )
                } else if (useNavigationRail) {
                    NavigationRail(
                        containerColor = SpotySurface,
                        header = {
                            Spacer(modifier = Modifier.height(8.dp))
                            SpotycraftBrandLockup(logoSize = 36.dp, showWordmark = false)
                        },
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        sonoraTabs.forEach { tab ->
                            val selected = currentRouteName.contains(tab.route::class.simpleName ?: "")
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SpotyAmber,
                                    selectedTextColor = SpotyAmber,
                                    indicatorColor = SpotyOrange.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = SonoraRoute.Home,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable<SonoraRoute.Home> {
                            HomeScreen(
                                userProfile = userProfile,
                                homeCatalogState = homeCatalogState,
                                selectedFilter = selectedHomeFilter,
                                historyState = historyState,
                                likedTracks = likedAudioTracks,
                                dailyMixes = dailyMixes,
                                publicTracks = publicTracks,
                                playerState = playerState,
                                likedTrackIds = likedTrackIds,
                                onSelectFilter = { sonoraViewModel.loadHomeCatalog(it) },
                                onRetryCatalog = { sonoraViewModel.loadHomeCatalog() },
                                onPlayTracks = { list, idx -> sonoraViewModel.playTracks(list, idx) },
                                onPlayNext = { sonoraViewModel.playNext(it) },
                                onEnqueue = { sonoraViewModel.enqueueTrack(it) },
                                onToggleLike = { sonoraViewModel.toggleLike(it) },
                                onAddToPlaylist = { trackForPlaylistAdd = it },
                                onOpenLikedSongs = {
                                    sonoraViewModel.openLikedSongsDetail(true)
                                    navigateToTab(SonoraRoute.Library)
                                },
                                onStartRadio = { sonoraViewModel.startTrackRadio(it) },
                                onGoToArtist = { artist ->
                                    sonoraViewModel.searchArtist(artist)
                                    navigateToTab(SonoraRoute.Explore)
                                },
                                onShareTrack = { sonoraViewModel.shareTrack(context, it) },
                                onOpenPodcast = { show ->
                                    sonoraViewModel.openPodcastShow(show)
                                    navigateToTab(SonoraRoute.Explore)
                                },
                                onOpenEqualizer = { showEqualizerSheet = true },
                                onOpenProfile = { showProfileSheet = true },
                                onOpenPublishStudio = { showPublishSheet = true },
                                onOpenAiVideoVisualizer = { showAiVideoSheet = true }
                            )
                        }

                        composable<SonoraRoute.Explore> {
                            ExploreScreen(
                                exploreState = exploreState,
                                recentSearches = recentSearches,
                                playerState = playerState,
                                likedTrackIds = likedTrackIds,
                                followedPodcastIds = followedPodcastIds,
                                playbackProgressMap = playbackProgressMap,
                                selectedPodcast = selectedPodcast,
                                podcastEpisodesState = podcastEpisodesState,
                                onQueryChange = { sonoraViewModel.updateSearchQuery(it) },
                                onSearchSubmit = { sonoraViewModel.triggerSearch() },
                                onSelectRecentSearch = { term ->
                                    sonoraViewModel.updateSearchQuery(term)
                                    sonoraViewModel.triggerSearch(debounceMs = 0L, saveToHistory = true)
                                },
                                onRemoveRecentSearch = { sonoraViewModel.removeRecentSearch(it) },
                                onClearRecentSearches = { sonoraViewModel.clearRecentSearches() },
                                onSelectCategory = { sonoraViewModel.selectSearchCategory(it) },
                                onSelectFormat = { sonoraViewModel.selectSearchFormat(it) },
                                onSelectSort = { sonoraViewModel.selectSortOption(it) },
                                onClearFilters = { sonoraViewModel.clearExploreFilters() },
                                onPlayTracks = { list, idx -> sonoraViewModel.playTracks(list, idx) },
                                onPlayNext = { sonoraViewModel.playNext(it) },
                                onEnqueue = { sonoraViewModel.enqueueTrack(it) },
                                onToggleLike = { sonoraViewModel.toggleLike(it) },
                                onAddToPlaylist = { trackForPlaylistAdd = it },
                                onStartRadio = { sonoraViewModel.startTrackRadio(it) },
                                onGoToArtist = { sonoraViewModel.searchArtist(it) },
                                onShareTrack = { sonoraViewModel.shareTrack(context, it) },
                                onOpenPodcast = { sonoraViewModel.openPodcastShow(it) },
                                onToggleFollowPodcast = { sonoraViewModel.toggleFollowPodcast(it) },
                                onClosePodcast = { sonoraViewModel.closePodcastShow() }
                            )
                        }

                        composable<SonoraRoute.Library> {
                            LibraryScreen(
                                userProfile = userProfile,
                                playlistsState = playlistsState,
                                likedTracksState = likedTracksState,
                                historyState = historyState,
                                followedPodcastsState = followedPodcastsState,
                                publicTracks = publicTracks,
                                localTracks = localTracks,
                                selectedPlaylist = selectedPlaylist,
                                selectedPlaylistTracksState = selectedPlaylistTracksState,
                                isLikedDetailOpen = isLikedDetailOpen,
                                playbackProgressMap = playbackProgressMap,
                                playerState = playerState,
                                likedTrackIds = likedTrackIds,
                                onOpenPlaylist = { sonoraViewModel.openPlaylistDetail(it) },
                                onOpenLikedSongs = { sonoraViewModel.openLikedSongsDetail(it) },
                                onCreatePlaylist = { name, desc -> sonoraViewModel.createPlaylist(name, desc) },
                                onRenamePlaylist = { id, name, desc ->
                                    sonoraViewModel.renamePlaylist(id, name, desc)
                                },
                                onDeletePlaylist = { sonoraViewModel.deletePlaylist(it) },
                                onRemoveFromPlaylist = { pl, trackDocId ->
                                    sonoraViewModel.removeTrackFromPlaylist(pl, trackDocId)
                                },
                                onMovePlaylistTrack = { pl, fromIdx, toIdx ->
                                    sonoraViewModel.movePlaylistTrack(pl, fromIdx, toIdx)
                                },
                                onClearHistory = { sonoraViewModel.clearHistory() },
                                onOpenPodcast = { show ->
                                    sonoraViewModel.openPodcastShow(show)
                                    navigateToTab(SonoraRoute.Explore)
                                },
                                onPlayTracks = { list, idx -> sonoraViewModel.playTracks(list, idx) },
                                onPlayNext = { sonoraViewModel.playNext(it) },
                                onEnqueue = { sonoraViewModel.enqueueTrack(it) },
                                onToggleLike = { sonoraViewModel.toggleLike(it) },
                                onAddToPlaylist = { trackForPlaylistAdd = it },
                                onStartRadio = { sonoraViewModel.startTrackRadio(it) },
                                onGoToArtist = { artist ->
                                    sonoraViewModel.searchArtist(artist)
                                    navigateToTab(SonoraRoute.Explore)
                                },
                                onShareTrack = { sonoraViewModel.shareTrack(context, it) },
                                onPickLocalAudioUri = { uri ->
                                    sonoraViewModel.addLocalAudioFromUri(context, uri)
                                },
                                onOpenProfile = { showProfileSheet = true },
                                onOpenPublishStudio = { showPublishSheet = true }
                            )
                        }
                    }

                    // Bottom Floating Stack: MiniPlayer + Glass Bottom Dock
                    if (!isPlayerExpanded) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            playerState.currentTrack?.let { activeTrack ->
                                MiniPlayerBar(
                                    playerState = playerState,
                                    isLiked = likedTrackIds.contains(activeTrack.firestoreDocId),
                                    onExpand = { isPlayerExpanded = true },
                                    onTogglePlayPause = { playerController.togglePlayPause() },
                                    onToggleLike = { sonoraViewModel.toggleLike(activeTrack) },
                                    onNext = { playerController.nextTrack() },
                                    onPrevious = { playerController.previousTrack() }
                                )
                            }

                            if (!useNavigationRail && screenWidth < 900.dp) {
                                SpotycraftBottomDock(
                                    currentRouteName = currentRouteName,
                                    onSelectTab = navigateToTab
                                )
                            }
                        }
                    }
                }

                if (screenWidth >= 1150.dp) {
                    com.example.ui.components.SpotycraftRightInfoPane(
                        playerState = playerState,
                        onOpenEqualizer = { showEqualizerSheet = true }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isPlayerExpanded && playerState.currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            NowPlayingScreen(
                playerState = playerState,
                lyricsState = lyricsState,
                isLiked = playerState.currentTrack?.let { likedTrackIds.contains(it.firestoreDocId) } == true,
                onCollapse = { isPlayerExpanded = false },
                onTogglePlayPause = { playerController.togglePlayPause() },
                onNext = { playerController.nextTrack() },
                onPrevious = { playerController.previousTrack() },
                onSeekTo = { playerController.seekTo(it) },
                onSeekBy = { playerController.seekBy(it) },
                onToggleShuffle = { playerController.toggleShuffle() },
                onCycleRepeat = { playerController.cycleRepeatMode() },
                onToggleLike = { sonoraViewModel.toggleLike(it) },
                onAddToPlaylist = { trackForPlaylistAdd = it },
                onOpenEqualizer = { showEqualizerSheet = true },
                onSelectSpeed = { sonoraViewModel.setPlaybackSpeed(it) },
                onStartSleepTimer = { playerController.startSleepTimerMinutes(it) },
                onToggleSleepAfterTrack = { playerController.toggleSleepAfterTrack() },
                onToggleAbLoop = { playerController.toggleAbLoopPoint() },
                onStartRadio = { sonoraViewModel.startTrackRadio(it) },
                onGoToArtist = { artist ->
                    sonoraViewModel.searchArtist(artist)
                    navigateToTab(SonoraRoute.Explore)
                },
                onShareTrack = { sonoraViewModel.shareTrack(context, it) },
                onJumpToQueueIndex = { playerController.jumpToQueueIndex(it) },
                onRemoveFromQueue = { playerController.removeFromQueue(it) },
                onMoveQueueItem = { fromIdx, toIdx -> playerController.moveQueueItem(fromIdx, toIdx) },
                onClearUpcomingQueue = { playerController.clearUpcomingQueue() },
                onClearError = { playerController.clearPlaybackError() }
            )
        }
    }
}

@Composable
private fun SpotycraftBottomDock(
    currentRouteName: String,
    onSelectTab: (SonoraRoute) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = Color(0xEB10121A),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    SpotyGlassBorder,
                    Color.White.copy(alpha = 0.08f)
                )
            )
        ),
        shadowElevation = 14.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            sonoraTabs.forEach { tab ->
                val selected = currentRouteName.contains(tab.route::class.simpleName ?: "")
                val bgColor = if (selected) {
                    SpotyOrange.copy(alpha = 0.18f)
                } else {
                    Color.Transparent
                }
                val contentColor = if (selected) SpotyAmber else MaterialTheme.colorScheme.onSurfaceVariant

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(24.dp))
                        .background(bgColor)
                        .clickable { onSelectTab(tab.route) }
                        .padding(vertical = 8.dp, horizontal = 6.dp)
                        .testTag(tab.testTag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = stringResource(tab.labelRes),
                            tint = contentColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
