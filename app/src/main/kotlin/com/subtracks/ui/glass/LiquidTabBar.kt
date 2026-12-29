// Adapted from the LiquidBottomTabs sample of Kyant0/AndroidLiquidGlass (Apache-2.0).
package com.subtracks.ui.glass

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

private const val LENS_RESYNC_DELAY_MS = 250L

data class TabItem(
    val icon: ImageVector,
    val label: String,
)

/** The floating glass tab bar, with a lens that can be tapped or dragged between tabs. */
@Composable
fun LiquidTabBar(
    tabs: List<TabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent = MaterialTheme.colorScheme.primary
    val container = glassTint()
    val tabsBackdrop = rememberLayerBackdrop()
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)

    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterStart) {
        val density = LocalDensity.current
        val tabWidth = with(density) { (constraints.maxWidth.toFloat() - 8.dp.toPx()) / tabs.size }
        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density) {
            derivedStateOf {
                val fraction = (offsetAnimation.value / constraints.maxWidth).fastCoerceIn(-1f, 1f)
                with(density) { 4.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction)) }
            }
        }
        val scope = rememberCoroutineScope()
        val currentTabWidth by rememberUpdatedState(tabWidth)
        var releases by remember { mutableIntStateOf(0) }
        val drag =
            remember(scope, tabs.size) {
                DampedDrag(
                    scope = scope,
                    initialValue = selectedIndex.toFloat(),
                    valueRange = 0f..(tabs.size - 1).toFloat(),
                    pressedScale = 78f / 56f,
                    onDragStopped = {
                        val tab = this.target.fastRoundToInt().fastCoerceIn(0, tabs.size - 1)
                        animateToValue(tab.toFloat())
                        // A tap on the lens itself re-selects the current tab, which pops it to its root.
                        currentOnSelect(tab)
                        releases++
                        scope.launch { offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f)) }
                    },
                    onDrag = { amount ->
                        updateValue(target + amount.x / currentTabWidth)
                        scope.launch { offsetAnimation.snapTo(offsetAnimation.value + amount.x) }
                    },
                )
            }
        LaunchedEffect(drag, selectedIndex) {
            if (drag.target != selectedIndex.toFloat()) drag.animateToValue(selectedIndex.toFloat())
        }
        // The lens stays where the finger let go, so put it back if the tab did not change after all.
        LaunchedEffect(drag, releases) {
            if (releases == 0) return@LaunchedEffect
            delay(LENS_RESYNC_DELAY_MS)
            if (drag.target != currentSelected.toFloat()) drag.animateToValue(currentSelected.toFloat())
        }

        // What the user sees and taps.
        Row(
            Modifier
                .graphicsLayer { translationX = panelOffset }
                .liquidGlass(backdrop, tint = container)
                .height(64.dp)
                .fillMaxWidth()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                TabCell(tab, scale = { 1f }, selected = index == selectedIndex) {
                    // Move the lens on the touch itself; composing the next tab takes longer.
                    drag.animateToValue(index.toFloat())
                    currentOnSelect(index)
                    releases++
                }
            }
        }

        // An invisible accent-coloured copy that only the lens samples.
        Row(
            Modifier
                .clearAndSetSemantics {}
                .alpha(0f)
                .layerBackdrop(tabsBackdrop)
                .graphicsLayer { translationX = panelOffset }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        val progress = drag.pressProgress
                        vibrancy()
                        blur(8.dp.toPx())
                        lens(24.dp.toPx() * progress, 24.dp.toPx() * progress)
                    },
                    highlight = { Highlight.Default.copy(alpha = drag.pressProgress) },
                    onDrawSurface = { drawRect(container) },
                ).height(56.dp)
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .graphicsLayer(colorFilter = ColorFilter.tint(accent)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                TabCell(tab, scale = { lerp(1f, 1.2f, drag.pressProgress) }, selected = false, onClick = null)
            }
        }

        Box(
            Modifier
                .padding(horizontal = 4.dp)
                .graphicsLayer { translationX = drag.value * tabWidth + panelOffset }
                .then(drag.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                    shape = { Capsule() },
                    effects = {
                        val progress = drag.pressProgress
                        lens(10.dp.toPx() * progress, 14.dp.toPx() * progress, chromaticAberration = true)
                    },
                    highlight = { Highlight.Default.copy(alpha = drag.pressProgress) },
                    shadow = { Shadow(alpha = drag.pressProgress) },
                    innerShadow = {
                        InnerShadow(radius = 8.dp * drag.pressProgress, alpha = drag.pressProgress)
                    },
                    layerBlock = {
                        scaleX = drag.scaleX
                        scaleY = drag.scaleY
                        val velocity = drag.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = drag.pressProgress
                        drawRect(
                            if (dark) Color.White.copy(0.1f) else Color.Black.copy(0.07f),
                            alpha = 1f - progress,
                        )
                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                    },
                ).height(56.dp)
                .fillMaxWidth(1f / tabs.size),
        )
    }
}

@Composable
private fun RowScope.TabCell(
    tab: TabItem,
    scale: () -> Float,
    selected: Boolean,
    onClick: (() -> Unit)?,
) {
    Column(
        Modifier
            .fillMaxHeight()
            .weight(1f)
            .then(
                if (onClick != null) {
                    Modifier
                        .semantics { this.selected = selected }
                        .clickable(interactionSource = null, indication = null, role = Role.Tab, onClick = onClick)
                } else {
                    Modifier
                },
            ).graphicsLayer {
                val value = scale()
                scaleX = value
                scaleY = value
            },
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(tab.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(28.dp))
        Text(
            tab.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

private class DampedDrag(
    private val scope: CoroutineScope,
    initialValue: Float,
    private val valueRange: ClosedFloatingPointRange<Float>,
    private val pressedScale: Float,
    private val onDragStopped: DampedDrag.() -> Unit,
    private val onDrag: DampedDrag.(Offset) -> Unit,
) {
    private val valueAnimation = Animatable(initialValue, 0.001f)
    private val velocityAnimation = Animatable(0f, 5f)
    private val pressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(1f, 0.001f)
    private val scaleYAnimation = Animatable(1f, 0.001f)
    private val mutex = MutatorMutex()
    private val velocityTracker = VelocityTracker()
    private var releaseJob: Job? = null

    /** Where the lens is headed. Kept here because the animation's own target lags a frame behind. */
    var target = initialValue
        private set

    val value: Float get() = valueAnimation.value
    val pressProgress: Float get() = pressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value
    val velocity: Float get() = velocityAnimation.value

    val modifier: Modifier =
        Modifier.pointerInput(this) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                press()
                var last: PointerInputChange = down
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == last.id } ?: break
                    if (change.changedToUpIgnoreConsumed()) break
                    onDrag(change.positionChange())
                    change.consume()
                    last = change
                }
                onDragStopped()
                release()
            }
        }

    private fun press() {
        releaseJob?.cancel()
        velocityTracker.resetTracking()
        scope.launch {
            launch { pressAnimation.animateTo(1f, spring(1f, 1000f, 0.001f)) }
            launch { scaleXAnimation.animateTo(pressedScale, spring(0.6f, 250f, 0.001f)) }
            launch { scaleYAnimation.animateTo(pressedScale, spring(0.7f, 250f, 0.001f)) }
        }
    }

    private fun release() {
        releaseJob?.cancel()
        releaseJob =
            scope.launch {
                withFrameNanos {}
                val threshold = (valueRange.endInclusive - valueRange.start) * 0.025f
                snapshotFlow { valueAnimation.value }
                    .filter { abs(it - target) < threshold }
                    .first()
                launch { pressAnimation.animateTo(0f, spring(1f, 1000f, 0.001f)) }
                launch { scaleXAnimation.animateTo(1f, spring(0.6f, 250f, 0.001f)) }
                launch { scaleYAnimation.animateTo(1f, spring(0.7f, 250f, 0.001f)) }
            }
    }

    fun updateValue(value: Float) {
        target = value.coerceIn(valueRange.start, valueRange.endInclusive)
        scope.launch { valueAnimation.animateTo(target, spring(1f, 1000f, 0.001f)) { updateVelocity() } }
    }

    fun animateToValue(value: Float) {
        target = value.coerceIn(valueRange.start, valueRange.endInclusive)
        scope.launch {
            mutex.mutate {
                press()
                launch { valueAnimation.animateTo(target, spring(0.85f, 500f, 0.001f)) }
                if (velocity != 0f) launch { velocityAnimation.animateTo(0f, spring(0.5f, 300f, 0.01f)) }
                release()
            }
        }
    }

    private fun updateVelocity() {
        velocityTracker.addPosition(SystemClock.uptimeMillis(), Offset(value, 0f))
        val target = velocityTracker.calculateVelocity().x / (valueRange.endInclusive - valueRange.start)
        scope.launch { velocityAnimation.animateTo(target, spring(0.5f, 300f, 0.01f)) }
    }
}
