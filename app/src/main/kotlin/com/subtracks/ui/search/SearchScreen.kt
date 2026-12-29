// Layout ported from Minidisc's search tab (MPL-2.0).
package com.subtracks.ui.search

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.subtracks.R
import com.subtracks.data.db.SEARCH_MIN_LENGTH
import com.subtracks.data.model.Album
import com.subtracks.data.model.Artist
import com.subtracks.data.model.CoverArtRef
import com.subtracks.data.model.Playlist
import com.subtracks.data.model.Song
import com.subtracks.data.source.StarType
import com.subtracks.playback.PlaybackController
import com.subtracks.ui.components.ArtistArt
import com.subtracks.ui.components.ArtistIcon
import com.subtracks.ui.components.ContextMenuHost
import com.subtracks.ui.components.CoverArt
import com.subtracks.ui.components.ItemActions
import com.subtracks.ui.components.LoadingState
import com.subtracks.ui.components.MenuTarget
import com.subtracks.ui.components.SCREEN_PADDING
import com.subtracks.ui.components.artistSubtitle
import com.subtracks.ui.glass.LocalBottomBarInset
import com.subtracks.ui.icons.AppIcons
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** The result categories, in the order of the chips. */
enum class SearchFilter(
    @param:StringRes val label: Int,
    @param:StringRes val kindLabel: Int,
) {
    Songs(R.string.search_songs, R.string.search_kind_song),
    Albums(R.string.resources_album_name, R.string.search_kind_album),
    Artists(R.string.resources_artist_name, R.string.search_kind_artist),
    Playlists(R.string.resources_playlist_name, R.string.search_kind_playlist),
}

private const val SECTION_PREVIEW = 5
private val ROW_COVER = 52.dp
private val ROW_DIVIDER_INSET = SCREEN_PADDING + ROW_COVER + 12.dp
private val FIELD_CORNER = 12.dp

@Composable
fun SearchRoute(
    onAlbumClick: (Album) -> Unit,
    onArtistClick: (Artist) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onViewAlbum: (String) -> Unit,
    onViewArtist: (String) -> Unit,
    onViewPlaylist: (String) -> Unit,
    contextMenuHost: ContextMenuHost? = null,
    setStar: (StarType, String, Boolean) -> Unit,
    viewModel: SearchViewModel = koinViewModel(),
    playbackController: PlaybackController = koinInject(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val playback by playbackController.state.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val actions =
        ItemActions(
            playNext = { playbackController.playNext(it.sourceId, it.kind, it.refId) },
            addToQueue = { playbackController.addToQueue(it.sourceId, it.kind, it.refId) },
            setStar = setStar,
            viewAlbum = onViewAlbum,
            viewArtist = onViewArtist,
        )

    fun open(match: SearchMatch) {
        focusManager.clearFocus()
        viewModel.remember(match.toRecent())
        when (match) {
            is SearchMatch.SongMatch -> viewModel.play(match.item.song)
            is SearchMatch.AlbumMatch -> onAlbumClick(match.album)
            is SearchMatch.ArtistMatch -> onArtistClick(match.artist)
            is SearchMatch.PlaylistMatch -> onPlaylistClick(match.playlist)
        }
    }

    SearchScreen(
        query = query,
        onQueryChange = viewModel::setQuery,
        results = results,
        recent = recent,
        coverArt = viewModel::coverArt,
        artistArt = { viewModel.artistArt(it) },
        playingSongId = playback.item?.id,
        onOpen = { open(it) },
        onLongClick = {
            focusManager.clearFocus()
            contextMenuHost?.show(it, actions)
        },
        onRecentClick = { item ->
            focusManager.clearFocus()
            viewModel.remember(item)
            when (item.kind) {
                SearchFilter.Songs -> viewModel.playRecent(item)
                SearchFilter.Albums -> onViewAlbum(item.id)
                SearchFilter.Artists -> onViewArtist(item.id)
                SearchFilter.Playlists -> onViewPlaylist(item.id)
            }
        },
        onClearRecent = viewModel::clearRecent,
    )
}

private fun SearchMatch.toRecent(): RecentSearch =
    when (this) {
        is SearchMatch.SongMatch -> {
            val song: Song = item.song
            RecentSearch(song.sourceId, filter, song.id, song.title, song.artist, item.coverArt)
        }

        is SearchMatch.AlbumMatch -> {
            RecentSearch(album.sourceId, filter, album.id, album.name, album.albumArtist, album.coverArt)
        }

        is SearchMatch.ArtistMatch -> {
            RecentSearch(artist.sourceId, filter, artist.id, artist.name, null, artist.coverArt ?: artist.coverArts.firstOrNull())
        }

        is SearchMatch.PlaylistMatch -> {
            RecentSearch(playlist.sourceId, filter, playlist.id, playlist.name, null, playlist.coverArt)
        }
    }

@Composable
internal fun SearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    results: SearchResults,
    recent: List<RecentSearch>,
    coverArt: (String?, Boolean) -> CoverArtRef?,
    artistArt: (Artist) -> ArtistArt,
    playingSongId: String?,
    onOpen: (SearchMatch) -> Unit,
    onLongClick: (MenuTarget) -> Unit,
    onRecentClick: (RecentSearch) -> Unit,
    onClearRecent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The field keeps its own text so typing never waits for the view model to echo it back.
    var text by rememberSaveable { mutableStateOf(query) }
    var focused by remember { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf<SearchFilter?>(null) }
    val focusManager = LocalFocusManager.current
    val searching = focused || text.isNotEmpty()

    fun change(value: String) {
        text = value
        onQueryChange(value)
    }
    LaunchedEffect(Unit) { if (text != query) onQueryChange(text) }

    Column(modifier.fillMaxSize().statusBarsPadding()) {
        AnimatedVisibility(
            visible = !searching,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Text(
                stringResource(R.string.navigation_tabs_search),
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(start = SCREEN_PADDING, end = SCREEN_PADDING, top = 56.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = SCREEN_PADDING, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchBox(
                value = text,
                onValueChange = ::change,
                onFocusChange = { focused = it },
                modifier = Modifier.weight(1f),
            )
            AnimatedVisibility(
                visible = searching,
                enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut(),
            ) {
                Text(
                    stringResource(R.string.actions_cancel),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                    modifier =
                        Modifier
                            .clickable(role = Role.Button) {
                                change("")
                                filter = null
                                focusManager.clearFocus()
                            }.padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
                )
            }
        }
        when {
            text.isBlank() -> {
                RecentList(recent, coverArt, onRecentClick, onClearRecent)
            }

            !searchReady(text) -> {
                SearchMessage(stringResource(R.string.search_min_length, SEARCH_MIN_LENGTH))
            }

            else -> {
                ScopeChips(selected = filter, onSelect = { filter = it })
                ResultList(
                    query = text,
                    results = results,
                    filter = filter,
                    onFilter = { filter = it },
                    coverArt = coverArt,
                    artistArt = artistArt,
                    playingSongId = playingSongId,
                    onOpen = onOpen,
                    onLongClick = onLongClick,
                )
            }
        }
    }
}

@Composable
private fun SearchBox(
    value: String,
    onValueChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val placeholder = stringResource(R.string.search_field_placeholder)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        modifier =
            modifier
                .onFocusChanged { onFocusChange(it.isFocused) }
                .semantics { contentDescription = placeholder },
        decorationBox = { field ->
            Row(
                Modifier
                    .clip(RoundedCornerShape(FIELD_CORNER))
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))
                    .heightIn(min = 44.dp)
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Search, contentDescription = null, tint = muted, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    field()
                }
                if (value.isNotEmpty()) {
                    IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(44.dp)) {
                        Icon(
                            AppIcons.CloseCircle,
                            contentDescription = stringResource(R.string.search_clear_field),
                            tint = muted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun ScopeChips(
    selected: SearchFilter?,
    onSelect: (SearchFilter?) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = SCREEN_PADDING, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        (listOf<SearchFilter?>(null) + SearchFilter.entries).forEach { scope ->
            val active = scope == selected
            val container by animateColorAsState(
                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f),
                label = "chip",
            )
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(container)
                    .clickable(role = Role.Tab) { onSelect(scope) }
                    .heightIn(min = 40.dp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(scope?.label ?: R.string.search_all),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) Color.White else MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}

@Composable
private fun ResultList(
    query: String,
    results: SearchResults,
    filter: SearchFilter?,
    onFilter: (SearchFilter) -> Unit,
    coverArt: (String?, Boolean) -> CoverArtRef?,
    artistArt: (Artist) -> ArtistArt,
    playingSongId: String?,
    onOpen: (SearchMatch) -> Unit,
    onLongClick: (MenuTarget) -> Unit,
) {
    val matches = remember(results) { rankResults(results, results.query) }
    val shown = if (filter == null) matches else matches.filter { it.filter == filter }
    if (shown.isEmpty()) {
        // Results that still answer older text are not "nothing found" yet.
        if (results.query == query) {
            SearchMessage(
                title = stringResource(R.string.search_no_results, query),
                detail = stringResource(R.string.search_try_again),
            )
        } else {
            LoadingState()
        }
        return
    }

    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    var scrolledFor by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(results.query, filter) {
        val key = "${results.query}|$filter"
        if (key != scrolledFor) {
            scrolledFor = key
            listState.scrollToItem(0)
        }
    }
    LaunchedEffect(listState.isScrollInProgress) { if (listState.isScrollInProgress) keyboard?.hide() }

    val best = shown.first().takeIf { filter == null }
    val sections = shown.filter { it.key != best?.key }.groupBy { it.filter }
    val row: @Composable (SearchMatch) -> Unit = { match ->
        MatchRow(match, coverArt, artistArt, playingSongId, onOpen, onLongClick)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = LocalBottomBarInset.current + 24.dp),
    ) {
        if (best != null) {
            item(key = "header-best") { SectionTitle(stringResource(R.string.search_top_result)) }
            item(key = "best-${best.key}") { row(best) }
        }
        sections.forEach { (group, values) ->
            item(key = "header-$group") { SectionTitle(stringResource(group.label)) }
            items(if (filter == null) values.take(SECTION_PREVIEW) else values, key = { it.key }) { row(it) }
            if (filter == null && values.size > SECTION_PREVIEW) {
                item(key = "more-$group") {
                    TextButton(onClick = { onFilter(group) }, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(stringResource(R.string.search_see_all))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        modifier = Modifier.padding(start = SCREEN_PADDING, end = SCREEN_PADDING, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun MatchRow(
    match: SearchMatch,
    coverArt: (String?, Boolean) -> CoverArtRef?,
    artistArt: (Artist) -> ArtistArt,
    playingSongId: String?,
    onOpen: (SearchMatch) -> Unit,
    onLongClick: (MenuTarget) -> Unit,
) {
    val kind = stringResource(match.filter.kindLabel)

    fun menuTarget(): MenuTarget =
        when (match) {
            is SearchMatch.SongMatch -> MenuTarget.Song(match.item.song, coverArt(match.item.coverArt, true))
            is SearchMatch.AlbumMatch -> MenuTarget.Album(match.album, coverArt(match.album.coverArt, true))
            is SearchMatch.ArtistMatch -> MenuTarget.Artist(match.artist, artistArt(match.artist).primary)
            is SearchMatch.PlaylistMatch -> MenuTarget.Playlist(match.playlist, coverArt(match.playlist.coverArt, true))
        }

    val detail =
        when (match) {
            is SearchMatch.SongMatch -> artistSubtitle(match.item.song.artist, match.item.song.artists)
            is SearchMatch.AlbumMatch -> match.album.albumArtist
            is SearchMatch.ArtistMatch -> null
            is SearchMatch.PlaylistMatch -> null
        }
    SearchRow(
        title = match.title,
        subtitle = listOfNotNull(kind, detail?.takeIf { it.isNotBlank() }).joinToString(" · "),
        highlighted = match is SearchMatch.SongMatch && match.item.song.id == playingSongId,
        onClick = { onOpen(match) },
        onLongClick = { onLongClick(menuTarget()) },
        onMore = { onLongClick(menuTarget()) },
    ) {
        val shape = Modifier.size(ROW_COVER)
        when (match) {
            is SearchMatch.ArtistMatch -> {
                ArtistIcon(match.artist, artistArt(match.artist), shape.clip(CircleShape))
            }

            is SearchMatch.SongMatch -> {
                CoverArt(coverArt(match.item.coverArt, true), match.title, shape.clip(RoundedCornerShape(6.dp)))
            }

            is SearchMatch.AlbumMatch -> {
                CoverArt(coverArt(match.album.coverArt, true), match.title, shape.clip(RoundedCornerShape(6.dp)))
            }

            is SearchMatch.PlaylistMatch -> {
                CoverArt(coverArt(match.playlist.coverArt, true), match.title, shape.clip(RoundedCornerShape(6.dp)))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onMore: (() -> Unit)? = null,
    cover: @Composable () -> Unit,
) {
    Column(modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Row(
            Modifier.fillMaxWidth().padding(start = SCREEN_PADDING, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            cover()
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (highlighted) MaterialTheme.colorScheme.primary else Color.Unspecified,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onMore != null) {
                IconButton(onClick = onMore) {
                    Icon(AppIcons.More, stringResource(R.string.more_options), Modifier.size(20.dp))
                }
            } else {
                Icon(
                    AppIcons.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp).size(18.dp),
                )
            }
        }
        HorizontalDivider(Modifier.padding(start = ROW_DIVIDER_INSET), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun RecentList(
    recent: List<RecentSearch>,
    coverArt: (String?, Boolean) -> CoverArtRef?,
    onClick: (RecentSearch) -> Unit,
    onClear: () -> Unit,
) {
    if (recent.isEmpty()) {
        SearchMessage(
            title = stringResource(R.string.search_empty_title),
            detail = stringResource(R.string.search_empty_message),
            icon = AppIcons.Search,
        )
        return
    }
    var confirmingClear by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = LocalBottomBarInset.current + 24.dp),
    ) {
        item(key = "header") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Box(Modifier.weight(1f)) { SectionTitle(stringResource(R.string.search_recent)) }
                TextButton(onClick = { confirmingClear = true }, modifier = Modifier.padding(end = 4.dp)) {
                    Text(stringResource(R.string.search_recent_clear))
                }
            }
        }
        items(recent, key = { "${it.kind}-${it.id}" }) { item ->
            val kind = stringResource(item.kind.kindLabel)
            val shape = if (item.kind == SearchFilter.Artists) CircleShape else RoundedCornerShape(6.dp)
            SearchRow(
                title = item.title,
                subtitle = listOfNotNull(kind, item.subtitle).joinToString(" · "),
                onClick = { onClick(item) },
            ) {
                CoverArt(coverArt(item.coverArt, true), item.title, Modifier.size(ROW_COVER).clip(shape))
            }
        }
    }
    if (confirmingClear) {
        AlertDialog(
            onDismissRequest = { confirmingClear = false },
            title = { Text(stringResource(R.string.search_recent_clear_title)) },
            text = { Text(stringResource(R.string.search_recent_clear_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingClear = false
                        onClear()
                    },
                ) { Text(stringResource(R.string.search_recent_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingClear = false }) { Text(stringResource(R.string.actions_cancel)) }
            },
        )
    }
}

/** The centred notice shown in place of a list. */
@Composable
private fun SearchMessage(
    title: String,
    detail: String? = null,
    icon: ImageVector? = null,
) {
    Column(
        Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, top = 48.dp, bottom = LocalBottomBarInset.current),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon?.let {
            Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(16.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
        )
        detail?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
