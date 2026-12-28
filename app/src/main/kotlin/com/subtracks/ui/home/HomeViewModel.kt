package com.subtracks.ui.home

import com.subtracks.R
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.subtracks.data.model.Album
import com.subtracks.data.model.AlbumSongItem
import com.subtracks.data.model.CoverArtRef
import com.subtracks.data.model.Playlist
import com.subtracks.data.model.Song
import com.subtracks.data.repo.LibraryRepository
import com.subtracks.data.repo.SourceRepository
import com.subtracks.data.repo.rediscoverCutoff
import com.subtracks.data.sync.SyncManager
import com.subtracks.data.sync.SyncStatus
import com.subtracks.playback.PlaybackController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val PREVIEW_LIMIT = 10
private const val FAVORITE_SONGS_LIMIT = 3
private const val HEAVY_ROTATION_LIMIT = 12
private const val RECENT_FETCH_LIMIT = 20
private const val MOST_PLAYED_FETCH_LIMIT = 40
private const val GENRE_SHELVES = 5
private const val GENRE_SHELF_LIMIT = 20
const val HOME_DOWNLOADED_LIMIT = 5

enum class HomeSection(
    @param:StringRes val title: Int,
) {
    RecentlyPlayedAlbums(R.string.resources_sort_by_recently_played),
    RecentlyPlayedArtists(R.string.home_section_recently_played_artists),
    MostPlayedAlbums(R.string.home_section_most_played),
    MostPlayedArtists(R.string.home_section_most_played_artists),
    Genres(R.string.home_section_genres),
    Decades(R.string.home_section_decades),
    RecentlyStarredSongs(R.string.home_section_recently_starred),
    RecentlyAddedAlbums(R.string.home_section_recently_added),
    Rediscover(R.string.home_section_rediscover),
    ;

    companion object {
        fun fromRoute(value: String?): HomeSection? = entries.firstOrNull { it.name == value }
    }
}

data class GenreShelf(
    val genre: String,
    val albums: List<Album>,
)

/** The sections of Minidisc's home feed, in the order they are shown. */
data class HomeFeed(
    val playlists: List<Playlist> = emptyList(),
    val favoriteSongs: List<AlbumSongItem> = emptyList(),
    val favoriteAlbums: List<Album> = emptyList(),
    val recentlyPlayed: List<Album> = emptyList(),
    val heavyRotation: List<Album> = emptyList(),
    val rediscover: List<Album> = emptyList(),
    val fromYourArtists: List<Album> = emptyList(),
    val recentlyAdded: List<Album> = emptyList(),
    val genreShelves: List<GenreShelf> = emptyList(),
    val loading: Boolean = false,
) {
    val isEmpty: Boolean
        get() =
            playlists.isEmpty() && favoriteSongs.isEmpty() && favoriteAlbums.isEmpty() &&
                recentlyPlayed.isEmpty() && recentlyAdded.isEmpty()
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val libraryRepository: LibraryRepository,
    private val sourceRepository: SourceRepository,
    private val syncManager: SyncManager,
    private val playbackController: PlaybackController,
) : ViewModel() {
    val offline: StateFlow<Boolean> =
        sourceRepository.offline.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun exitOffline() {
        sourceRepository.setOfflineMode(false)
    }

    private val activeSource = libraryRepository.activeSourceId.filterNotNull()

    val downloadedAlbums: Flow<PagingData<Album>> =
        activeSource.flatMapLatest { libraryRepository.downloadedAlbumsPage(it) }.cachedIn(viewModelScope)

    val downloadedSongs: Flow<List<AlbumSongItem>> =
        activeSource.flatMapLatest { libraryRepository.downloadedSongs(it, HOME_DOWNLOADED_LIMIT) }

    val feed: StateFlow<HomeFeed> =
        activeSource
            .flatMapLatest { sourceId ->
                val favorites =
                    combine(
                        libraryRepository.latestPlaylists(sourceId, PREVIEW_LIMIT),
                        libraryRepository.recentlyStarredSongs(sourceId, FAVORITE_SONGS_LIMIT),
                        libraryRepository.favoriteAlbums(sourceId, PREVIEW_LIMIT),
                    ) { playlists, songs, albums -> Triple(playlists, songs, albums) }
                val plays =
                    combine(
                        libraryRepository.recentlyPlayedAlbums(sourceId, RECENT_FETCH_LIMIT),
                        libraryRepository.mostPlayedAlbums(sourceId, MOST_PLAYED_FETCH_LIMIT),
                        libraryRepository.rediscoverAlbums(sourceId, rediscoverCutoff(), PREVIEW_LIMIT),
                    ) { recent, frequent, rediscover -> Triple(recent, frequent, rediscover) }
                val added =
                    combine(
                        libraryRepository.addedFromYourArtists(sourceId, PREVIEW_LIMIT),
                        libraryRepository.recentlyAddedAlbums(sourceId, PREVIEW_LIMIT),
                    ) { fromArtists, recent -> fromArtists to recent }
                val genres =
                    libraryRepository.largestAlbumGenres(sourceId, GENRE_SHELVES).flatMapLatest { names ->
                        if (names.isEmpty()) {
                            flowOf(emptyList())
                        } else {
                            combine(
                                names.map { genre ->
                                    libraryRepository
                                        .albumsOfGenre(sourceId, genre, GENRE_SHELF_LIMIT)
                                        .map { GenreShelf(genre, it) }
                                },
                            ) { it.toList() }
                        }
                    }
                combine(favorites, plays, added, genres) { favorite, play, new, shelves ->
                    val (playlists, songs, albums) = favorite
                    val (recent, frequent, rediscover) = play
                    val shown = (recent + albums).mapTo(mutableSetOf()) { it.id }
                    HomeFeed(
                        playlists = playlists,
                        favoriteSongs = songs,
                        favoriteAlbums = albums,
                        recentlyPlayed = recent.take(PREVIEW_LIMIT),
                        heavyRotation = frequent.filterNot { it.id in shown }.take(HEAVY_ROTATION_LIMIT),
                        rediscover = rediscover,
                        fromYourArtists = new.first,
                        recentlyAdded = new.second,
                        genreShelves = shelves,
                    )
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeFeed(loading = true))

    fun coverArt(
        coverArt: String?,
        thumbnail: Boolean,
    ): CoverArtRef? = sourceRepository.coverArt(coverArt, thumbnail)

    fun playStarred(song: Song) {
        viewModelScope.playStarredList(libraryRepository, playbackController, song)
    }

    fun playDownloaded(song: Song) {
        viewModelScope.playDownloadedList(libraryRepository, playbackController, song)
    }

    fun sync() {
        if (syncManager.status.value !is SyncStatus.Running) syncManager.requestSync()
    }
}

internal fun CoroutineScope.playSongInContext(
    libraryRepository: LibraryRepository,
    playbackController: PlaybackController,
    song: Song,
) {
    launch {
        val albumId = song.albumId
        if (albumId == null) {
            playbackController.playSong(song.sourceId, song.id)
        } else {
            val ordinal = libraryRepository.albumSongOrdinal(song.sourceId, albumId, song.id)
            playbackController.playAlbum(song.sourceId, albumId, ordinal)
        }
    }
}

internal fun CoroutineScope.playStarredList(
    libraryRepository: LibraryRepository,
    playbackController: PlaybackController,
    song: Song,
) {
    launch {
        val ordinal = libraryRepository.starredSongOrdinal(song.sourceId, song.id)
        playbackController.playStarred(song.sourceId, ordinal)
    }
}

internal fun CoroutineScope.playGenreList(
    libraryRepository: LibraryRepository,
    playbackController: PlaybackController,
    genre: String,
    song: Song,
) {
    launch {
        val ordinal = libraryRepository.genreSongOrdinal(song.sourceId, genre, song.sortName, song.id)
        playbackController.playGenre(song.sourceId, genre, ordinal)
    }
}

internal fun CoroutineScope.playDownloadedList(
    libraryRepository: LibraryRepository,
    playbackController: PlaybackController,
    song: Song,
) {
    launch {
        val ordinal = libraryRepository.downloadedSongOrdinal(song.sourceId, song.id)
        playbackController.playDownloaded(song.sourceId, ordinal)
    }
}
