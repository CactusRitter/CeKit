package com.ce.kit.ui.glass

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ce.kit.ui.LocalMotion
import com.ce.kit.ui.blockTouchesBelow
import com.ce.kit.ui.rememberHaptics
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

/**
 * What a segment of a [SlidingPill] is told, to draw itself.
 *
 * @property selected it is the segment the highlight sits on (during a slide: the one that was selected when the slide began, so the segments keep their places under the finger).
 * @property hovered the finger is over it during a slide.
 * @property dragging a slide is going on.
 * @property context the value given to the pill, frozen as it was when the slide began.
 */
class SegmentState<C>(val selected: Boolean, val hovered: Boolean, val dragging: Boolean, val context: C)

/**
 * A floating glass pill of segments with ONE highlight behind the selected one. The highlight glides to a newly chosen
 * segment (spring), and a finger sliding along the pill drags it: it follows the finger, ticks at every segment it
 * passes and chooses that view right away; lifting the finger lets it settle. The segments are measured, so they may be
 * of different widths (a selected one wider, with a chevron): while the finger is down they keep their places, so
 * nothing shifts under it. A slide only starts on the segments; [trailing] (a filter, a button) is outside the slide.
 * The same pill in every Ce app (Cenotes' layout pill, Celander's view pill).
 *
 * [segment] draws one segment; it must put the given [Modifier] on its root (the pill measures it with it) and call
 * [onSelect] itself when tapped.
 */
@Composable
fun <T, C> SlidingPill(
    items: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    context: C,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalHazeState.current,
    height: Dp = 56.dp,
    /** Height of the highlight. */
    highlightHeight: Dp = 48.dp,
    /** Space at both ends of the row of segments. */
    contentPadding: Dp = 4.dp,
    /** A hairline before this item (the tasks apart from the views). */
    separatorBefore: (T) -> Boolean = { false },
    /** After the segments, inside the pill, outside the slide. */
    trailing: @Composable RowScope.() -> Unit = {},
    segment: @Composable (item: T, state: SegmentState<C>, modifier: Modifier) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier, contentAlignment = Alignment.Center) {
        val motion = LocalMotion.current
        val haptics = rememberHaptics()
        val scope = rememberCoroutineScope()
        val currentOnSelect by rememberUpdatedState(onSelect)
        val currentSelected by rememberUpdatedState(selected)
        val currentContext by rememberUpdatedState(context)
        // During a slide: what was selected (and the context) when it began.
        var anchor by remember { mutableStateOf<Held<T, C>?>(null) }
        val shown = anchor?.item ?: selected
        val shownContext = anchor?.context ?: context
        // Segment bounds on screen and the left edge of the box that draws the highlight; their difference stays put
        // while the pill itself moves (it is centered and changes width).
        val onScreen = remember { mutableStateMapOf<T, Bounds>() }
        var originX by remember { mutableFloatStateOf(0f) }
        fun bounds(item: T) = onScreen[item]?.shiftedBy(-originX)
        val center = remember { Animatable(0f) }
        val width = remember { Animatable(0f) }
        var placed by remember { mutableStateOf(false) }
        var hovered by remember { mutableStateOf<T?>(null) }

        // At rest the highlight sits behind the selected segment and follows it when that changes.
        val active = bounds(shown)
        LaunchedEffect(active, hovered) {
            if (active == null || hovered != null) return@LaunchedEffect
            if (!placed) {
                center.snapTo(active.center)
                width.snapTo(active.width)
                placed = true
            } else {
                launch { center.animateTo(active.center, motion.standard()) }
                width.animateTo(active.width, motion.standard())
            }
        }

        // blockTouchesBelow consumes presses on their way out of the pill, so the slide also takes a down that is
        // already consumed.
        Box(
            Modifier
                .glass(CircleShape, GlassKind.Chrome, elevation = 10.dp, hazeState = hazeState)
                .pointerInput(items) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val first = items.firstOrNull()?.let(::bounds) ?: return@awaitEachGesture
                        val last = items.lastOrNull()?.let(::bounds) ?: return@awaitEachGesture
                        // Only a slide that starts on the segments, not on what comes after them.
                        if (down.position.x !in first.left..last.right) return@awaitEachGesture
                        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
                        anchor = Held(currentSelected, currentContext)
                        fun follow(x: Float) {
                            val clamped = x.coerceIn(first.left, last.right)
                            val under = items.minByOrNull { d -> bounds(d)?.distanceTo(clamped) ?: Float.MAX_VALUE } ?: return
                            if (under != hovered) {
                                if (hovered != null) haptics.tick()
                                hovered = under
                                if (under != currentSelected) currentOnSelect(under)
                                bounds(under)?.let { scope.launch { width.animateTo(it.width, motion.standard()) } }
                            }
                            scope.launch { center.snapTo(clamped) }
                        }
                        follow(drag.position.x)
                        // Our own loop instead of horizontalDrag: that one drops the position that comes in the same event as the lift
                        // (after a slow frame, a whole run of moves arrives together with the up), and the pill would stay one segment short.
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == drag.id } ?: break
                            follow(change.position.x)
                            change.consume()
                            if (!change.pressed) break
                        }
                        hovered = null
                        anchor = null
                    }
                }
                .blockTouchesBelow(),
        ) {
            Box(
                Modifier
                    .onGloballyPositioned { originX = it.positionInRoot().x }
                    .drawBehind {
                        if (!placed) return@drawBehind
                        val h = highlightHeight.toPx()
                        drawRoundRect(
                            color = colors.primaryContainer,
                            topLeft = Offset(center.value - width.value / 2, (size.height - h) / 2),
                            size = Size(width.value, h),
                            cornerRadius = CornerRadius(h / 2),
                        )
                    },
            ) {
                Row(
                    Modifier
                        .height(height)
                        .padding(horizontal = contentPadding)
                        .animateContentSize(motion.standard()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEach { item ->
                        if (separatorBefore(item)) {
                            Box(
                                Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(width = 1.dp, height = 24.dp)
                                    .background(colors.outline),
                            )
                        }
                        val track = Modifier.onGloballyPositioned { onScreen[item] = Bounds.of(it) }
                        segment(item, SegmentState(item == shown, item == hovered, anchor != null, shownContext), track)
                    }
                    trailing()
                }
            }
        }
    }
}

/** The same without a context value. */
@Composable
fun <T> SlidingPill(
    items: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalHazeState.current,
    height: Dp = 56.dp,
    highlightHeight: Dp = 48.dp,
    contentPadding: Dp = 4.dp,
    separatorBefore: (T) -> Boolean = { false },
    trailing: @Composable RowScope.() -> Unit = {},
    segment: @Composable (item: T, state: SegmentState<Unit>, modifier: Modifier) -> Unit,
) = SlidingPill(items, selected, onSelect, Unit, modifier, hazeState, height, highlightHeight, contentPadding, separatorBefore, trailing, segment)

private class Held<T, C>(val item: T, val context: C)

/** Where a segment sits along the pill, in px of the box that draws the highlight. */
private data class Bounds(val left: Float, val right: Float) {
    val center get() = (left + right) / 2
    val width get() = right - left

    fun distanceTo(x: Float): Float = when {
        x < left -> left - x
        x > right -> x - right
        else -> 0f
    }

    fun shiftedBy(dx: Float) = Bounds(left + dx, right + dx)

    companion object {
        fun of(segment: LayoutCoordinates): Bounds {
            val left = segment.positionInRoot().x
            return Bounds(left, left + segment.size.width)
        }
    }
}
