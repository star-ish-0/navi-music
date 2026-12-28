package com.subtracks.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.kyant.backdrop.backdrops.layerBackdrop
import com.subtracks.R
import com.subtracks.data.model.Album
import com.subtracks.data.model.AlbumSongItem
import com.subtracks.data.model.CoverArtRef
import com.subtracks.data.model.Song
import com.subtracks.data.source.StarType
import com.subtracks.playback.PlaybackController
import com.subtracks.ui.components.ContextMenuHost
import com.subtracks.ui.components.CoverCard
import com.subtracks.ui.components.GlassPage
import com.subtracks.ui.components.ItemActions
import com.subtracks.ui.components.MenuTarget
import com.subtracks.ui.components.SCREEN_PADDING
import com.subtracks.ui.components.ShelfHeader
import com.subtracks.ui.components.SongLine
import com.subtracks.ui.components.artistSubtitle
import com.subtracks.ui.components.statusBarScrim
import com.subtracks.ui.glass.GlassCircleButton
import com.subtracks.ui.glass.LocalBottomBarInset
import com.subtracks.ui.glass.rememberPageBackdrop
import com.subtracks.ui.icons.AppIcons
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** Where the rows of the library page lead. */
class LibraryNavigation(
    val playlists: () -> Unit,
    val albums: () -> Unit,
    val artists: () -> Unit,
    val songs: () -> Unit,
    val favorites: () -> Unit,
    val downloads: () -> Unit,
    val album: (Album) -> Unit,
)

@Composable
private fun rememberMenu(
    contextMenuHost: ContextMenuHost?,
    setStar: (StarType, String, Boolean) -> Unit,
    onViewAlbum: (String) -> Unit,
    onViewArtist: (String) -> Unit,
    playbackController: PlaybackController,
): (MenuTarget) -> Unit {
    val actions =
        ItemActions(
            playNext = { playbackController.playNext(it.sourceId, it.kind, it.refId) },
            addToQueue = { playbackController.addToQueue(it.sourceId, it.kind, it.refId) },
            setStar = setStar,
            viewAlbum = onViewAlbum,
            viewArtist = onViewArtist,
        )
    return { contextMenuHost?.show(it, actions) }
}

/** Minidisc's library page: the categories, then what was added last. */
@Composable
fun LibraryHubRoute(
    navigation: LibraryNavigation,
    listState: LazyListState,
    onViewAlbum: (String) -> Unit,
    onViewArtist: (String) -> Unit,
    setStar: (StarType, String, Boolean) -> Unit,
    contextMenuHost: ContextMenuHost? = null,
    viewModel: LibraryViewModel = koinViewModel(),
    playbackController: PlaybackController = koinInject(),
) {
    val recentlyAdded by viewModel.recentlyAdded.collectAsStateWithLifecycle(initialValue = emptyList())
    val offline by viewModel.offline.collectAsStateWithLifecycle()
    val onMenu = rememberMenu(contextMenuHost, setStar, onViewAlbum, onViewArtist, playbackController)
    val backdrop = rememberPageBackdrop()
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = LocalBottomBarInset.current

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().layerBackdrop(backdrop),
            contentPadding = PaddingValues(top = statusBar + 56.dp, bottom = bottom + 16.dp),
        ) {
            item(key = "title") {
                Text(
                    stringResource(R.string.navigation_tabs_library),
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(start = SCREEN_PADDING, end = SCREEN_PADDING, bottom = 8.dp),
                )
            }
            item(key = "categories") {
                Column {
                    LibraryRow(AppIcons.Playlist, R.string.resources_playlist_name, navigation.playlists)
                    LibraryRow(AppIcons.Album, R.string.resources_album_name, navigation.albums)
                    LibraryRow(AppIcons.Mic, R.string.resources_artist_name, navigation.artists)
                    LibraryRow(AppIcons.MusicNote, R.string.library_songs, navigation.songs)
                    LibraryRow(AppIcons.Star, R.string.library_favorites, navigation.favorites)
                    LibraryRow(AppIcons.Downloaded, R.string.downloads_title, navigation.downloads, divider = false)
                }
            }
            if (!offline && recentlyAdded.isNotEmpty()) {
                item(key = "recent-header") { ShelfHeader(stringResource(R.string.home_section_recently_added)) }
                items(recentlyAdded.chunked(2), key = { row -> "recent-${row.first().id}" }) { row ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = SCREEN_PADDING, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        row.forEach { album ->
                            CoverCard(
                                cover = viewModel.coverArt(album.coverArt, false),
                                title = album.name,
                                subtitle = album.albumArtist,
                                modifier = Modifier.weight(1f),
                                coverModifier = Modifier.fillMaxWidth().aspectRatio(1f),
                                onClick = { navigation.album(album) },
                                onLongClick = {
                                    onMenu(MenuTarget.Album(album, viewModel.coverArt(album.coverArt, true)))
                                },
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.TopStart).statusBarScrim())
        if (offline) {
            GlassCircleButton(
                backdrop = backdrop,
                onClick = { viewModel.setOffline(false) },
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 8.dp, end = SCREEN_PADDING),
            ) {
                Icon(
                    AppIcons.CloudOff,
                    contentDescription = stringResource(R.string.offline_mode_status),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun LibraryRow(
    icon: ImageVector,
    label: Int,
    onClick: () -> Unit,
    divider: Boolean = true,
) {
    Column(Modifier.clickable(onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = SCREEN_PADDING, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
            Text(stringResource(label), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(
                AppIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        if (divider) {
            HorizontalDivider(
                Modifier.padding(start = SCREEN_PADDING + 40.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}

/** Every song of the library; tapping one plays its album from there. */
@Composable
fun SongsRoute(
    onBack: () -> Unit,
    onViewAlbum: (String) -> Unit,
    onViewArtist: (String) -> Unit,
    setStar: (StarType, String, Boolean) -> Unit,
    contextMenuHost: ContextMenuHost? = null,
    viewModel: LibraryViewModel = koinViewModel(),
    playbackController: PlaybackController = koinInject(),
) {
    val songs = viewModel.allSongs.collectAsLazyPagingItems()
    val playback by playbackController.state.collectAsStateWithLifecycle()
    val onMenu = rememberMenu(contextMenuHost, setStar, onViewAlbum, onViewArtist, playbackController)
    val bottom = LocalBottomBarInset.current
    GlassPage(title = stringResource(R.string.library_songs), onBack = onBack) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topInset, bottom = bottom + 16.dp),
        ) {
            songLines(songs, viewModel::coverArt, playback.item?.id, viewModel::playSong, onMenu)
        }
    }
}

/** Starred albums and songs. */
@Composable
fun FavoritesRoute(
    onBack: () -> Unit,
    onAlbumClick: (Album) -> Unit,
    onViewAlbum: (String) -> Unit,
    onViewArtist: (String) -> Unit,
    setStar: (StarType, String, Boolean) -> Unit,
    contextMenuHost: ContextMenuHost? = null,
    viewModel: LibraryViewModel = koinViewModel(),
    playbackController: PlaybackController = koinInject(),
) {
    val albums by viewModel.favoriteAlbums.collectAsStateWithLifecycle(initialValue = emptyList())
    val songs = viewModel.favoriteSongs.collectAsLazyPagingItems()
    val playback by playbackController.state.collectAsStateWithLifecycle()
    val onMenu = rememberMenu(contextMenuHost, setStar, onViewAlbum, onViewArtist, playbackController)
    val bottom = LocalBottomBarInset.current
    GlassPage(
        title = stringResource(R.string.library_favorites),
        onBack = onBack,
        actions = { backdrop ->
            GlassCircleButton(backdrop, viewModel::shuffleFavorites, enabled = songs.itemCount > 0) {
                Icon(
                    AppIcons.Shuffle,
                    contentDescription = stringResource(R.string.controls_shuffle),
                    modifier = Modifier.size(22.dp),
                )
            }
        },
    ) { topInset ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topInset, bottom = bottom + 16.dp),
        ) {
            if (albums.isNotEmpty()) {
                item(key = "albums-header") { ShelfHeader(stringResource(R.string.resources_album_name)) }
                item(key = "albums-row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = SCREEN_PADDING),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(albums, key = { it.id }) { album ->
                            CoverCard(
                                cover = viewModel.coverArt(album.coverArt, false),
                                title = album.name,
                                subtitle = album.albumArtist,
                                modifier = Modifier.width(160.dp),
                                onClick = { onAlbumClick(album) },
                                onLongClick = {
                                    onMenu(MenuTarget.Album(album, viewModel.coverArt(album.coverArt, true)))
                                },
                            )
                        }
                    }
                }
            }
            if (songs.itemCount > 0) {
                item(key = "songs-header") { ShelfHeader(stringResource(R.string.library_songs)) }
            }
            songLines(songs, viewModel::coverArt, playback.item?.id, viewModel::playFavorite, onMenu)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.songLines(
    songs: LazyPagingItems<AlbumSongItem>,
    coverArt: (String?, Boolean) -> CoverArtRef?,
    playingSongId: String?,
    onPlay: (Song) -> Unit,
    onMenu: (MenuTarget) -> Unit,
) {
    items(songs.itemCount, key = songs.itemKey { it.song.id }) { index ->
        val item = songs[index] ?: return@items
        val cover = coverArt(item.coverArt, true)
        SongLine(
            title = item.song.title,
            subtitle = artistSubtitle(item.song.artist, item.song.artists),
            cover = cover,
            playing = item.song.id == playingSongId,
            onClick = { onPlay(item.song) },
            onMore = { onMenu(MenuTarget.Song(item.song, cover)) },
        )
    }
}
