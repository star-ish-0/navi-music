package com.subtracks.ui.library

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.subtracks.R
import com.subtracks.data.model.Album
import com.subtracks.data.model.Artist
import com.subtracks.data.model.BulkDownloadAction
import com.subtracks.data.model.Playlist
import com.subtracks.data.prefs.AlbumSort
import com.subtracks.data.prefs.ArtistSort
import com.subtracks.data.prefs.LibraryListTab
import com.subtracks.data.prefs.ListQuery
import com.subtracks.data.prefs.PlaylistSort
import com.subtracks.data.prefs.StarredFilter
import com.subtracks.data.source.StarType
import com.subtracks.playback.PlaybackController
import com.subtracks.ui.components.ContextMenuHost
import com.subtracks.ui.components.DismissOnRequest
import com.subtracks.ui.components.GlassPage
import com.subtracks.ui.components.ItemActions
import com.subtracks.ui.components.MenuTarget
import com.subtracks.ui.components.PendingDownloadDeleteConfirmation
import com.subtracks.ui.components.SearchField
import com.subtracks.ui.components.rememberPendingDownloadDelete
import com.subtracks.ui.glass.GlassCircleButton
import com.subtracks.ui.glass.LocalBottomBarInset
import com.subtracks.ui.icons.AppIcons
import kotlinx.coroutines.flow.emptyFlow
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** The browsable lists reached from the library page. */
enum class LibraryTab(
    @param:StringRes val label: Int,
) {
    Albums(R.string.resources_album_name),
    Artists(R.string.resources_artist_name),
    Playlists(R.string.resources_playlist_name),
}

data class SortOption(
    val value: String,
    @param:StringRes val label: Int,
    val descendingByDefault: Boolean = false,
)

fun LibraryTab.listTab(): LibraryListTab? = LibraryListTab.entries.firstOrNull { it.name == name }

fun sortOptionsFor(
    tab: LibraryTab,
    play: PlaySortAvailability = PlaySortAvailability(frequent = false, recent = false),
): List<SortOption> =
    when (tab) {
        LibraryTab.Albums -> {
            buildList {
                add(SortOption(AlbumSort.Name.name, R.string.resources_sort_by_name))
                add(SortOption(AlbumSort.Artist.name, R.string.resources_sort_by_artist))
                add(SortOption(AlbumSort.Year.name, R.string.resources_sort_by_year, descendingByDefault = true))
                add(SortOption(AlbumSort.Added.name, R.string.resources_sort_by_added, descendingByDefault = true))
                add(SortOption(AlbumSort.Starred.name, R.string.resources_filter_starred, descendingByDefault = true))
                if (play.frequent) {
                    add(
                        SortOption(AlbumSort.Frequent.name, R.string.resources_sort_by_frequently_played, descendingByDefault = true),
                    )
                }
                if (play.recent) {
                    add(
                        SortOption(AlbumSort.Recent.name, R.string.resources_sort_by_recently_played, descendingByDefault = true),
                    )
                }
            }
        }

        LibraryTab.Artists -> {
            buildList {
                add(SortOption(ArtistSort.Name.name, R.string.resources_sort_by_name))
                add(SortOption(ArtistSort.AlbumCount.name, R.string.resources_album_name, descendingByDefault = true))
                add(SortOption(ArtistSort.Starred.name, R.string.resources_filter_starred, descendingByDefault = true))
                if (play.frequent) {
                    add(
                        SortOption(ArtistSort.Frequent.name, R.string.resources_sort_by_frequently_played, descendingByDefault = true),
                    )
                }
                if (play.recent) {
                    add(
                        SortOption(ArtistSort.Recent.name, R.string.resources_sort_by_recently_played, descendingByDefault = true),
                    )
                }
            }
        }

        LibraryTab.Playlists -> {
            listOf(
                SortOption(PlaylistSort.Name.name, R.string.resources_sort_by_name),
                SortOption(PlaylistSort.Added.name, R.string.resources_sort_by_added, descendingByDefault = true),
                SortOption(PlaylistSort.Updated.name, R.string.resources_sort_by_updated, descendingByDefault = true),
            )
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryListRoute(
    tab: LibraryTab,
    onBack: () -> Unit,
    onAlbumClick: (Album) -> Unit,
    onArtistClick: (Artist) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onViewAlbum: (String) -> Unit,
    onViewArtist: (String) -> Unit,
    setStar: (StarType, String, Boolean) -> Unit,
    contextMenuHost: ContextMenuHost? = null,
    viewModel: LibraryViewModel = koinViewModel(),
    playbackController: PlaybackController = koinInject(),
) {
    val listTab = tab.listTab() ?: return
    val storedQuery by viewModel.listQuery(listTab).collectAsStateWithLifecycle()
    val search by viewModel.search(listTab).collectAsStateWithLifecycle()
    val offline by viewModel.offline.collectAsStateWithLifecycle()
    val playSort by viewModel.playSortAvailability.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads(listTab).collectAsStateWithLifecycle()
    val query = if (offline) storedQuery.copy(downloaded = true) else storedQuery
    val filtered = query.starred != StarredFilter.Any || query.downloaded || search.isNotEmpty()
    val resetKey = "${query.sort}|${query.descending}|${query.starred}|${query.downloaded}|$search"
    var showOptions by rememberSaveable { mutableStateOf(false) }
    var searchActive by rememberSaveable { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val dismissals = contextMenuHost?.dismissals ?: emptyFlow()
    val pendingDelete = rememberPendingDownloadDelete(dismissals, viewModel::downloadedBytes)
    val actions =
        ItemActions(
            playNext = { playbackController.playNext(it.sourceId, it.kind, it.refId) },
            addToQueue = { playbackController.addToQueue(it.sourceId, it.kind, it.refId) },
            bulkDownload = { target, action -> pendingDelete.onAction(target, action, viewModel::onDownloadAction) },
            setStar = setStar,
            viewAlbum = onViewAlbum,
            viewArtist = onViewArtist,
        )
    val onLongClick: (MenuTarget) -> Unit = {
        focusManager.clearFocus()
        contextMenuHost?.show(it, actions)
    }
    val closeSearch = {
        searchActive = false
        viewModel.setSearch(listTab, "")
    }
    val clearFilters = {
        viewModel.setListQuery(listTab, storedQuery.copy(starred = StarredFilter.Any, downloaded = false))
        viewModel.setSearch(listTab, "")
    }
    DismissOnRequest(dismissals) { showOptions = false }
    BackHandler(enabled = searchActive, onBack = closeSearch)

    Box(Modifier.fillMaxSize()) {
        GlassPage(
            title = stringResource(tab.label),
            onBack = onBack,
            actions = { backdrop ->
                GlassCircleButton(backdrop, { searchActive = !searchActive }) {
                    Icon(
                        AppIcons.Search,
                        contentDescription = stringResource(R.string.search_this_list),
                        modifier = Modifier.size(22.dp),
                    )
                }
                GlassCircleButton(backdrop, { showOptions = true }) {
                    Icon(
                        AppIcons.Sort,
                        contentDescription = stringResource(R.string.list_options),
                        tint = if (filtered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
        ) { topInset ->
            val bottomInset = LocalBottomBarInset.current + if (searchActive) 72.dp else 16.dp
            val pullState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = viewModel::sync,
                state = pullState,
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullState,
                        isRefreshing = refreshing,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = topInset),
                    )
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                when (tab) {
                    LibraryTab.Albums -> {
                        AlbumsContent(
                            viewModel.albums.collectAsLazyPagingItems(),
                            viewModel::coverArt,
                            bottomInset,
                            {
                                focusManager.clearFocus()
                                onAlbumClick(it)
                            },
                            onLongClick = onLongClick,
                            filtered = filtered,
                            onClearFilters = clearFilters,
                            resetKey = resetKey,
                            topInset = topInset,
                            onSync = viewModel::sync,
                            downloadStatuses = downloads,
                        )
                    }

                    LibraryTab.Artists -> {
                        ArtistsContent(
                            viewModel.artists.collectAsLazyPagingItems(),
                            viewModel::coverArt,
                            bottomInset,
                            {
                                focusManager.clearFocus()
                                onArtistClick(it)
                            },
                            onLongClick = onLongClick,
                            filtered = filtered,
                            onClearFilters = clearFilters,
                            resetKey = resetKey,
                            topInset = topInset,
                            onSync = viewModel::sync,
                            downloadStatuses = downloads,
                            artistArt = { viewModel.artistArt(it) },
                        )
                    }

                    LibraryTab.Playlists -> {
                        PlaylistsContent(
                            viewModel.playlists.collectAsLazyPagingItems(),
                            viewModel::coverArt,
                            bottomInset,
                            {
                                focusManager.clearFocus()
                                onPlaylistClick(it)
                            },
                            onLongClick = onLongClick,
                            filtered = filtered,
                            onClearFilters = clearFilters,
                            resetKey = resetKey,
                            topInset = topInset,
                            onSync = viewModel::sync,
                            downloadStatuses = downloads,
                        )
                    }
                }
            }
        }

        if (searchActive) {
            SearchField(
                value = search,
                onValueChange = { viewModel.setSearch(listTab, it) },
                onClose = closeSearch,
                focusRequester = searchFocus,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = LocalBottomBarInset.current + 8.dp),
            )
        }
    }

    if (showOptions) {
        ModalBottomSheet(
            onDismissRequest = { showOptions = false },
            dragHandle = null,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            ListOptionsSheet(
                listQuery = query,
                sortOptions = sortOptionsFor(tab, playSort),
                starredSupported = listTab.supportsStarred,
                canClearFilters = filtered,
                onSortChange = { viewModel.setListQuery(listTab, storedQuery.copy(sort = it)) },
                onToggleSortDirection = {
                    viewModel.setListQuery(listTab, storedQuery.copy(descending = !storedQuery.descending))
                },
                onCycleStarred = {
                    val next =
                        when (storedQuery.starred) {
                            StarredFilter.Any -> StarredFilter.Starred
                            StarredFilter.Starred -> StarredFilter.NotStarred
                            StarredFilter.NotStarred -> StarredFilter.Any
                        }
                    viewModel.setListQuery(listTab, storedQuery.copy(starred = next))
                },
                onToggleDownloaded = {
                    viewModel.setListQuery(listTab, storedQuery.copy(downloaded = !storedQuery.downloaded))
                },
                onClearFilters = clearFilters,
            )
        }
    }

    PendingDownloadDeleteConfirmation(pendingDelete) { pending ->
        viewModel.onDownloadAction(pending.list, pending.refId, BulkDownloadAction.Delete)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListOptionsSheet(
    listQuery: ListQuery,
    sortOptions: List<SortOption>,
    starredSupported: Boolean,
    canClearFilters: Boolean,
    onSortChange: (String) -> Unit,
    onToggleSortDirection: () -> Unit,
    onCycleStarred: () -> Unit,
    onToggleDownloaded: () -> Unit,
    onClearFilters: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        val naturalDescending = sortOptions.firstOrNull { it.value == listQuery.sort }?.descendingByDefault == true
        val descending = if (naturalDescending) !listQuery.descending else listQuery.descending
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.sort_by),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onToggleSortDirection) {
                Icon(
                    imageVector = if (descending) AppIcons.ArrowDown else AppIcons.ArrowUp,
                    contentDescription =
                        if (descending) {
                            stringResource(
                                R.string.sort_descending,
                            )
                        } else {
                            stringResource(R.string.sort_ascending)
                        },
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            sortOptions.forEach { option ->
                FilterChip(
                    selected = listQuery.sort == option.value,
                    onClick = {
                        if (listQuery.sort == option.value) onToggleSortDirection() else onSortChange(option.value)
                    },
                    label = { Text(stringResource(option.label)) },
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.filters),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onClearFilters,
                enabled = canClearFilters,
            ) {
                Icon(AppIcons.FilterOff, contentDescription = stringResource(R.string.components_clear_filters))
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            FilterChip(
                selected = listQuery.downloaded,
                onClick = onToggleDownloaded,
                label = { Text(stringResource(R.string.filter_downloaded)) },
                leadingIcon =
                    if (listQuery.downloaded) {
                        {
                            Icon(
                                AppIcons.Downloaded,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                            )
                        }
                    } else {
                        null
                    },
            )
            if (starredSupported) {
                FilterChip(
                    selected = listQuery.starred != StarredFilter.Any,
                    onClick = onCycleStarred,
                    label = { Text(stringResource(R.string.resources_filter_starred)) },
                    leadingIcon =
                        when (listQuery.starred) {
                            StarredFilter.Any -> {
                                null
                            }

                            StarredFilter.Starred -> {
                                {
                                    Icon(
                                        AppIcons.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                                    )
                                }
                            }

                            StarredFilter.NotStarred -> {
                                {
                                    Icon(
                                        AppIcons.Remove,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                                    )
                                }
                            }
                        },
                )
            }
        }
    }
}
