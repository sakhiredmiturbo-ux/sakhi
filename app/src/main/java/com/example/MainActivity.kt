package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.components.DynamicAmbientBackground
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.SplashIntroOverlay
import com.example.ui.screens.ArtistDetailScreen
import com.example.ui.screens.ArtistsScreen
import com.example.ui.screens.HomeDiscoverScreen
import com.example.ui.screens.LibraryVaultScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.SearchCatalogScreen
import com.example.ui.theme.LocalDynamicPalette
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SakhiEraTheme
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.MusicViewModel
import kotlinx.serialization.Serializable

@Serializable
object HomeRoute

@Serializable
object SearchRoute

@Serializable
object ArtistsRoute

@Serializable
data class ArtistDetailRoute(val hubKey: String)

@Serializable
object LibraryRoute

private data class TopDestination(
    val route: Any,
    val routeClassName: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val viewModel: MusicViewModel = viewModel()
            SakhiEraApp(viewModel = viewModel)
        }
    }
}

@Composable
fun SakhiEraApp(viewModel: MusicViewModel) {
    val dynamicPalette by viewModel.dynamicPalette.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val artistDetailState by viewModel.artistDetailState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val preferencesState by viewModel.preferencesState.collectAsStateWithLifecycle()
    val favorites by viewModel.favoritesFlow.collectAsStateWithLifecycle()
    val downloads by viewModel.downloadsFlow.collectAsStateWithLifecycle()
    val recentPlays by viewModel.recentPlaysFlow.collectAsStateWithLifecycle()
    val activeDownloads by viewModel.activeDownloads.collectAsStateWithLifecycle()
    val spectrum by viewModel.spectrumFlow.collectAsStateWithLifecycle()
    val bassPulse by viewModel.bassPulseFlow.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var isPlayerExpanded by rememberSaveable { mutableStateOf(false) }
    var showQueueSheet by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {}
    )
    var askedNotifOnce by rememberSaveable { mutableStateOf(false) }

    // Request POST_NOTIFICATIONS politely on first active playback on Android 13+
    LaunchedEffect(playbackState.isPlaying) {
        if (playbackState.isPlaying && !askedNotifOnce && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askedNotifOnce = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner, playbackState.errorMessage) {
        val msg = playbackState.errorMessage ?: statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissStatus()
            viewModel.playerController.clearError()
        }
    }

    SakhiEraTheme(dynamicPalette = dynamicPalette) {
        val palette = LocalDynamicPalette.current
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route.orEmpty()

        val topDestinations = remember {
            listOf(
                TopDestination(
                    route = HomeRoute,
                    routeClassName = HomeRoute::class.qualifiedName.orEmpty(),
                    label = "Discover",
                    selectedIcon = Icons.Filled.Home,
                    unselectedIcon = Icons.Outlined.Home,
                    tag = "nav_discover"
                ),
                TopDestination(
                    route = SearchRoute,
                    routeClassName = SearchRoute::class.qualifiedName.orEmpty(),
                    label = "Catalog",
                    selectedIcon = Icons.Filled.Search,
                    unselectedIcon = Icons.Outlined.Search,
                    tag = "nav_search"
                ),
                TopDestination(
                    route = ArtistsRoute,
                    routeClassName = ArtistsRoute::class.qualifiedName.orEmpty(),
                    label = "Artists",
                    selectedIcon = Icons.Filled.Album,
                    unselectedIcon = Icons.Outlined.Album,
                    tag = "nav_artists"
                ),
                TopDestination(
                    route = LibraryRoute,
                    routeClassName = LibraryRoute::class.qualifiedName.orEmpty(),
                    label = "Vault",
                    selectedIcon = Icons.Filled.LibraryMusic,
                    unselectedIcon = Icons.Outlined.LibraryMusic,
                    tag = "nav_vault"
                )
            )
        }

        fun navigateTop(route: Any) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 680.dp

            DynamicAmbientBackground(bassPulse = bassPulse, intensity = 0.85f)

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = ObsidianSurface.copy(alpha = 0.94f),
                        contentColor = TextPrimary,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute.startsWith(dest.routeClassName)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ObsidianVoid,
                                    selectedTextColor = palette.primary,
                                    indicatorColor = palette.primary,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (playbackState.currentTrack != null && !isPlayerExpanded) {
                                MiniPlayerBar(
                                    playbackState = playbackState,
                                    onExpand = { isPlayerExpanded = true },
                                    onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                                    onSkipNext = { viewModel.playerController.skipNext() },
                                    modifier = if (useNavRail) {
                                        Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                    } else Modifier
                                )
                            }

                            if (!useNavRail) {
                                NavigationBar(
                                    containerColor = ObsidianSurface.copy(alpha = 0.95f),
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    topDestinations.forEach { dest ->
                                        val selected = currentRoute.startsWith(dest.routeClassName) ||
                                            (dest.route == ArtistsRoute &&
                                                currentRoute.startsWith(ArtistDetailRoute::class.qualifiedName.orEmpty()))

                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateTop(dest.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label
                                                )
                                            },
                                            label = { Text(dest.label) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = ObsidianVoid,
                                                selectedTextColor = palette.primary,
                                                indicatorColor = palette.primary,
                                                unselectedIconColor = TextMuted,
                                                unselectedTextColor = TextMuted
                                            ),
                                            modifier = Modifier.testTag(dest.tag)
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable<HomeRoute> {
                            HomeDiscoverScreen(
                                homeState = homeState,
                                genres = viewModel.genres,
                                playbackState = playbackState,
                                offlineOnlyMode = preferencesState.offlineOnlyMode,
                                activeDownloads = activeDownloads,
                                onSelectGenre = { genreId -> viewModel.loadHomeDiscovery(genreId) },
                                onOpenSearch = { navigateTop(SearchRoute) },
                                onOpenArtistHub = { hubKey ->
                                    viewModel.openArtistHub(hubKey)
                                    navController.navigate(ArtistDetailRoute(hubKey))
                                },
                                onOpenArtistsTab = { navigateTop(ArtistsRoute) },
                                onPlayTrack = { track, list ->
                                    viewModel.playTrack(track, list)
                                },
                                onPlayIn8D = { tracks ->
                                    viewModel.playAllInSpatial8D(tracks)
                                    isPlayerExpanded = true
                                },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onToggleDownload = viewModel::toggleOfflineDownload,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                onRetryLoad = { viewModel.loadHomeDiscovery() },
                                contentPadding = innerPadding
                            )
                        }

                        composable<SearchRoute> {
                            val filtered = viewModel.filteredSearchResults()
                            SearchCatalogScreen(
                                searchState = searchState,
                                filteredResults = filtered,
                                playbackState = playbackState,
                                activeDownloads = activeDownloads,
                                onQueryChange = viewModel::updateSearchQuery,
                                onQuickSearch = viewModel::triggerImmediateSearch,
                                onSelectFilter = viewModel::setSearchSourceFilter,
                                onPlayTrack = viewModel::playTrack,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onToggleDownload = viewModel::toggleOfflineDownload,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                contentPadding = innerPadding
                            )
                        }

                        composable<ArtistsRoute> {
                            ArtistsScreen(
                                artistHubs = homeState.artistHubs,
                                onOpenArtistHub = { hubKey ->
                                    viewModel.openArtistHub(hubKey)
                                    navController.navigate(ArtistDetailRoute(hubKey))
                                },
                                contentPadding = innerPadding
                            )
                        }

                        composable<ArtistDetailRoute> { backStackEntry ->
                            val args = backStackEntry.toRoute<ArtistDetailRoute>()
                            LaunchedEffect(args.hubKey) {
                                if (artistDetailState.hub?.key != args.hubKey) {
                                    viewModel.openArtistHub(args.hubKey)
                                }
                            }
                            ArtistDetailScreen(
                                detailState = artistDetailState,
                                playbackState = playbackState,
                                activeDownloads = activeDownloads,
                                onBack = { navController.popBackStack() },
                                onPlayTrack = viewModel::playTrack,
                                onPlayAllIn8D = { tracks ->
                                    viewModel.playAllInSpatial8D(tracks)
                                    isPlayerExpanded = true
                                },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onToggleDownload = viewModel::toggleOfflineDownload,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                contentPadding = innerPadding
                            )
                        }

                        composable<LibraryRoute> {
                            LibraryVaultScreen(
                                downloads = downloads,
                                favorites = favorites,
                                recentPlays = recentPlays,
                                preferences = preferencesState,
                                playbackState = playbackState,
                                activeDownloads = activeDownloads,
                                onSelectQuality = viewModel::setAudioQuality,
                                onToggleOfflineOnly = viewModel::setOfflineOnlyMode,
                                onPlayTrack = viewModel::playTrack,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onToggleDownload = viewModel::toggleOfflineDownload,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                contentPadding = innerPadding
                            )
                        }
                    }
                }
            }

            // Fullscreen Now Playing Experience
            AnimatedVisibility(
                visible = isPlayerExpanded && playbackState.currentTrack != null,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                val activeId = playbackState.currentTrack?.id
                NowPlayingScreen(
                    playbackState = playbackState,
                    spectrum = spectrum,
                    bassPulse = bassPulse,
                    downloadProgress = activeId?.let { activeDownloads[it] },
                    onCollapse = { isPlayerExpanded = false },
                    onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                    onSkipNext = { viewModel.playerController.skipNext() },
                    onSkipPrevious = { viewModel.playerController.skipPrevious() },
                    onSeekTo = { viewModel.playerController.seekTo(it) },
                    onToggleShuffle = { viewModel.playerController.toggleShuffle() },
                    onCycleRepeat = { viewModel.playerController.cycleRepeatMode() },
                    onSelectSpatialMode = viewModel::setSpatialMode,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onToggleDownload = viewModel::toggleOfflineDownload,
                    onOpenQueue = { showQueueSheet = true }
                )
            }

            if (showQueueSheet) {
                QueueBottomSheet(
                    queue = playbackState.queue,
                    currentIndex = playbackState.currentIndex,
                    onJumpToIndex = { idx -> viewModel.playerController.jumpToQueueIndex(idx) },
                    onMoveItem = { from, to -> viewModel.playerController.moveQueueItem(from, to) },
                    onRemoveItem = { idx -> viewModel.playerController.removeFromQueue(idx) },
                    onDismiss = { showQueueSheet = false }
                )
            }

            // S-King Startup Intro Overlay
            SplashIntroOverlay(
                visible = showSplash,
                onFinished = { showSplash = false }
            )
        }
    }
}
