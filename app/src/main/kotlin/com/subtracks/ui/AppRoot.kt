package com.subtracks.ui

import android.app.Activity
import android.net.Uri
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kyant.backdrop.backdrops.layerBackdrop
import com.subtracks.R
import com.subtracks.data.model.Album
import com.subtracks.data.model.Artist
import com.subtracks.data.model.ArtistRef
import com.subtracks.data.model.Playlist
import com.subtracks.data.model.Song
import com.subtracks.data.repo.DownloadRepository
import com.subtracks.data.repo.LibraryRepository
import com.subtracks.data.repo.SourceRepository
import com.subtracks.playback.PlaybackController
import com.subtracks.ui.components.AlbumInfoDialog
import com.subtracks.ui.components.ArtistChooserSheet
import com.subtracks.ui.components.ArtistInfoDialog
import com.subtracks.ui.components.ContextMenuHost
import com.subtracks.ui.components.ItemContextMenu
import com.subtracks.ui.components.LoadingState
import com.subtracks.ui.components.MenuTarget
import com.subtracks.ui.components.PlaylistInfoDialog
import com.subtracks.ui.components.SongInfoDialog
import com.subtracks.ui.components.statusBarScrim
import com.subtracks.ui.downloads.DownloadsRoute
import com.subtracks.ui.glass.LiquidTabBar
import com.subtracks.ui.glass.LocalBottomBarInset
import com.subtracks.ui.glass.TabItem
import com.subtracks.ui.glass.rememberPageBackdrop
import com.subtracks.ui.home.HomeListRequest
import com.subtracks.ui.home.HomeListRoute
import com.subtracks.ui.home.HomeNavigation
import com.subtracks.ui.home.HomeRoute
import com.subtracks.ui.home.HomeSection
import com.subtracks.ui.icons.AppIcons
import com.subtracks.ui.library.AlbumDetailRoute
import com.subtracks.ui.library.ArtistDetailRoute
import com.subtracks.ui.library.FavoritesRoute
import com.subtracks.ui.library.LibraryHubRoute
import com.subtracks.ui.library.LibraryListRoute
import com.subtracks.ui.library.LibraryNavigation
import com.subtracks.ui.library.LibraryTab
import com.subtracks.ui.library.LibraryViewModel
import com.subtracks.ui.library.PlaylistDetailRoute
import com.subtracks.ui.library.SongsRoute
import com.subtracks.ui.playback.MiniPlayer
import com.subtracks.ui.playback.NowPlayingRoute
import com.subtracks.ui.playback.QueueRoute
import com.subtracks.ui.search.SearchRoute
import com.subtracks.ui.settings.AddSourceRoute
import com.subtracks.ui.settings.LicensesRoute
import com.subtracks.ui.settings.SettingsRoute
import com.subtracks.ui.theme.ArtworkTheme
import com.subtracks.ui.theme.rememberArtworkColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

class RootViewModel(
    sourceRepository: SourceRepository,
) : ViewModel() {
    val hasSource =
        sourceRepository
            .activeSourceId()
            .map { it != null }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

private const val PAGE_DURATION_MS = 380
private const val TAB_FADE_MS = 180
private const val OVERLAY_DURATION_MS = 200
private const val OVERLAY_STIFFNESS = 320f
private const val COVERED_PAGE_ALPHA = 0.5f

/** A fast start with a long, soft landing, like the iOS navigation push. */
private val PAGE_EASING = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
private const val FADE_OUT_MS = 150
private const val EXPAND_FADE = 0.1f
private const val FLING_VELOCITY = 1000f
private const val MINI_PLAYER_ANIM_MS = 280
private const val SCRIM_FADE_START = 0.85f

private object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val LIBRARY_PLAYLISTS = "library/playlists"
    const val LIBRARY_ALBUMS = "library/albums"
    const val LIBRARY_ARTISTS = "library/artists"
    const val LIBRARY_SONGS = "library/songs"
    const val LIBRARY_FAVORITES = "library/favorites"
    const val SETTINGS = "settings"
    const val DOWNLOADS = "downloads"
    const val SEARCH = "search"
    const val LICENSES = "licenses"
    const val ADD_SERVER = "add-server"
    const val EDIT_SERVER = "edit-server/{sourceId}"
    const val ALBUM_DETAIL = "album/{albumId}?coverArt={coverArt}"
    const val ARTIST_DETAIL = "artist/{artistId}?coverArt={coverArt}"
    const val PLAYLIST_DETAIL = "playlist/{playlistId}"
    const val HOME_SECTION = "home/more/{section}"
    const val HOME_GENRE = "home/genre/{genre}"
    const val HOME_DECADE = "home/decade/{decade}"

    fun album(
        id: String,
        coverArt: String? = null,
    ) = "album/${Uri.encode(id)}?coverArt=${Uri.encode(coverArt.orEmpty())}"

    fun artist(
        id: String,
        coverArt: String? = null,
    ) = "artist/${Uri.encode(id)}?coverArt=${Uri.encode(coverArt.orEmpty())}"

    fun playlist(id: String) = "playlist/${Uri.encode(id)}"

    fun editServer(id: Long) = "edit-server/$id"

    fun homeSection(section: HomeSection) = "home/more/${section.name}"

    fun homeGenre(genre: String) = "home/genre/${Uri.encode(genre)}"

    fun homeDecade(decade: Long) = "home/decade/$decade"
}

/** The tab roots, in the order of the tab bar. */
private val TAB_ROUTES = listOf(Routes.HOME, Routes.LIBRARY, Routes.SEARCH)

private fun <T> pageSpec(): FiniteAnimationSpec<T> = tween(PAGE_DURATION_MS, easing = PAGE_EASING)

/** The back stack entries of the last tab change, which fades instead of sliding. */
private class TabChange {
    var from: String? = null
    var to: String? = null

    fun covers(
        initial: NavBackStackEntry,
        target: NavBackStackEntry,
    ): Boolean =
        (initial.destination.route in TAB_ROUTES && target.destination.route in TAB_ROUTES) ||
            (initial.id == from && target.id == to)
}

/** A destination with its own opaque surface, so pages sliding over each other never show through. */
private fun NavGraphBuilder.page(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    enterTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition?)? = null,
    popExitTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition?)? = null,
    content: @Composable (NavBackStackEntry) -> Unit,
) {
    composable(
        route = route,
        arguments = arguments,
        enterTransition = enterTransition,
        // composable() would otherwise reuse the enter transition here.
        popEnterTransition = null,
        popExitTransition = popExitTransition,
    ) { entry ->
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content(entry) }
    }
}

/** Pages that cover the mini player and the tab bar. */
private val FULL_SCREEN_ROUTES =
    setOf(Routes.SETTINGS, Routes.ADD_SERVER, Routes.EDIT_SERVER, Routes.LICENSES)

private val DETAIL_ROUTES =
    setOf(Routes.ALBUM_DETAIL, Routes.ARTIST_DETAIL, Routes.PLAYLIST_DETAIL)

internal fun resetOnSourceSwitch(
    previousSourceId: Long?,
    currentSourceId: Long?,
    route: String?,
    closeNowPlaying: () -> Unit,
    closeQueue: () -> Unit,
    popDetail: () -> Unit,
) {
    if (previousSourceId == null || currentSourceId == null || previousSourceId == currentSourceId) return
    closeNowPlaying()
    closeQueue()
    if (route in DETAIL_ROUTES) popDetail()
}

internal data class BackStackKey(
    val route: String?,
    val argument: String?,
)

internal fun focusPops(
    stack: List<BackStackKey>,
    pattern: String,
    value: String,
): Int? {
    val index = stack.indexOfLast { it.route == pattern && it.argument == value }
    return if (index < 0) null else stack.size - 1 - index
}

@Composable
fun SubtracksRoot(root: RootViewModel = koinViewModel()) {
    when (val hasSource = root.hasSource.collectAsStateWithLifecycle().value) {
        null -> {
            LoadingState()
        }

        false -> {
            AddSourceRoute(onSaved = {}, onBack = null)
        }

        true -> {
            val playbackController = koinInject<PlaybackController>()
            LaunchedEffect(Unit) { playbackController.connect() }
            val playbackReady by playbackController.ready.collectAsStateWithLifecycle()
            if (playbackReady) MainNavigation() else LoadingState()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MainNavigation() {
    val navController = rememberNavController()
    val currentRoute =
        navController
            .currentBackStackEntryAsState()
            .value
            ?.destination
            ?.route
    val playbackController = koinInject<PlaybackController>()
    val nowPlayingLauncher = koinInject<NowPlayingLauncher>()
    val libraryRepository = koinInject<LibraryRepository>()
    val libraryViewModel: LibraryViewModel = koinViewModel()
    val syncing by libraryViewModel.syncing.collectAsStateWithLifecycle()
    val downloadRepository = koinInject<DownloadRepository>()
    val playback by playbackController.state.collectAsStateWithLifecycle()
    val downloads by downloadRepository.states().collectAsStateWithLifecycle()
    var showingQueue by rememberSaveable { mutableStateOf(false) }
    var nowPlayingOpen by rememberSaveable { mutableStateOf(false) }
    var nowPlayingProgress by remember { mutableFloatStateOf(0f) }
    var miniPlayerTopPx by remember { mutableFloatStateOf(0f) }
    var nowPlayingFadeOut by remember { mutableStateOf(false) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val contextMenuHost = remember { ContextMenuHost() }
    var infoTarget by remember { mutableStateOf<MenuTarget?>(null) }
    var artistChooser by remember { mutableStateOf<List<ArtistRef>?>(null) }

    val activeSourceId by libraryRepository.activeSourceId.collectAsStateWithLifecycle(initialValue = null)
    var previousSourceId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(activeSourceId) {
        val id = activeSourceId
        resetOnSourceSwitch(
            previousSourceId = previousSourceId,
            currentSourceId = id,
            route = currentRoute,
            closeNowPlaying = {
                settleJob?.cancel()
                nowPlayingOpen = false
                nowPlayingProgress = 0f
            },
            closeQueue = { showingQueue = false },
            popDetail = { navController.popBackStack(Routes.HOME, inclusive = false) },
        )
        if (id != null) previousSourceId = id
    }

    /** [velocity] is the finger's speed in progress per second, so a fling carries into the settle. */
    fun settleNowPlaying(
        open: Boolean,
        velocity: Float = 0f,
    ) {
        val firstFrame = open && !nowPlayingOpen
        if (open) {
            nowPlayingOpen = true
            nowPlayingFadeOut = false
        }
        settleJob?.cancel()
        settleJob =
            scope.launch {
                // Composing the player takes a while; start moving once it is on screen.
                if (firstFrame) repeat(2) { withFrameNanos {} }
                animate(
                    initialValue = nowPlayingProgress,
                    targetValue = if (open) 1f else 0f,
                    initialVelocity = velocity,
                    animationSpec = spring(stiffness = OVERLAY_STIFFNESS, visibilityThreshold = 0.001f),
                ) { value, _ ->
                    nowPlayingProgress = value.coerceIn(0f, 1f)
                }
                if (!open) nowPlayingOpen = false
            }
    }

    fun fadeNowPlaying() {
        nowPlayingFadeOut = true
        settleJob?.cancel()
        settleJob =
            scope.launch {
                animate(nowPlayingProgress, 0f, animationSpec = tween(FADE_OUT_MS)) { value, _ ->
                    nowPlayingProgress = value
                }
                nowPlayingOpen = false
                nowPlayingFadeOut = false
            }
    }

    // currentBackStack is restricted to androidx.navigation, but it is the only way to find a
    // detail entry by its arguments; popBackStack(route) matches the destination and ignores them.
    @Suppress("RestrictedApi")
    fun navigateDetail(
        pattern: String,
        argument: String,
        value: String,
        route: String,
    ) {
        val stack =
            navController.currentBackStack.value.map {
                BackStackKey(it.destination.route, it.arguments?.getString(argument))
            }
        when (val pops = focusPops(stack, pattern, value)) {
            null -> navController.navigate(route)
            0 -> Unit
            else -> repeat(pops) { navController.popBackStack() }
        }
    }
    LaunchedEffect(Unit) { if (nowPlayingOpen) nowPlayingProgress = 1f }

    val focusManager = LocalFocusManager.current
    val playerVisible = playback.item != null
    LaunchedEffect(playerVisible) {
        if (!playerVisible) {
            settleJob?.cancel()
            nowPlayingOpen = false
            nowPlayingProgress = 0f
            return@LaunchedEffect
        }
        nowPlayingLauncher.openNowPlaying.collect {
            focusManager.clearFocus()
            contextMenuHost.dismissTransients()
            infoTarget = null
            artistChooser = null
            showingQueue = false
            if (navController.currentDestination?.route in DETAIL_ROUTES) {
                navController.popBackStack(Routes.HOME, inclusive = false)
            }
            settleNowPlaying(true)
        }
    }
    val density = LocalDensity.current
    val keyboardUp = WindowInsets.imeAnimationTarget.getBottom(density) > 0
    val barsVisible = currentRoute !in FULL_SCREEN_ROUTES && !keyboardUp
    var overlayPx by remember { mutableIntStateOf(0) }
    val barInset = if (barsVisible) with(density) { overlayPx.toDp() } else 0.dp
    val appBackdrop = rememberPageBackdrop()
    val homeListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()

    @Suppress("RestrictedApi")
    val backStack by navController.currentBackStack.collectAsStateWithLifecycle()
    val selectedTab =
        backStack
            .lastOrNull { it.destination.route in TAB_ROUTES }
            ?.let { TAB_ROUTES.indexOf(it.destination.route) }
            ?: 0

    val tabChange = remember { TabChange() }

    // The tab bar leaves composition while hidden and may come back holding an older callback, so
    // this reads the navigation state when it is called instead of using values from composition.
    @Suppress("RestrictedApi")
    fun selectTab(index: Int) {
        val route = TAB_ROUTES[index]
        val activeTab =
            navController.currentBackStack.value
                .lastOrNull { it.destination.route in TAB_ROUTES }
                ?.destination
                ?.route
                ?: Routes.HOME
        if (route != activeTab) {
            val from = navController.currentBackStackEntry?.id
            if (route == Routes.HOME) {
                navController.popBackStack(Routes.HOME, inclusive = false, saveState = true)
            } else {
                navController.navigate(route) {
                    popUpTo(Routes.HOME) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
            tabChange.from = from
            tabChange.to = navController.currentBackStackEntry?.id
        } else if (navController.currentDestination?.route != route) {
            navController.popBackStack(route, inclusive = false)
        } else {
            scope.launch {
                when (route) {
                    Routes.HOME -> homeListState.animateScrollToItem(0)
                    Routes.LIBRARY -> libraryListState.animateScrollToItem(0)
                }
            }
        }
    }

    val openAlbum: (Album) -> Unit = { album ->
        navigateDetail(Routes.ALBUM_DETAIL, "albumId", album.id, Routes.album(album.id, album.coverArt))
    }
    val openArtist: (Artist) -> Unit = { artist ->
        navigateDetail(
            Routes.ARTIST_DETAIL,
            "artistId",
            artist.id,
            Routes.artist(artist.id, artist.coverArt ?: artist.coverArts.firstOrNull()),
        )
    }
    val openPlaylist: (Playlist) -> Unit = { playlist ->
        navigateDetail(Routes.PLAYLIST_DETAIL, "playlistId", playlist.id, Routes.playlist(playlist.id))
    }
    val viewAlbum: (String) -> Unit = { albumId ->
        navigateDetail(Routes.ALBUM_DETAIL, "albumId", albumId, Routes.album(albumId))
    }
    val viewArtist: (String) -> Unit = { artistId ->
        navigateDetail(Routes.ARTIST_DETAIL, "artistId", artistId, Routes.artist(artistId))
    }

    val artwork =
        rememberArtworkColors(
            playbackController.coverArt(playback.item, thumbnail = true),
            markActive = true,
            fallbackName = playback.item?.title,
        )
    val onDetail = currentRoute in DETAIL_ROUTES
    val darkSystem = isSystemInDarkTheme()
    val darkContent = darkSystem || onDetail || nowPlayingOpen || showingQueue
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { window ->
            val insets = WindowCompat.getInsetsController(window, view)
            insets.isAppearanceLightStatusBars = !darkContent
            insets.isAppearanceLightNavigationBars = !darkContent
        }
    }
    CompositionLocalProvider(
        LocalContentColor provides MaterialTheme.colorScheme.onBackground,
        LocalBottomBarInset provides barInset,
    ) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            // The floating bars sample this layer, so they must stay outside of it.
            Column(Modifier.fillMaxSize().layerBackdrop(appBackdrop).imePadding()) {
                NavHost(
                    navController = navController,
                    modifier =
                        Modifier
                            .weight(1f)
                            .then(
                                if (barsVisible) {
                                    Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                                } else {
                                    Modifier
                                },
                            ),
                    startDestination = Routes.HOME,
                    // Tabs cross-fade; pushed pages slide over the one below. A page that stays
                    // underneath is kept opaque so the background never flashes through.
                    enterTransition = {
                        if (tabChange.covers(initialState, targetState)) {
                            fadeIn(tween(TAB_FADE_MS))
                        } else {
                            slideInHorizontally(pageSpec()) { it }
                        }
                    },
                    exitTransition = {
                        if (targetState.destination.route == Routes.SETTINGS || tabChange.covers(initialState, targetState)) {
                            ExitTransition.KeepUntilTransitionsFinished
                        } else {
                            slideOutHorizontally(pageSpec()) { -it / 4 } + fadeOut(pageSpec(), targetAlpha = COVERED_PAGE_ALPHA)
                        }
                    },
                    popEnterTransition = {
                        if (initialState.destination.route == Routes.SETTINGS || tabChange.covers(initialState, targetState)) {
                            EnterTransition.None
                        } else {
                            slideInHorizontally(pageSpec()) { -it / 4 } + fadeIn(pageSpec(), initialAlpha = COVERED_PAGE_ALPHA)
                        }
                    },
                    popExitTransition = {
                        if (tabChange.covers(initialState, targetState)) {
                            fadeOut(tween(TAB_FADE_MS))
                        } else {
                            slideOutHorizontally(pageSpec()) { it }
                        }
                    },
                ) {
                    page(Routes.HOME) {
                        HomeRoute(
                            navigation =
                                HomeNavigation(
                                    album = openAlbum,
                                    playlist = openPlaylist,
                                    allPlaylists = { navController.navigate(Routes.LIBRARY_PLAYLISTS) },
                                    favorites = { navController.navigate(Routes.LIBRARY_FAVORITES) },
                                    section = { navController.navigate(Routes.homeSection(it)) },
                                    genre = { navController.navigate(Routes.homeGenre(it)) },
                                    settings = { navController.navigate(Routes.SETTINGS) },
                                ),
                            listState = homeListState,
                            onViewAlbum = viewAlbum,
                            onViewArtist = viewArtist,
                            contextMenuHost = contextMenuHost,
                            setStar = libraryRepository::star,
                        )
                    }
                    page(Routes.LIBRARY) {
                        LibraryHubRoute(
                            navigation =
                                LibraryNavigation(
                                    playlists = { navController.navigate(Routes.LIBRARY_PLAYLISTS) },
                                    albums = { navController.navigate(Routes.LIBRARY_ALBUMS) },
                                    artists = { navController.navigate(Routes.LIBRARY_ARTISTS) },
                                    songs = { navController.navigate(Routes.LIBRARY_SONGS) },
                                    favorites = { navController.navigate(Routes.LIBRARY_FAVORITES) },
                                    downloads = { navController.navigate(Routes.DOWNLOADS) },
                                    album = openAlbum,
                                ),
                            listState = libraryListState,
                            onViewAlbum = viewAlbum,
                            onViewArtist = viewArtist,
                            contextMenuHost = contextMenuHost,
                            setStar = libraryRepository::star,
                        )
                    }
                    page(Routes.LIBRARY_PLAYLISTS) {
                        LibraryListRoute(
                            tab = LibraryTab.Playlists,
                            onBack = { navController.popBackStack() },
                            onAlbumClick = openAlbum,
                            onArtistClick = openArtist,
                            onPlaylistClick = openPlaylist,
                            onViewAlbum = viewAlbum,
                            onViewArtist = viewArtist,
                            contextMenuHost = contextMenuHost,
                            setStar = libraryRepository::star,
                        )
                    }
                    page(Routes.LIBRARY_ALBUMS) {
                        LibraryListRoute(
                            tab = LibraryTab.Albums,
                            onBack = { navController.popBackStack() },
                            onAlbumClick = openAlbum,
                            onArtistClick = openArtist,
                            onPlaylistClick = openPlaylist,
                            onViewAlbum = viewAlbum,
                            onViewArtist = viewArtist,
                            contextMenuHost = contextMenuHost,
                            setStar = libraryRepository::star,
                        )
                    }
                    page(Routes.LIBRARY_ARTISTS) {
                        LibraryListRoute(
                            tab = LibraryTab.Artists,
                            onBack = { navController.popBackStack() },
                            onAlbumClick = openAlbum,
                            onArtistClick = openArtist,
                            onPlaylistClick = openPlaylist,
                            onViewAlbum = viewAlbum,
                            onViewArtist = viewArtist,
                            contextMenuHost = contextMenuHost,
                            setStar = libraryRepository::star,
                        )
                    }
                    page(Routes.LIBRARY_SONGS) {
                        SongsRoute(
                            onBack = { navController.popBackStack() },
                            onViewAlbum = viewAlbum,
                            onViewArtist = viewArtist,
                            contextMenuHost = contextMenuHost,
                            setStar = libraryRepository::star,
                        )
                    }
                    page(Routes.LIBRARY_FAVORITES) {
                        FavoritesRoute(
                            onBack = { navController.popBackStack() },
                            onAlbumClick = openAlbum,
                            onViewAlbum = viewAlbum,
                            onViewArtist = viewArtist,
                            contextMenuHost = contextMenuHost,
                            setStar = libraryRepository::star,
                        )
                    }
                    page(
                        route = Routes.SETTINGS,
                        enterTransition = { slideInVertically(pageSpec()) { it } },
                        popExitTransition = { slideOutVertically(pageSpec()) { it } },
                    ) {
                        SettingsRoute(
                            onAddServer = { navController.navigate(Routes.ADD_SERVER) },
                            onOpenDownloads = { navController.navigate(Routes.DOWNLOADS) },
                            onOpenLicenses = { navController.navigate(Routes.LICENSES) },
                            onEditServer = { id -> navController.navigate(Routes.editServer(id)) },
                            onBack = { navController.popBackStack() },
                            dismissals = contextMenuHost.dismissals,
                        )
                    }
                    page(Routes.DOWNLOADS) {
                        DownloadsRoute(
                            onBack = { navController.popBackStack() },
                            dismissals = contextMenuHost.dismissals,
                        )
                    }
                    page(Routes.SEARCH) {
                        SearchRoute(
                            onAlbumClick = openAlbum,
                            onArtistClick = openArtist,
                            onPlaylistClick = openPlaylist,
                            onViewAlbum = viewAlbum,
                            onViewArtist = viewArtist,
                            onViewPlaylist = { playlistId ->
                                navigateDetail(Routes.PLAYLIST_DETAIL, "playlistId", playlistId, Routes.playlist(playlistId))
                            },
                            contextMenuHost = contextMenuHost,
                            setStar = libraryRepository::star,
                        )
                    }
                    page(Routes.LICENSES) {
                        LicensesRoute(onBack = { navController.popBackStack() })
                    }
                    page(
                        route = Routes.ALBUM_DETAIL,
                        arguments =
                            listOf(
                                navArgument("albumId") { type = NavType.StringType },
                                navArgument("coverArt") {
                                    type = NavType.StringType
                                    defaultValue = ""
                                },
                            ),
                    ) { entry ->
                        AlbumDetailRoute(
                            albumId = entry.arguments?.getString("albumId").orEmpty(),
                            coverArtId =
                                entry.arguments
                                    ?.getString("coverArt")
                                    .orEmpty()
                                    .ifEmpty { null },
                            onBack = { navController.popBackStack() },
                            onViewArtist = { artistId ->
                                navigateDetail(Routes.ARTIST_DETAIL, "artistId", artistId, Routes.artist(artistId))
                            },
                            contextMenuHost = contextMenuHost,
                            setStar = libraryRepository::star,
                        )
                    }
                    page(
                        route = Routes.ARTIST_DETAIL,
                        arguments =
                            listOf(
                                navArgument("artistId") { type = NavType.StringType },
                                navArgument("coverArt") {
                                    type = NavType.StringType
                                    defaultValue = ""
                                },
                            ),
                    ) { entry ->
                        ArtistDetailRoute(
                            artistId = entry.arguments?.getString("artistId").orEmpty(),
                            coverArtId =
                                entry.arguments
                                    ?.getString("coverArt")
                                    .orEmpty()
                                    .ifEmpty { null },
                            onBack = { navController.popBackStack() },
                            onAlbumClick = { album ->
                                navigateDetail(Routes.ALBUM_DETAIL, "albumId", album.id, Routes.album(album.id, album.coverArt))
                            },
                            onViewAlbum = { albumId -> navigateDetail(Routes.ALBUM_DETAIL, "albumId", albumId, Routes.album(albumId)) },
                            contextMenuHost = contextMenuHost,
                            setStar = libraryRepository::star,
                        )
                    }
                    page(
                        route = Routes.PLAYLIST_DETAIL,
                        arguments = listOf(navArgument("playlistId") { type = NavType.StringType }),
                    ) { entry ->
                        PlaylistDetailRoute(
                            playlistId = entry.arguments?.getString("playlistId").orEmpty(),
                            onBack = { navController.popBackStack() },
                            onViewAlbum = { albumId -> navigateDetail(Routes.ALBUM_DETAIL, "albumId", albumId, Routes.album(albumId)) },
                            onViewArtist = { artistId ->
                                navigateDetail(Routes.ARTIST_DETAIL, "artistId", artistId, Routes.artist(artistId))
                            },
                            contextMenuHost = contextMenuHost,
                            setStar = libraryRepository::star,
                        )
                    }
                    page(
                        route = Routes.HOME_SECTION,
                        arguments = listOf(navArgument("section") { type = NavType.StringType }),
                    ) { entry ->
                        val section = HomeSection.fromRoute(entry.arguments?.getString("section")) ?: return@page
                        HomeListRoute(
                            request = HomeListRequest(title = stringResource(section.title), section = section),
                            onBack = { navController.popBackStack() },
                            onAlbumClick = { album ->
                                navigateDetail(Routes.ALBUM_DETAIL, "albumId", album.id, Routes.album(album.id, album.coverArt))
                            },
                            onArtistClick = { artist ->
                                navigateDetail(
                                    Routes.ARTIST_DETAIL,
                                    "artistId",
                                    artist.id,
                                    Routes.artist(
                                        artist.id,
                                        artist.coverArt ?: artist.coverArts.firstOrNull(),
                                    ),
                                )
                            },
                            onViewAlbum = { albumId -> navigateDetail(Routes.ALBUM_DETAIL, "albumId", albumId, Routes.album(albumId)) },
                            onViewArtist = { artistId ->
                                navigateDetail(Routes.ARTIST_DETAIL, "artistId", artistId, Routes.artist(artistId))
                            },
                            onGenreClick = { genre -> navController.navigate(Routes.homeGenre(genre)) },
                            onDecadeClick = { decade -> navController.navigate(Routes.homeDecade(decade)) },
                            contextMenuHost = contextMenuHost,
                            setStar = libraryRepository::star,
                        )
                    }
                    page(
                        route = Routes.HOME_GENRE,
                        arguments = listOf(navArgument("genre") { type = NavType.StringType }),
                    ) { entry ->
                        val genre = entry.arguments?.getString("genre").orEmpty()
                        HomeListRoute(
                            request = HomeListRequest(title = genre, genre = genre),
                            onBack = { navController.popBackStack() },
                            onAlbumClick = { album ->
                                navigateDetail(Routes.ALBUM_DETAIL, "albumId", album.id, Routes.album(album.id, album.coverArt))
                            },
                            onArtistClick = { artist ->
                                navigateDetail(
                                    Routes.ARTIST_DETAIL,
                                    "artistId",
                                    artist.id,
                                    Routes.artist(
                                        artist.id,
                                        artist.coverArt ?: artist.coverArts.firstOrNull(),
                                    ),
                                )
                            },
                            onViewAlbum = { albumId -> navigateDetail(Routes.ALBUM_DETAIL, "albumId", albumId, Routes.album(albumId)) },
                            onViewArtist = { artistId ->
                                navigateDetail(Routes.ARTIST_DETAIL, "artistId", artistId, Routes.artist(artistId))
                            },
                            onGenreClick = { value -> navController.navigate(Routes.homeGenre(value)) },
                            onDecadeClick = { decade -> navController.navigate(Routes.homeDecade(decade)) },
                            contextMenuHost = contextMenuHost,
                            setStar = libraryRepository::star,
                        )
                    }
                    page(
                        route = Routes.HOME_DECADE,
                        arguments = listOf(navArgument("decade") { type = NavType.LongType }),
                    ) { entry ->
                        val decade = entry.arguments?.getLong("decade") ?: return@page
                        HomeListRoute(
                            request = HomeListRequest(title = stringResource(R.string.home_decade, decade), decade = decade),
                            onBack = { navController.popBackStack() },
                            onAlbumClick = { album ->
                                navigateDetail(Routes.ALBUM_DETAIL, "albumId", album.id, Routes.album(album.id, album.coverArt))
                            },
                            onArtistClick = { artist ->
                                navigateDetail(
                                    Routes.ARTIST_DETAIL,
                                    "artistId",
                                    artist.id,
                                    Routes.artist(
                                        artist.id,
                                        artist.coverArt ?: artist.coverArts.firstOrNull(),
                                    ),
                                )
                            },
                            onViewAlbum = { albumId -> navigateDetail(Routes.ALBUM_DETAIL, "albumId", albumId, Routes.album(albumId)) },
                            onViewArtist = { artistId ->
                                navigateDetail(Routes.ARTIST_DETAIL, "artistId", artistId, Routes.artist(artistId))
                            },
                            onGenreClick = { genre -> navController.navigate(Routes.homeGenre(genre)) },
                            onDecadeClick = { value -> navController.navigate(Routes.homeDecade(value)) },
                            contextMenuHost = contextMenuHost,
                            setStar = libraryRepository::star,
                        )
                    }
                    page(Routes.ADD_SERVER) {
                        AddSourceRoute(
                            onSaved = { navController.popBackStack() },
                            onBack = { navController.popBackStack() },
                            dismissals = contextMenuHost.dismissals,
                        )
                    }
                    page(
                        route = Routes.EDIT_SERVER,
                        arguments = listOf(navArgument("sourceId") { type = NavType.LongType }),
                    ) { entry ->
                        AddSourceRoute(
                            onSaved = { navController.popBackStack() },
                            onBack = { navController.popBackStack() },
                            sourceId = entry.arguments?.getLong("sourceId"),
                            dismissals = contextMenuHost.dismissals,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = barsVisible,
                enter = slideInVertically(tween(MINI_PLAYER_ANIM_MS, easing = PAGE_EASING)) { it } + fadeIn(tween(MINI_PLAYER_ANIM_MS)),
                exit = slideOutVertically(tween(MINI_PLAYER_ANIM_MS, easing = PAGE_EASING)) { it } + fadeOut(tween(MINI_PLAYER_ANIM_MS)),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { overlayPx = it.height }
                        .navigationBarsPadding()
                        .padding(bottom = 8.dp),
                ) {
                    if (syncing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 32.dp))
                    if (playerVisible) {
                        MiniPlayer(
                            state = playback,
                            coverArt = playbackController.coverArt(playback.item, thumbnail = true),
                            backdrop = appBackdrop,
                            onExpand = { settleNowPlaying(true) },
                            onPlayPause = playbackController::togglePlayPause,
                            onNext = playbackController::next,
                            onExpandDrag = { dragUpPx ->
                                nowPlayingOpen = true
                                settleJob?.cancel()
                                if (miniPlayerTopPx > 0f) {
                                    nowPlayingProgress = (dragUpPx / miniPlayerTopPx).coerceIn(0f, 1f)
                                }
                            },
                            onExpandRelease = { velocity ->
                                settleNowPlaying(
                                    open = nowPlayingProgress > 0.05f || velocity < -FLING_VELOCITY,
                                    velocity = if (miniPlayerTopPx > 0f) -velocity / miniPlayerTopPx else 0f,
                                )
                            },
                            modifier = Modifier.onGloballyPositioned { miniPlayerTopPx = it.positionInRoot().y },
                        )
                    }
                    LiquidTabBar(
                        tabs =
                            listOf(
                                TabItem(AppIcons.HomeTab, stringResource(R.string.navigation_tabs_home)),
                                TabItem(AppIcons.LibraryMusic, stringResource(R.string.navigation_tabs_library)),
                                TabItem(AppIcons.Search, stringResource(R.string.navigation_tabs_search)),
                            ),
                        selectedIndex = selectedTab,
                        onSelect = { selectTab(it) },
                        backdrop = appBackdrop,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }

            if (nowPlayingOpen) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationY = if (nowPlayingFadeOut) 0f else (1f - nowPlayingProgress) * miniPlayerTopPx
                                alpha = if (nowPlayingFadeOut) nowPlayingProgress else (nowPlayingProgress / EXPAND_FADE).coerceAtMost(1f)
                            }.draggable(
                                orientation = Orientation.Vertical,
                                state =
                                    rememberDraggableState { delta ->
                                        settleJob?.cancel()
                                        if (miniPlayerTopPx > 0f) {
                                            nowPlayingProgress = (nowPlayingProgress - delta / miniPlayerTopPx).coerceIn(0f, 1f)
                                        }
                                    },
                                onDragStopped = { velocity ->
                                    settleNowPlaying(
                                        open = nowPlayingProgress > 0.9f && velocity < FLING_VELOCITY,
                                        velocity = if (miniPlayerTopPx > 0f) -velocity / miniPlayerTopPx else 0f,
                                    )
                                },
                            ),
                ) {
                    NowPlayingRoute(
                        onBack = { settleNowPlaying(false) },
                        onQueue = { showingQueue = true },
                        onViewAlbum = { albumId ->
                            navigateDetail(Routes.ALBUM_DETAIL, "albumId", albumId, Routes.album(albumId))
                            fadeNowPlaying()
                        },
                        onViewArtist = { artistId ->
                            navigateDetail(Routes.ARTIST_DETAIL, "artistId", artistId, Routes.artist(artistId))
                            fadeNowPlaying()
                        },
                        contextMenuHost = contextMenuHost,
                        setStar = libraryRepository::star,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .graphicsLayer {
                                alpha = ((nowPlayingProgress - SCRIM_FADE_START) / (1f - SCRIM_FADE_START)).coerceIn(0f, 1f)
                            }.statusBarScrim(),
                )
            }

            AnimatedVisibility(
                visible = showingQueue,
                enter = slideInVertically(pageSpec()) { it } + fadeIn(tween(OVERLAY_DURATION_MS)),
                exit = slideOutVertically(pageSpec()) { it } + fadeOut(pageSpec()),
            ) {
                val queueStoreOwner =
                    remember {
                        object : ViewModelStoreOwner {
                            override val viewModelStore = ViewModelStore()
                        }
                    }
                DisposableEffect(queueStoreOwner) { onDispose { queueStoreOwner.viewModelStore.clear() } }
                CompositionLocalProvider(LocalViewModelStoreOwner provides queueStoreOwner) {
                    ArtworkTheme(artwork) {
                        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
                            QueueRoute(
                                open = showingQueue,
                                onBack = { showingQueue = false },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            contextMenuHost.target?.let { target ->
                ItemContextMenu(
                    target = target,
                    actions = contextMenuHost.actions,
                    onDismiss = { contextMenuHost.dismiss() },
                    onInfo = { infoTarget = it },
                    onChooseArtists = { artistChooser = it },
                )
            }

            artistChooser?.let { artists ->
                ArtistChooserSheet(
                    artists = artists,
                    onArtistClick = { artist ->
                        artistChooser = null
                        navigateDetail(
                            Routes.ARTIST_DETAIL,
                            "artistId",
                            artist.id,
                            Routes.artist(artist.id),
                        )
                    },
                    onDismiss = { artistChooser = null },
                )
            }

            when (val target = infoTarget) {
                is MenuTarget.Song -> {
                    val song = target.song
                    val genres by
                        remember(song.sourceId, song.id) { libraryRepository.songGenres(song.sourceId, song.id) }
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                    SongInfoDialog(
                        song = song,
                        download = downloads[song.id],
                        localFile = downloadRepository.localFile(song.id),
                        streamEncoding = playbackController.currentAudioEncoding().takeIf { playback.item?.id == song.id },
                        onDismiss = { infoTarget = null },
                        genres = genres,
                    )
                }

                is MenuTarget.Album -> {
                    AlbumInfoDialog(
                        album = target.album,
                        download = target.download,
                        onDismiss = { infoTarget = null },
                    )
                }

                is MenuTarget.Artist -> {
                    ArtistInfoDialog(
                        artist = target.artist,
                        onDismiss = { infoTarget = null },
                    )
                }

                is MenuTarget.Playlist -> {
                    PlaylistInfoDialog(
                        playlist = target.playlist,
                        onDismiss = { infoTarget = null },
                    )
                }

                null -> {
                    Unit
                }
            }
        }
    }

    // The NavHost registers its back callback after ours, so on a pushed route it wins and pops the
    // route under the now playing overlay. Re-register ours on every navigation so it is the most
    // recent callback in the dispatcher and gets the back first.
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val backCallback =
        remember {
            object : OnBackPressedCallback(false) {
                override fun handleOnBackPressed() {
                    when {
                        showingQueue -> showingQueue = false
                        nowPlayingOpen -> settleNowPlaying(false)
                        else -> navController.popBackStack()
                    }
                }
            }
        }
    SideEffect {
        backCallback.isEnabled = showingQueue || nowPlayingOpen || navController.previousBackStackEntry != null
    }
    DisposableEffect(backDispatcher, currentRoute, showingQueue, nowPlayingOpen) {
        backDispatcher?.addCallback(backCallback)
        onDispose { backCallback.remove() }
    }
}
