package com.ce.kit.ui

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ce.kit.ui.glass.GlassBackground
import com.ce.kit.ui.glass.GlassLayers
import com.ce.kit.ui.glass.LocalHazeState
import com.ce.kit.ui.glass.TopScrim
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * A screen whose [header] ([CeHeader]) stays in place while the rest scrolls under it, blurred ([TopScrim]) instead of cut
 * in a straight line. [content] fills the whole screen and gets the space it has to leave free on top (the status bar and
 * the header), which goes INSIDE its scroll: the contentPadding of a list, or a padding after verticalScroll. [scrolled]
 * says whether something is already under the header (canScrollBackward of its state).
 *
 * [hazeState] is what the glass of this screen blurs; with [background] the screen also draws the app's background, so
 * that both are blurred together.
 */
@Composable
fun CeUnderHeader(
    scrolled: Boolean,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalHazeState.current,
    background: Boolean = false,
    content: @Composable (top: Dp) -> Unit,
) {
    val haze = hazeState ?: rememberHazeState()
    val bar = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
    val top = bar.asPaddingValues().calculateTopPadding() + CeHeaderHeight
    Box(modifier.fillMaxSize()) {
        if (background) GlassBackground(Modifier.hazeSource(haze, zIndex = GlassLayers.BACKGROUND)) {}
        Box(Modifier.fillMaxSize().hazeSource(haze, zIndex = GlassLayers.CONTENT)) { content(top) }
        TopScrim(top + 26.dp, hazeState = haze, visible = scrolled, fade = 80.dp)
        CompositionLocalProvider(LocalHazeState provides haze) { Box(Modifier.windowInsetsPadding(bar)) { header() } }
    }
}

/**
 * For a list that ends under something that stays (chips, a title) and not under the header: what goes up fades out along
 * the first [height] instead of being cut in a straight line. Like [fadingSides], for the top.
 */
fun Modifier.fadingTop(state: ScrollableState, height: Dp = 20.dp): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (state.canScrollBackward) drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = height.toPx()), blendMode = BlendMode.DstIn)
    }
