package com.subtracks.ui.home

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.kyant.backdrop.backdrops.layerBackdrop
import com.subtracks.R
import com.subtracks.data.model.Album
import com.subtracks.data.model.AlbumSongItem
import com.subtracks.data.model.CoverArtRef
import com.subtracks.data.model.Playlist
import com.subtracks.data.model.Song
import com.subtracks.data.source.StarType
import com.subtracks.playback.PlaybackController
import com.subtracks.ui.components.ContextMenuHost
import com.subtracks.ui.components.CoverCard
import com.subtracks.ui.components.EmptyState
import com.subtracks.ui.components.ItemActions
import com.subtracks.ui.components.LoadingState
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

/** Where the chevrons of the home shelves lead. */
class HomeNavigation(
    val album: (Album) -> Unit,
    val playlist: (Playlist) -> Unit,
    val allPlaylists: () -> Unit,
    val favorites: () -> Unit,
    val section: (HomeSection) -> Unit,
    val genre: (String) -> Unit,
    val settings: () -> Unit,
)

@Composable
fun HomeRoute(
    navigation: HomeNavigation,
    listState: LazyListState,
    onViewAlbum: (String) -> Unit,
    onViewArtist: (String) -> Unit,
    contextMenuHost: ContextMenuHost? = null,
    setStar: (StarType, String, Boolean) -> Unit,
    viewModel: HomeViewModel = koinViewModel(),
    playbackController: PlaybackController = koinInject(),
) {
    val offline by viewModel.offline.collectAsStateWithLifecycle()
    val feed by viewModel.feed.collectAsStateWithLifecycle()
    val playback by playbackController.state.collectAsStateWithLifecycle()
    val actions =
        ItemActions(
            playNext = { playbackController.playNext(it.sourceId, it.kind, it.refId) },
            addToQueue = { playbackController.addToQueue(it.sourceId, it.kind, it.refId) },
            setStar = setStar,
            viewAlbum = onViewAlbum,
            viewArtist = onViewArtist,
        )
    val onMenu: (MenuTarget) -> Unit = { contextMenuHost?.show(it, actions) }
    val backdrop = rememberPageBackdrop()
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = LocalBottomBarInset.current

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
            if (!offline && feed.loading) {
                LoadingState()
            } else if (!offline && feed.isEmpty) {
                EmptyState(
                    text = stringResource(R.string.home_empty),
                    actionLabel = stringResource(R.string.sync),
                    onAction = viewModel::sync,
                )
            } else {
                val downloadedAlbums = viewModel.downloadedAlbums.collectAsLazyPagingItems()
                val downloadedSongs by viewModel.downloadedSongs.collectAsStateWithLifecycle(initialValue = emptyList())
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = statusBar + 56.dp, bottom = bottom + 16.dp),
                ) {
                    item(key = "title") {
                        Text(
                            stringResource(R.string.navigation_tabs_home),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            ),
                            modifier = Modifier.padding(horizontal = SCREEN_PADDING),
                        )
                    }
                    if (offline) {
                        val albums = List(downloadedAlbums.itemCount.coerceAtMost(20)) { downloadedAlbums.peek(it) }.filterNotNull()
                        albumShelf("downloaded", R.string.home_downloaded_albums, albums, viewModel::coverArt, navigation, onMenu)
                        songShelf(
                            R.string.home_downloaded_songs,
                            downloadedSongs,
                            viewModel::coverArt,
                            playback.item?.id,
                            viewModel::playDownloaded,
                            onMenu,
                            onHeader = null,
                        )
                    } else {
                        playlistShelf(feed.playlists, viewModel::coverArt, navigation, onMenu)
                        songShelf(
                            R.string.home_favorite_songs,
                            feed.favoriteSongs,
                            viewModel::coverArt,
                            playback.item?.id,
                            viewModel::playStarred,
                            onMenu,
                            onHeader = navigation.favorites,
                        )
                        albumShelf(
                            "favorite",
                            R.string.home_favorite_albums,
                            feed.favoriteAlbums,
                            viewModel::coverArt,
                            navigation,
                            onMenu,
                            onHeader = navigation.favorites,
                        )
                        albumShelf(
                            "recent",
                            R.string.home_recently_played,
                            feed.recentlyPlayed,
                            viewModel::coverArt,
                            navigation,
                            onMenu,
                            onHeader = { navigation.section(HomeSection.RecentlyPlayedAlbums) },
                        )
                        albumShelf(
                            "rotation",
                            R.string.home_heavy_rotation,
                            feed.heavyRotation,
                            viewModel::coverArt,
                            navigation,
                            onMenu,
                            onHeader = { navigation.section(HomeSection.MostPlayedAlbums) },
                        )
                        albumShelf(
                            "rediscover",
                            R.string.home_section_rediscover,
                            feed.rediscover,
                            viewModel::coverArt,
                            navigation,
                            onMenu,
                            onHeader = { navigation.section(HomeSection.Rediscover) },
                        )
                        albumShelf(
                            "your-artists",
                            R.string.home_from_your_artists,
                            feed.fromYourArtists,
                            viewModel::coverArt,
                            navigation,
                            onMenu,
                        )
                        albumShelf(
                            "added",
                            R.string.home_section_recently_added,
                            feed.recentlyAdded,
                            viewModel::coverArt,
                            navigation,
                            onMenu,
                            onHeader = { navigation.section(HomeSection.RecentlyAddedAlbums) },
                        )
                        feed.genreShelves.forEach { shelf ->
                            item(key = "genre-header-${shelf.genre}") {
                                ShelfHeader(shelf.genre, onClick = { navigation.genre(shelf.genre) })
                            }
                            item(key = "genre-row-${shelf.genre}") {
                                AlbumRow(shelf.albums, viewModel::coverArt, navigation, onMenu)
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.TopStart).statusBarScrim())
        Row(
            Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 8.dp, end = SCREEN_PADDING),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (offline) {
                GlassCircleButton(backdrop, viewModel::exitOffline) {
                    Icon(
                        AppIcons.CloudOff,
                        contentDescription = stringResource(R.string.offline_mode_status),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            GlassCircleButton(backdrop, navigation.settings) {
                Icon(
                    AppIcons.Settings,
                    contentDescription = stringResource(R.string.navigation_tabs_settings),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

private fun LazyListScope.playlistShelf(
    playlists: List<Playlist>,
    coverArt: (String?, Boolean) -> CoverArtRef?,
    navigation: HomeNavigation,
    onMenu: (MenuTarget) -> Unit,
) {
    if (playlists.isEmpty()) return
    item(key = "playlists-header") {
        ShelfHeader(stringResource(R.string.home_your_playlists), onClick = navigation.allPlaylists)
    }
    item(key = "playlists-row") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = SCREEN_PADDING),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(playlists, key = { it.id }) { playlist ->
                val changed = playlist.changed.takeIf { it > 0 } ?: playlist.created
                CoverCard(
                    cover = coverArt(playlist.coverArt, false),
                    title = playlist.name,
                    subtitle =
                        changed.takeIf { it > 0 }?.let {
                            stringResource(
                                R.string.home_updated,
                                DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS).toString(),
                            )
                        },
                    detail =
                        pluralStringResource(R.plurals.song_count, playlist.songCount.toInt(), playlist.songCount.toInt()),
                    coverModifier = Modifier.size(250.dp),
                    corner = 12.dp,
                    modifier = Modifier.size(width = 250.dp, height = 314.dp),
                    onClick = { navigation.playlist(playlist) },
                    onLongClick = { onMenu(MenuTarget.Playlist(playlist, coverArt(playlist.coverArt, true))) },
                )
            }
        }
    }
}

private fun LazyListScope.songShelf(
    title: Int,
    songs: List<AlbumSongItem>,
    coverArt: (String?, Boolean) -> CoverArtRef?,
    playingSongId: String?,
    onPlay: (Song) -> Unit,
    onMenu: (MenuTarget) -> Unit,
    onHeader: (() -> Unit)?,
) {
    if (songs.isEmpty()) return
    item(key = "songs-header-$title") { ShelfHeader(stringResource(title), onClick = onHeader) }
    items(songs, key = { "song-$title-${it.song.id}" }) { item ->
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

private fun LazyListScope.albumShelf(
    key: String,
    title: Int,
    albums: List<Album>,
    coverArt: (String?, Boolean) -> CoverArtRef?,
    navigation: HomeNavigation,
    onMenu: (MenuTarget) -> Unit,
    onHeader: (() -> Unit)? = null,
) {
    if (albums.isEmpty()) return
    item(key = "$key-header") { ShelfHeader(stringResource(title), onClick = onHeader) }
    item(key = "$key-row") { AlbumRow(albums, coverArt, navigation, onMenu) }
}

@Composable
private fun AlbumRow(
    albums: List<Album>,
    coverArt: (String?, Boolean) -> CoverArtRef?,
    navigation: HomeNavigation,
    onMenu: (MenuTarget) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = SCREEN_PADDING),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(albums, key = { it.id }) { album ->
            CoverCard(
                cover = coverArt(album.coverArt, false),
                title = album.name,
                subtitle = album.albumArtist,
                modifier = Modifier.size(width = 160.dp, height = 206.dp),
                onClick = { navigation.album(album) },
                onLongClick = { onMenu(MenuTarget.Album(album, coverArt(album.coverArt, true))) },
            )
        }
    }
}
