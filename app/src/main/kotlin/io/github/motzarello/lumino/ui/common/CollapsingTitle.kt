package io.github.motzarello.lumino.ui.common

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.motzarello.lumino.ui.theme.barSpring
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Large centered title of a main screen. While the content scrolls it shrinks, then leaves. It comes back small when the
 * content is at the top again, and only a new drag that starts from there makes it large.
 *
 * [scroll] moves [content]. [fixed] stays at the top without the title, and [hide] takes the title away on its own.
 * [window] is the part of the screen where the content is seen.
 */
@Composable
fun CollapsingTitle(
    title: String,
    style: TextStyle,
    topInset: Dp,
    scroll: ScrollableState,
    window: ContentWindow,
    hide: Boolean = false,
    fixed: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val motion = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val haptics = LocalHapticFeedback.current
    val state = rememberSaveable(
        scroll,
        haptics,
        saver = listSaver({ listOf(it.small, it.gone) }, { TitleState(it[0], it[1], scroll, motion, haptics) }),
    ) {
        TitleState(0f, 0f, scroll, motion, haptics)
    }
    // At rest the title is never halfway. This also follows screen readers and keyboards, which scroll without a drag.
    LaunchedEffect(state, hide) {
        state.hide = hide
        snapshotFlow { scroll.isScrollInProgress to scroll.canScrollBackward }.collectLatest { (moving, away) ->
            if (!moving) state.settle(away || hide)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(state) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    state.onTouch()
                }
            }
            .nestedScroll(state),
    ) {
        // A drag on the title scrolls the content too.
        Column(Modifier.scrollable(scroll, Orientation.Vertical, reverseDirection = true)) {
            Title(title, style, topInset, state)
            fixed()
        }
        Box(Modifier.weight(1f).clip(window)) { content() }
    }
}

@Composable
private fun Title(title: String, style: TextStyle, topInset: Dp, state: TitleState) {
    val smallSize = MaterialTheme.typography.titleLarge.fontSize
    // In a low window the title would leave no room for the content.
    val above = if (LocalWindowInfo.current.containerDpSize.height < 480.dp) 16.dp else 40.dp
    Layout(
        content = {
            Text(
                text = title,
                modifier = Modifier.padding(horizontal = ScreenMargin).semantics { heading() },
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                style = style,
            )
        },
    ) { (text), constraints ->
        val placeable = text.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val top = topInset.toPx()
        val smallScale = smallSize.toPx() / style.fontSize.toPx()
        val large = top + above.toPx() + placeable.height + 40.dp.toPx()
        // Small, it is where the bar of a page inside Settings has its own: they follow one another.
        val smallLine = max(64.dp.toPx(), placeable.height * smallScale + 16.dp.toPx())
        val small = top + smallLine + 8.dp.toPx()
        val gone = top + 8.dp.toPx()
        state.toSmall = large - small
        state.toGone = small - gone
        // Only the measurement reads it, so that a scroll does not compose anything.
        val shrink = state.small
        val leave = state.gone
        val center = lerp(top + above.toPx() + placeable.height / 2f, top + smallLine / 2, shrink) - leave * state.toGone
        layout(constraints.maxWidth, (lerp(large, small, shrink) - leave * state.toGone).roundToInt()) {
            placeable.placeWithLayer(
                x = (constraints.maxWidth - placeable.width) / 2,
                y = (center - placeable.height / 2f).roundToInt(),
            ) {
                scaleX = lerp(1f, smallScale, shrink)
                scaleY = scaleX
                alpha = 1 - leave
            }
        }
    }
}

/** Opening is heavier than closing: the title moves this much of what the finger does. */
private const val Resistance = 0.45f

/** A drag that brings the title below this opens it. The speed does not count: light, quick drags would open it by accident. */
private const val OpensAt = 0.65f

/** How far over its size a drag can pull it. */
private const val Beyond = 0.2f

private class TitleState(
    small: Float,
    gone: Float,
    private val scroll: ScrollableState,
    private val motion: FiniteAnimationSpec<Float>,
    private val haptics: HapticFeedback,
) : NestedScrollConnection {
    /** From 0, large, to 1, small. The spring and a drag beyond the end go a little over. */
    var small by mutableFloatStateOf(small)
        private set

    /** From 0, in its place, to 1, out of the screen. Only a small title leaves. */
    var gone by mutableFloatStateOf(gone)
        private set

    /** How many pixels of scroll each of the two takes. */
    var toSmall = 1f
    var toGone = 1f

    var hide = false
    private var mayOpen = false
    private var opening = false
    private var feltLarge = small < 1f

    fun onTouch() {
        // The last moments of its return do not count: nobody would see that it has not ended.
        mayOpen = !scroll.canScrollBackward && gone < 0.1f
    }

    suspend fun settle(away: Boolean) = coroutineScope {
        val large = !away && small < if (opening) OpensAt else 0.5f
        launch {
            if (away) {
                // On its own, as in a search: no spring and no vibration.
                feltLarge = false
                if (small != 1f) animate(small, 1f, animationSpec = motion) { value, _ -> small = value }
            } else {
                spring(large)
            }
        }
        val out = if (away) 1f else 0f
        if (gone != out) animate(gone, out, animationSpec = motion) { value, _ -> gone = value.coerceIn(0f, 1f) }
    }

    private suspend fun spring(large: Boolean) {
        feel(large)
        val end = if (large) 0f else 1f
        if (small != end) animate(small, end, animationSpec = barSpring()) { value, _ -> small = value }
    }

    /** Once for each change of size, as soon as releasing the title would confirm it. */
    private fun feel(large: Boolean) {
        if (feltLarge == large) return
        feltLarge = large
        haptics.performHapticFeedback(if (large) HapticFeedbackType.GestureThresholdActivate else HapticFeedbackType.SegmentTick)
    }

    private fun moveSmall(y: Float): Float {
        val before = small
        small = (before - y / toSmall).coerceIn(min(before, 0f), max(before, 1f))
        return (before - small) * toSmall
    }

    private fun moveGone(y: Float): Float {
        val before = gone
        gone = (before - y / toGone).coerceIn(0f, 1f)
        return (before - gone) * toGone
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y >= 0) return Offset.Zero
        opening = false
        var used = moveSmall(available.y)
        if (small >= 1f) feel(large = false)
        // Content that fits needs no more room.
        if (scroll.canScrollForward) used += moveGone(available.y - used)
        return Offset(0f, used)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (available.y <= 0 || hide) return Offset.Zero
        val used = moveGone(available.y)
        if (!mayOpen || source != NestedScrollSource.UserInput) return Offset(0f, used)
        opening = true
        val pull = (available.y - used) * Resistance / toSmall
        // Beyond its size the title gets heavier and heavier.
        small = if (small > 0f) small - pull else max(small - pull * (1 + small / Beyond) / 2, -Beyond)
        if (small < OpensAt) feel(large = true)
        return available
    }
}
