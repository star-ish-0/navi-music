package com.subtracks.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.subtracks.R
import com.subtracks.data.model.CoverArtRef
import com.subtracks.ui.glass.GlassCircleButton
import com.subtracks.ui.glass.rememberPageBackdrop
import com.subtracks.ui.icons.AppIcons

val SCREEN_PADDING = 16.dp
private val SHELF_CORNER = 8.dp

/** Minidisc's section title: bold, with a chevron when it leads somewhere. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShelfHeader(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.combinedClickable(onClick = onClick) else Modifier)
            .padding(start = SCREEN_PADDING, end = SCREEN_PADDING, top = 24.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (onClick != null) {
            Icon(
                AppIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** A cover with its captions underneath, used by shelves and grids. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CoverCard(
    cover: CoverArtRef?,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverModifier: Modifier = Modifier.size(160.dp),
    detail: String? = null,
    corner: Dp = SHELF_CORNER,
    onLongClick: (() -> Unit)? = null,
) {
    Column(modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        CoverArt(
            ref = cover,
            name = title,
            modifier = coverModifier.clip(RoundedCornerShape(corner)),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        subtitle?.let { CardCaption(it) }
        detail?.let { CardCaption(it) }
    }
}

@Composable
private fun CardCaption(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A song row with cover, two lines and a trailing "more" button. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongLine(
    title: String,
    subtitle: String?,
    cover: CoverArtRef?,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    playing: Boolean = false,
    number: Int? = null,
) {
    Column(modifier.combinedClickable(onClick = onClick, onLongClick = onMore)) {
        Row(
            Modifier.fillMaxWidth().padding(start = SCREEN_PADDING, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            number?.let {
                Text(
                    it.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(20.dp),
                )
            }
            CoverArt(ref = cover, name = title, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (playing) MaterialTheme.colorScheme.primary else Color.Unspecified,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                subtitle?.let { CardCaption(it) }
            }
            IconButton(onClick = onMore) {
                Icon(
                    AppIcons.More,
                    contentDescription = stringResource(R.string.more_options),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider(
            Modifier.padding(start = if (number == null) 76.dp else 108.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

/**
 * A pushed page: floating glass back button and actions over the content, with the large title under
 * them. [content] receives the height it must leave free at the top.
 */
@Composable
fun GlassPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.(Backdrop) -> Unit = {},
    content: @Composable (topInset: Dp) -> Unit,
) {
    val backdrop = rememberPageBackdrop()
    val density = LocalDensity.current
    var headerPx by remember { mutableIntStateOf(0) }
    val background = MaterialTheme.colorScheme.background
    Box(modifier.fillMaxSize().background(background)) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
            content(with(density) { headerPx.toDp() })
        }
        Column(
            Modifier
                .fillMaxWidth()
                .onSizeChanged { headerPx = it.height }
                .background(Brush.verticalGradient(0f to background, 0.8f to background.copy(alpha = 0.92f), 1f to Color.Transparent))
                .statusBarsPadding(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = SCREEN_PADDING, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassCircleButton(backdrop, onBack) {
                    Icon(
                        AppIcons.ArrowBack,
                        contentDescription = stringResource(R.string.navigation_back),
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                actions(backdrop)
            }
            Text(
                title,
                style = MaterialTheme.typography.headlineLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = SCREEN_PADDING, end = SCREEN_PADDING, bottom = 12.dp),
            )
        }
    }
}
