package com.subtracks.ui.playback

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.subtracks.R
import com.subtracks.data.model.Lyrics
import com.subtracks.data.repo.SourceRepository
import kotlinx.coroutines.CancellationException
import org.koin.compose.koinInject

private sealed interface LyricsState {
    data object Loading : LyricsState

    data object Failed : LyricsState

    data class Loaded(
        val lyrics: Lyrics?,
    ) : LyricsState
}

@Composable
internal fun LyricsPanel(
    sourceId: Long?,
    songId: String?,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    repository: SourceRepository = koinInject(),
) {
    // Keyed so a new song never shows the previous song's lyrics while loading.
    key(sourceId, songId) {
        val state by
            produceState<LyricsState>(LyricsState.Loading) {
                value =
                    if (sourceId == null || songId == null) {
                        LyricsState.Loaded(null)
                    } else {
                        try {
                            LyricsState.Loaded(repository.lyrics(sourceId, songId))
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            LyricsState.Failed
                        }
                    }
            }
        Box(modifier, contentAlignment = Alignment.Center) {
            when (val current = state) {
                LyricsState.Loading -> CircularProgressIndicator(color = LocalContentColor.current)
                LyricsState.Failed -> LyricsMessage(stringResource(R.string.lyrics_error))
                is LyricsState.Loaded -> {
                    val lyrics = current.lyrics
                    if (lyrics == null) {
                        LyricsMessage(stringResource(R.string.lyrics_empty))
                    } else {
                        LyricsLines(lyrics, positionMs, onSeek)
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsMessage(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
}

@Composable
private fun LyricsLines(
    lyrics: Lyrics,
    positionMs: Long,
    onSeek: (Long) -> Unit,
) {
    val listState = rememberLazyListState()
    val active =
        if (lyrics.synced) lyrics.lines.indexOfLast { (it.startMs ?: Long.MAX_VALUE) <= positionMs } else -1
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val lead = with(LocalDensity.current) { (maxHeight / 3).roundToPx() }
        LaunchedEffect(active) {
            if (active >= 0) listState.animateScrollToItem(active, -lead)
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            itemsIndexed(lyrics.lines) { index, line ->
                val start = line.startMs
                Text(
                    text = line.text.ifBlank { "\u266A" },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = LocalContentColor.current.copy(alpha = if (!lyrics.synced || index == active) 1f else 0.4f),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = start != null) { start?.let(onSeek) }
                            .padding(vertical = 2.dp),
                )
            }
        }
    }
}
