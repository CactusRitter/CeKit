package com.ce.kit.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ce.kit.ui.glass.GlassKind
import com.ce.kit.ui.glass.bounceSpring
import com.ce.kit.ui.glass.glass
import kotlinx.coroutines.launch

/**
 * Settings on a wide screen, the same in every Ce app: a column that sits on the left, in the centre or on the right
 * ([dock] -1, 0, 1), and stays where it was left (each app saves [dock]). Dragging in the empty space beside it (never
 * inside the cards) moves it one step that way: from the centre to a side, and from a side back to the centre. It
 * follows the finger and settles with a spring. Faint arrows, drawn with the design's own surface, show where it can
 * go. Narrower windows (phones) just centre it.
 */
@Composable
fun Dockable(dock: Int, onDock: (Int) -> Unit, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val column = minOf(maxWidth, CeSizes.maxContentWidth)
        val free = maxWidth - column
        if (maxWidth < WindowTokens.expandedWidth || free < 120.dp) {
            Centered(content = content)
            return@BoxWithConstraints
        }
        val density = LocalDensity.current
        val freePx = with(density) { free.toPx() }
        val columnPx = with(density) { column.toPx() }
        fun restX(d: Int) = freePx * (d + 1) / 2f
        val x = remember { Animatable(restX(dock)) }
        var pulled by remember { mutableFloatStateOf(0f) }
        val scope = rememberCoroutineScope()
        LaunchedEffect(dock, freePx) { x.animateTo(restX(dock), bounceSpring()) }
        // The empty space: the column lies on top of it, so a drag that starts on a card never reaches it.
        Box(
            Modifier.fillMaxSize().pointerInput(dock, freePx) {
                val step = 56.dp.toPx()
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val next = when {
                            pulled > step -> (dock + 1).coerceAtMost(1)
                            pulled < -step -> (dock - 1).coerceAtLeast(-1)
                            else -> dock
                        }
                        pulled = 0f
                        if (next != dock) onDock(next) else scope.launch { x.animateTo(restX(dock), bounceSpring()) }
                    },
                    onDragCancel = {
                        pulled = 0f
                        scope.launch { x.animateTo(restX(dock), bounceSpring()) }
                    },
                ) { change, amount ->
                    change.consume()
                    pulled += amount
                    // The column follows the finger a little more slowly than it moves: it feels held by a spring.
                    scope.launch { x.snapTo((restX(dock) + pulled * 0.6f).coerceIn(0f, freePx)) }
                }
            },
        )
        val gap = with(density) { 14.dp.toPx() }
        val arrowWidth = with(density) { ARROW_WIDTH.toPx() }
        // While pulling, the arrow on the side being pulled to grows a little.
        val grow = (kotlin.math.abs(pulled) / with(density) { 300.dp.toPx() }).coerceAtMost(0.35f)
        // An arrow on each side the column can still move to, pointing that way.
        if (dock > -1) MoveArrow(x.value - gap - arrowWidth, pointsRight = false, scale = 1f + if (pulled < 0f) grow else 0f)
        if (dock < 1) MoveArrow(x.value + columnPx + gap, pointsRight = true, scale = 1f + if (pulled > 0f) grow else 0f)
        Box(Modifier.absoluteOffset { IntOffset(x.value.roundToIntSafe(), 0) }.width(column).fillMaxHeight()) { content() }
    }
}

/** Size of the arrows beside Settings: an equilateral triangle (width = height × √3 / 2). */
private val ARROW_HEIGHT = 30.dp
private val ARROW_WIDTH = 26.dp

@Composable
private fun BoxScope.MoveArrow(left: Float, pointsRight: Boolean, scale: Float) {
    Box(
        Modifier
            .align(AbsoluteAlignment.CenterLeft)
            .absoluteOffset { IntOffset(left.roundToIntSafe(), 0) }
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .size(width = ARROW_WIDTH, height = ARROW_HEIGHT)
            .glass(ChevronShape(pointsRight), GlassKind.Chrome),
    )
}

/** A chevron (› or ‹): the two sides of an equilateral triangle that meet at its tip, about a third as thick as wide. */
private class ChevronShape(private val pointsRight: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val t = w * 0.36f
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(t, 0f)
            lineTo(w, h / 2f)
            lineTo(t, h)
            lineTo(0f, h)
            lineTo(w - t, h / 2f)
            close()
            if (!pointsRight) transform(Matrix().apply { scale(-1f, 1f); translate(-w, 0f) })
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?) = other is ChevronShape && other.pointsRight == pointsRight
    override fun hashCode() = pointsRight.hashCode()
}

private fun Float.roundToIntSafe(): Int = if (isNaN()) 0 else kotlin.math.round(this).toInt()
