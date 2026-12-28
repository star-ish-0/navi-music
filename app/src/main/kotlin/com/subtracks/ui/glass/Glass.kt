package com.subtracks.ui.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.shapes.Capsule

/** Space covered by the floating mini player and tab bar; scrolling screens pad their end by this. */
val LocalBottomBarInset = compositionLocalOf { 0.dp }

/** Blur needs Android 12 (the refraction, Android 13); older devices get a nearly opaque surface. */
internal val glassSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
fun glassTint(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val base = if (dark) Color(0xFF1C1816) else Color(0xFFFFFFFF)
    val alpha =
        when {
            !glassSupported -> 0.94f
            dark -> 0.55f
            else -> 0.62f
        }
    return base.copy(alpha = alpha)
}

/**
 * A backdrop that records the page behind the glass. The node tagged with it must not contain the
 * glass that samples it, or the layer would draw itself.
 */
@Composable
fun rememberPageBackdrop(background: Color = MaterialTheme.colorScheme.background): LayerBackdrop =
    rememberLayerBackdrop {
        drawRect(background)
        drawContent()
    }

@Composable
fun Modifier.liquidGlass(
    backdrop: Backdrop,
    shape: () -> Shape = { Capsule() },
    tint: Color = glassTint(),
    blurRadius: Dp = 8.dp,
    refraction: Dp = 24.dp,
): Modifier =
    if (glassSupported) {
        drawBackdrop(
            backdrop = backdrop,
            shape = shape,
            effects = {
                vibrancy()
                blur(blurRadius.toPx())
                lens(refraction.toPx(), refraction.toPx())
            },
            onDrawSurface = { drawRect(tint) },
        )
    } else {
        val outline = shape()
        shadow(8.dp, outline)
            .clip(outline)
            .background(tint)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, outline)
    }

/** The round glass buttons of the navigation bar (back, share, more, settings, close). */
@Composable
fun GlassCircleButton(
    backdrop: Backdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    tint: Color = glassTint(),
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .size(size)
            .liquidGlass(backdrop, tint = tint, blurRadius = 4.dp, refraction = 12.dp)
            .clip(Capsule())
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}
