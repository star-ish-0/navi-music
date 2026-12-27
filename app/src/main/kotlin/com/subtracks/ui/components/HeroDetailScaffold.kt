package com.subtracks.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.subtracks.R
import com.subtracks.data.model.BulkDownloadAction
import com.subtracks.data.model.CoverArtRef
import com.subtracks.data.model.ListDownloadStatus
import com.subtracks.ui.theme.ArtworkColors
import com.subtracks.ui.theme.ArtworkTheme
import com.subtracks.ui.theme.HeroGradient
import com.subtracks.ui.theme.baseArtworkColors
import com.subtracks.ui.theme.heroBarColor
import kotlinx.coroutines.launch

private const val FADE_DISTANCE_DP = 64

private val MAX_HERO_HEIGHT = 440.dp

/**
 * A themed detail screen: endless artwork gradient, a fading top bar, and a lazy list whose first
 * item is [header]. The header and its controls are measured so the bar fades in as they scroll off.
 *
 * [content] emits the rows after the header and assumes they share a uniform height, which is used
 * to estimate the scroll offset for the bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeroDetailScaffold(
    artwork: ArtworkColors?,
    title: String,
    onBack: () -> Unit,
    header: @Composable (controlsModifier: Modifier, topInset: Dp) -> Unit,
    content: LazyListScope.(rowModifier: Modifier) -> Unit,
    modifier: Modifier = Modifier,
    contentReady: Boolean = true,
) {
    val effectiveArtwork = artwork ?: baseArtworkColors()
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        ArtworkTheme(effectiveArtwork) {
            BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                val listState = rememberRestorableLazyListState(contentReady)
                val scope = rememberCoroutineScope()
                val fill = rememberViewportFill(listState)
                val density = LocalDensity.current
                val screenHeightPx = with(density) { maxHeight.toPx() }
                val statusBarTop = WindowInsets.statusBars.getTop(density)
                val statusBarDp = with(density) { statusBarTop.toDp() }
                val navBarBottom = WindowInsets.navigationBars.getBottom(density)
                val barHeightPx = statusBarTop + with(density) { TopAppBarDefaults.TopAppBarExpandedHeight.toPx() }
                val fadeDistancePx = with(density) { FADE_DISTANCE_DP.dp.toPx() }

                var headerHeightPx by rememberSaveable { mutableFloatStateOf(0f) }
                var rowHeightPx by rememberSaveable { mutableFloatStateOf(0f) }
                var controlsTopPx by rememberSaveable { mutableFloatStateOf(0f) }
                val scrollPx by remember {
                    derivedStateOf {
                        val index = listState.firstVisibleItemIndex
                        val before = if (index <= 0) 0f else headerHeightPx + rowHeightPx * (index - 1)
                        (before + listState.firstVisibleItemScrollOffset).coerceAtLeast(0f)
                    }
                }
                val barFraction by remember {
                    derivedStateOf {
                        if (controlsTopPx <= 0f || fadeDistancePx <= 0f) {
                            0f
                        } else {
                            ((scrollPx - (controlsTopPx - barHeightPx)) / fadeDistancePx).coerceIn(0f, 1f)
                        }
                    }
                }
                val barColor by
                    remember(effectiveArtwork, barHeightPx, screenHeightPx) {
                        derivedStateOf {
                            heroBarColor(effectiveArtwork, scrollPx, barHeightPx, screenHeightPx)
                        }
                    }

                HeroGradient(
                    colors = effectiveArtwork,
                    scrollPx = { scrollPx },
                    modifier = Modifier.fillMaxSize(),
                )

                LazyColumn(
                    state = listState,
                    contentPadding =
                        PaddingValues(
                            bottom = 16.dp + with(density) { navBarBottom.toDp() },
                        ),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
                        Box(Modifier.onSizeChanged { headerHeightPx = it.height.toFloat() }) {
                            header(
                                Modifier.onGloballyPositioned { controlsTopPx = it.positionInParent().y },
                                statusBarDp,
                            )
                        }
                    }
                    content(Modifier.onSizeChanged { rowHeightPx = it.height.toFloat() })
                    item { Spacer(Modifier.height(fill)) }
                }

                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .graphicsLayer { alpha = 1f - barFraction }
                        .statusBarScrim(),
                )

                TopAppBar(
                    title = {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.graphicsLayer { alpha = barFraction },
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier =
                                Modifier.drawBehind { drawCircle(Color.Black.copy(alpha = 0.35f * (1f - barFraction))) },
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.navigation_back),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .drawBehind { drawRect(barColor.copy(alpha = barFraction)) }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClickLabel = stringResource(R.string.scroll_to_top),
                            ) { scope.launch { listState.animateScrollToItem(0) } },
                )
            }
        }
    }
}

@Composable
private fun rememberRestorableLazyListState(contentReady: Boolean): LazyListState {
    val state = rememberLazyListState()
    var index by rememberSaveable { mutableIntStateOf(state.firstVisibleItemIndex) }
    var offset by rememberSaveable { mutableIntStateOf(state.firstVisibleItemScrollOffset) }
    var pending by remember { mutableStateOf(index > 0 || offset > 0) }
    LaunchedEffect(contentReady) {
        if (contentReady && pending) {
            val target = index.coerceAtMost((state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
            state.scrollToItem(target, offset)
            pending = false
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
            .collect { (currentIndex, currentOffset) ->
                if (!pending) {
                    index = currentIndex
                    offset = currentOffset
                }
            }
    }
    return state
}

@Composable
private fun HeroSubtitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

fun ListDownloadStatus.actions(): List<BulkDownloadAction> =
    when {
        complete -> listOf(BulkDownloadAction.Delete)
        downloading > 0 -> listOf(BulkDownloadAction.Cancel)
        downloaded > 0 -> listOf(BulkDownloadAction.Download, BulkDownloadAction.Delete)
        else -> listOf(BulkDownloadAction.Download)
    }

fun ListDownloadStatus.action(): BulkDownloadAction = actions().first()

@Composable
private fun downloadActionLabel(action: BulkDownloadAction): String =
    when (action) {
        BulkDownloadAction.Download -> stringResource(R.string.actions_download)
        BulkDownloadAction.Cancel -> stringResource(R.string.actions_download_cancel)
        BulkDownloadAction.Delete -> stringResource(R.string.delete_download)
    }

@Composable
fun HeroHeader(
    art: CoverArtRef?,
    name: String,
    subtitle: String,
    hasSongs: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    downloadStatus: ListDownloadStatus,
    onDownloadAction: (BulkDownloadAction) -> Unit,
    onMore: () -> Unit,
    topInset: Dp,
    modifier: Modifier = Modifier,
    controlsModifier: Modifier = Modifier,
    thumbnailRef: CoverArtRef? = null,
    comment: String? = null,
    onSubtitleClick: (() -> Unit)? = null,
    nameMaxLines: Int = 2,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val coverHeight = if (maxWidth < MAX_HERO_HEIGHT) maxWidth else MAX_HERO_HEIGHT
            CoverArt(
                ref = art,
                name = name,
                thumbnailRef = thumbnailRef,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(coverHeight)
                        // Its own layer, so the fade erases only the artwork and the gradient shows through.
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(0.68f to Color.Black, 1f to Color.Transparent),
                                blendMode = BlendMode.DstIn,
                            )
                        },
            )
            IconButton(
                onClick = onMore,
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = topInset + 8.dp, end = 12.dp)
                        .background(Color.Black.copy(alpha = 0.35f), CircleShape),
            ) {
                Icon(Icons.Rounded.MoreHoriz, contentDescription = stringResource(R.string.more_options), tint = Color.White)
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = nameMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                val click =
                    if (onSubtitleClick != null) {
                        Modifier.clickable(onClickLabel = stringResource(R.string.open_artist)) { onSubtitleClick() }
                    } else {
                        Modifier
                    }
                HeroSubtitle(subtitle, click.padding(vertical = 4.dp))
            }
            if (!comment.isNullOrBlank()) HeroSubtitle(comment)
            Row(
                modifier = controlsModifier.fillMaxWidth().padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val circle = LocalContentColor.current.copy(alpha = 0.16f)
                IconButton(
                    onClick = onShuffle,
                    enabled = hasSongs,
                    modifier = Modifier.size(52.dp).background(circle, CircleShape),
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = stringResource(R.string.controls_shuffle_play))
                }
                Button(
                    onClick = onPlay,
                    enabled = hasSongs,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.controls_play), style = MaterialTheme.typography.titleMedium)
                }
                val action = downloadStatus.action()
                val canDelete = BulkDownloadAction.Delete in downloadStatus.actions()
                Box(
                    modifier =
                        Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(circle)
                            .combinedClickable(
                                enabled = hasSongs,
                                role = Role.Button,
                                onClick = { onDownloadAction(action) },
                                onClickLabel = downloadActionLabel(action),
                                onLongClick = if (canDelete) ({ onDownloadAction(BulkDownloadAction.Delete) }) else null,
                                onLongClickLabel = if (canDelete) stringResource(R.string.delete_download) else null,
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    when (action) {
                        BulkDownloadAction.Delete -> {
                            Icon(Icons.Rounded.DownloadDone, contentDescription = stringResource(R.string.delete_download))
                        }

                        BulkDownloadAction.Cancel -> {
                            CircularProgressIndicator(
                                progress = { downloadStatus.downloaded.toFloat() / downloadStatus.total },
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.dp,
                            )
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.actions_download_cancel),
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        BulkDownloadAction.Download -> {
                            Icon(Icons.Rounded.Download, contentDescription = stringResource(R.string.actions_download))
                        }
                    }
                }
            }
        }
    }
}
