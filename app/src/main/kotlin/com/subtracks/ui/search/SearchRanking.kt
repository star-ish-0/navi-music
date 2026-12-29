// Ranking adapted from Minidisc's LibrarySearchRanking (MPL-2.0).
package com.subtracks.ui.search

import com.subtracks.data.model.Album
import com.subtracks.data.model.AlbumSongItem
import com.subtracks.data.model.Artist
import com.subtracks.data.model.Playlist
import java.text.Normalizer

private const val EXACT_TITLE = 1000
private const val TITLE_PREFIX = 800
private const val TITLE_CONTAINS = 600
private const val WORD_PREFIXES = 500
private const val ALL_WORDS = 200

private val COMBINING_MARKS = Regex("\\p{Mn}+")
private val SEPARATORS = Regex("[^\\p{L}\\p{N}]+")

/** One row of the search results, whatever it is. */
internal sealed interface SearchMatch {
    val key: String
    val filter: SearchFilter
    val title: String
    val detail: String

    data class SongMatch(
        val item: AlbumSongItem,
    ) : SearchMatch {
        override val key = "song-${item.song.id}"
        override val filter = SearchFilter.Songs
        override val title = item.song.title
        override val detail = listOfNotNull(item.song.artist, item.song.album).joinToString(" ")
    }

    data class AlbumMatch(
        val album: Album,
    ) : SearchMatch {
        override val key = "album-${album.id}"
        override val filter = SearchFilter.Albums
        override val title = album.name
        override val detail = album.albumArtist.orEmpty()
    }

    data class ArtistMatch(
        val artist: Artist,
    ) : SearchMatch {
        override val key = "artist-${artist.id}"
        override val filter = SearchFilter.Artists
        override val title = artist.name
        override val detail = ""
    }

    data class PlaylistMatch(
        val playlist: Playlist,
    ) : SearchMatch {
        override val key = "playlist-${playlist.id}"
        override val filter = SearchFilter.Playlists
        override val title = playlist.name
        override val detail = playlist.comment.orEmpty()
    }
}

internal fun normalizeForSearch(text: String): String =
    Normalizer
        .normalize(text, Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .lowercase()
        .replace(SEPARATORS, " ")
        .trim()

/** How well a title answers the query: exact first, then prefixes, then anything that mentions it. */
internal fun searchScore(
    title: String,
    detail: String,
    query: String,
): Int {
    val wanted = normalizeForSearch(query)
    if (wanted.isEmpty()) return 0
    val name = normalizeForSearch(title)
    val words = wanted.split(' ')
    val nameWords = name.split(' ')
    return when {
        name == wanted -> EXACT_TITLE
        name.startsWith(wanted) -> TITLE_PREFIX
        name.contains(wanted) -> TITLE_CONTAINS
        words.all { word -> nameWords.any { it.startsWith(word) } } -> WORD_PREFIXES
        words.all { "$name ${normalizeForSearch(detail)}".contains(it) } -> ALL_WORDS
        else -> 0
    }
}

/** Everything that matched, best first. Ties keep artists, albums, songs and playlists in that order. */
internal fun rankResults(
    results: SearchResults,
    query: String,
): List<SearchMatch> {
    val matches =
        results.artists.map(SearchMatch::ArtistMatch) +
            results.albums.map(SearchMatch::AlbumMatch) +
            results.songs.map(SearchMatch::SongMatch) +
            results.playlists.map(SearchMatch::PlaylistMatch)
    return matches
        .distinctBy { it.key }
        .map { it to searchScore(it.title, it.detail, query) }
        .sortedByDescending { it.second }
        .map { it.first }
}
