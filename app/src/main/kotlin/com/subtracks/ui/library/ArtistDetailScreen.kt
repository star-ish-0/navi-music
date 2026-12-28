package com.subtracks.ui.library

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.backdrops.layerBackdrop
import com.subtracks.R
import com.subtracks.data.model.Album
import com.subtracks.data.model.AlbumSongItem
import com.subtracks.data.model.ArtistAlbums
import com.subtracks.data.model.BulkDownloadAction
import com.subtracks.data.source.StarType
import com.subtracks.playback.PlaybackController
import com.subtracks.ui.components.ArtistArt
import com.subtracks.ui.components.ArtistHeroArt
import com.subtracks.ui.components.CloseWhenDownloadsGone
import com.subtracks.ui.components.ContextMenuHost
import com.subtracks.ui.components.CoverArt
import com.subtracks.ui.components.CoverCard
import com.subtracks.ui.components.ItemActions
import com.subtracks.ui.components.MenuTarget
import com.subtracks.ui.components.PendingDownloadDeleteConfirmation
import com.subtracks.ui.components.SCREEN_PADDING
import com.subtracks.ui.components.ShelfHeader
import com.subtracks.ui.components.SongLine
import com.subtracks.ui.components.rememberPendingDownloadDelete
import com.subtracks.ui.glass.GlassCircleButton
import com.subtracks.ui.glass.LocalBottomBarInset
import com.subtracks.ui.glass.rememberPageBackdrop
import com.subtracks.ui.icons.AppIcons
import com.subtracks.ui.theme.ArtworkTheme
import com.subtracks.ui.theme.baseArtworkColors
import com.subtracks.ui.theme.rememberArtworkColors
import kotlinx.coroutines.flow.emptyFlow
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val HERO_HEIGHT = 480.dp
private const val HERO_FADE_START = 0.5f
private const val THEME_TRANSITION_MS = 100
private const val TOP_SONGS_COLLAPSED = 5

/** Releases this short are listed as singles and EPs. */
private const val SINGLE_OR_EP_MAX_SONGS = 6

/** The artist page, in Minidisc's order: hero, latest release, songs, then the releases. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ArtistDetailRoute(
    artistId: String,
    coverArtId: String?,
    onBack: () -> Unit,
    onAlbumClick: (Album) -> Unit,
    onViewAlbum: (String) -> Unit,
    contextMenuHost: ContextMenuHost? = null,
    setStar: (StarType, String, Boolean) -> Unit,
    viewModel: ArtistDetailViewModel = koinViewModel(key = artistId) { parametersOf(artistId) },
    playbackController: PlaybackController = koinInject(),
) {
    val artist by viewModel.artist.collectAsStateWithLifecycle()
    val artistName by viewModel.artistName.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val topSongs by viewModel.topSongs.collectAsStateWithLifecycle()
    val likedSongs by viewModel.likedSongs.collectAsStateWithLifecycle()
    val bio by viewModel.artistBio.collectAsStateWithLifecycle()
    val bioLoading by viewModel.bioLoading.collectAsStateWithLifecycle()
    val bioUnavailable by viewModel.bioUnavailable.collectAsStateWithLifecycle()
    LaunchedEffect(artistId) { viewModel.refreshBio() }
    val art by viewModel.art.collectAsStateWithLifecycle()
    val artThumbnail by viewModel.artThumbnail.collectAsStateWithLifecycle()
    val heroArt by viewModel.heroArt.collectAsStateWithLifecycle()
    val downloadStatus by viewModel.downloadStatus.collectAsStateWithLifecycle()
    val offline by viewModel.offline.collectAsStateWithLifecycle()
    val playback by playbackController.state.collectAsStateWithLifecycle()
    CloseWhenDownloadsGone(downloadStatus.downloaded, offline, onBack)
    val pendingDelete = rememberPendingDownloadDelete(contextMenuHost?.dismissals ?: emptyFlow(), viewModel::downloadedBytes)
    val shortcutArt = remember(coverArtId) { coverArtId?.let { viewModel.coverArt(it, true) } }
    val actions =
        ItemActions(
            playNext = { playbackController.playNext(it.sourceId, it.kind, it.refId) },
            addToQueue = { playbackController.addToQueue(it.sourceId, it.kind, it.refId) },
            bulkDownload = { target, action -> pendingDelete.onAction(target, action, viewModel::onDownloadAction) },
            setStar = setStar,
            viewAlbum = onViewAlbum,
        )
    val onMenu: (MenuTarget) -> Unit = { contextMenuHost?.show(it, actions) }
    val releases = albums ?: ArtistAlbums()
    val name = artistName.orEmpty().ifBlank { artist?.name.orEmpty() }
    var showInfo by rememberSaveable { mutableStateOf(false) }
    var showAllTopSongs by rememberSaveable { mutableStateOf(false) }

    val artwork =
        rememberArtworkColors(shortcutArt ?: artThumbnail ?: art, THEME_TRANSITION_MS, fallbackName = artistName)
            ?: baseArtworkColors()
    val context = LocalContext.current
    val shareLabel = stringResource(R.string.actions_share)
    val share = {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, name)
        context.startActivity(Intent.createChooser(send, shareLabel))
    }

    val latest =
        remember(releases, offline) {
            if (offline) null else releases.albumCredits.maxWithOrNull(compareBy<Album> { it.year ?: 0 }.thenBy { it.created })
        }
    val (singles, fullAlbums) =
        remember(releases) { releases.albumCredits.partition { it.songCount in 1..SINGLE_OR_EP_MAX_SONGS } }

    ArtworkTheme(artwork) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            val body = artwork.gradientLow
            val backdrop = rememberPageBackdrop(body)
            val listState = rememberLazyListState()
            val barPx = with(LocalDensity.current) { (HERO_HEIGHT - 160.dp).toPx() }
            val barFraction by remember(barPx) {
                derivedStateOf {
                    if (listState.firstVisibleItemIndex > 0) {
                        1f
                    } else {
                        ((listState.firstVisibleItemScrollOffset - barPx) / (barPx / 3f)).coerceIn(0f, 1f)
                    }
                }
            }
            val bottom = LocalBottomBarInset.current

            Box(Modifier.fillMaxSize().background(body)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().layerBackdrop(backdrop),
                    contentPadding = PaddingValues(bottom = bottom + 24.dp),
                ) {
                    item(key = "hero") {
                        Hero(
                            art = heroArt ?: ArtistArt(image = art, thumbnail = artThumbnail),
                            name = name,
                            background = body,
                            starred = artist?.starred != null,
                            onInfo = { showInfo = true },
                            onPlay = viewModel::shuffle,
                            onStar = { artist?.let { setStar(StarType.Artist, it.id, it.starred == null) } },
                        )
                    }
                    latest?.let { album ->
                        item(key = "latest-header") { ShelfHeader(stringResource(R.string.artist_latest_release)) }
                        item(key = "latest") {
                            LatestRelease(
                                album = album,
                                viewModel = viewModel,
                                onClick = { onAlbumClick(album) },
                                onLongClick = { onMenu(MenuTarget.Album(album, viewModel.coverArt(album.coverArt, true))) },
                            )
                        }
                    }
                    if (topSongs.isNotEmpty()) {
                        item(key = "top-header") {
                            ShelfHeader(
                                stringResource(R.string.artist_top_songs),
                                onClick =
                                    if (topSongs.size > TOP_SONGS_COLLAPSED) {
                                        { showAllTopSongs = !showAllTopSongs }
                                    } else {
                                        null
                                    },
                            )
                        }
                        songs(
                            key = "top",
                            songs = if (showAllTopSongs) topSongs else topSongs.take(TOP_SONGS_COLLAPSED),
                            viewModel = viewModel,
                            playingSongId = playback.item?.id,
                            onMenu = onMenu,
                        )
                    }
                    if (likedSongs.isNotEmpty()) {
                        item(key = "liked-header") { ShelfHeader(stringResource(R.string.artist_liked_songs)) }
                        songs(
                            key = "liked",
                            songs = likedSongs,
                            viewModel = viewModel,
                            playingSongId = playback.item?.id,
                            onMenu = onMenu,
                        )
                    }
                    releaseShelf("albums", R.string.artist_section_albums, fullAlbums, viewModel, onAlbumClick, onMenu)
                    releaseShelf("singles", R.string.artist_singles_eps, singles, viewModel, onAlbumClick, onMenu)
                    releaseShelf(
                        "appearances",
                        R.string.artist_section_appearances,
                        releases.appearances,
                        viewModel,
                        onAlbumClick,
                        onMenu,
                    )
                }

                val barColor = body
                Row(
                    Modifier
                        .fillMaxWidth()
                        .drawBehind { drawRect(barColor.copy(alpha = barFraction * 0.94f)) }
                        .statusBarsPadding()
                        .padding(horizontal = SCREEN_PADDING, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassCircleButton(backdrop, onBack) {
                        BarIcon(AppIcons.ArrowBack, stringResource(R.string.navigation_back))
                    }
                    Text(
                        name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).graphicsLayer { alpha = barFraction },
                    )
                    GlassCircleButton(backdrop, share) { BarIcon(AppIcons.Share, shareLabel) }
                    GlassCircleButton(
                        backdrop,
                        onClick = { artist?.let { onMenu(MenuTarget.Artist(it, artThumbnail ?: art, downloadStatus)) } },
                    ) {
                        BarIcon(AppIcons.More, stringResource(R.string.more_options))
                    }
                }
            }

            if (showInfo) {
                ModalBottomSheet(onDismissRequest = { showInfo = false }) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp)
                            .padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            pluralStringResource(R.plurals.resources_album_count, releases.count, releases.count.toLong()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            bio?.biography?.takeIf { it.isNotBlank() }
                                ?: stringResource(
                                    when {
                                        bioLoading -> R.string.artist_bio_loading
                                        bioUnavailable -> R.string.artist_bio_unavailable
                                        else -> R.string.artist_bio_empty
                                    },
                                ),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }
    }

    PendingDownloadDeleteConfirmation(pendingDelete) { pending ->
        viewModel.onDownloadAction(pending.list, pending.refId, BulkDownloadAction.Delete)
    }
}

@Composable
private fun BarIcon(
    icon: ImageVector,
    description: String,
) {
    Icon(icon, contentDescription = description, modifier = Modifier.size(22.dp))
}

@Composable
private fun Hero(
    art: ArtistArt,
    name: String,
    background: Color,
    starred: Boolean,
    onInfo: () -> Unit,
    onPlay: () -> Unit,
    onStar: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().height(HERO_HEIGHT)) {
        ArtistHeroArt(
            art = art,
            name = name,
            modifier =
                Modifier
                    .fillMaxSize()
                    // Its own layer, so the fade erases only the picture and the page colour shows through.
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(HERO_FADE_START to Color.Black, 1f to Color.Transparent),
                            blendMode = BlendMode.DstIn,
                        )
                    },
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                name,
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                val soft = LocalContentColor.current.copy(alpha = 0.14f)
                HeroButton(AppIcons.Info, stringResource(R.string.info), soft, LocalContentColor.current, 48, onInfo)
                HeroButton(
                    AppIcons.Play,
                    stringResource(R.string.shuffle_artist),
                    MaterialTheme.colorScheme.onBackground,
                    background,
                    66,
                    onPlay,
                )
                HeroButton(
                    if (starred) AppIcons.Star else AppIcons.StarBorder,
                    stringResource(if (starred) R.string.actions_unstar else R.string.actions_star),
                    soft,
                    LocalContentColor.current,
                    48,
                    onStar,
                )
            }
        }
    }
}

@Composable
private fun HeroButton(
    icon: ImageVector,
    description: String,
    container: Color,
    content: Color,
    size: Int,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(container)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = content, modifier = Modifier.size((size * 0.42f).dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LatestRelease(
    album: Album,
    viewModel: ArtistDetailViewModel,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = SCREEN_PADDING)
            .clip(RoundedCornerShape(16.dp))
            .background(LocalContentColor.current.copy(alpha = 0.10f))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            ref = viewModel.coverArt(album.coverArt, true),
            name = album.name,
            modifier = Modifier.size(88.dp).clip(RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val secondary = MaterialTheme.colorScheme.onSurfaceVariant
            album.year?.let { Text(it.toString(), style = MaterialTheme.typography.bodySmall, color = secondary) }
            Text(
                album.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                pluralStringResource(R.plurals.song_count, album.songCount.toInt(), album.songCount.toInt()),
                style = MaterialTheme.typography.bodySmall,
                color = secondary,
            )
        }
    }
}

private fun LazyListScope.songs(
    key: String,
    songs: List<AlbumSongItem>,
    viewModel: ArtistDetailViewModel,
    playingSongId: String?,
    onMenu: (MenuTarget) -> Unit,
) {
    itemsIndexed(songs, key = { _, item -> "$key-${item.song.id}" }) { index, item ->
        val cover = viewModel.coverArt(item.coverArt, true)
        SongLine(
            title = item.song.title,
            subtitle = item.song.album,
            cover = cover,
            number = index + 1,
            playing = item.song.id == playingSongId,
            onClick = { viewModel.playSong(item.song) },
            onMore = { onMenu(MenuTarget.Song(item.song, cover)) },
        )
    }
}

private fun LazyListScope.releaseShelf(
    key: String,
    title: Int,
    albums: List<Album>,
    viewModel: ArtistDetailViewModel,
    onAlbumClick: (Album) -> Unit,
    onMenu: (MenuTarget) -> Unit,
) {
    if (albums.isEmpty()) return
    item(key = "$key-header") { ShelfHeader(stringResource(title)) }
    item(key = "$key-row") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = SCREEN_PADDING),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(albums, key = { it.id }) { album ->
                CoverCard(
                    cover = viewModel.coverArt(album.coverArt, false),
                    title = album.name,
                    subtitle = album.year?.toString(),
                    modifier = Modifier.width(160.dp),
                    onClick = { onAlbumClick(album) },
                    onLongClick = { onMenu(MenuTarget.Album(album, viewModel.coverArt(album.coverArt, true))) },
                )
            }
        }
    }
}
