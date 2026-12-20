package com.ce.kit.ui

import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import kotlinx.coroutines.currentCoroutineContext
import androidx.compose.ui.MotionDurationScale
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay

// Nothing in a Ce app appears or goes at once: these are the pieces for what is shown with an `if` or a `?.let`.
// All of them follow LocalMotion, so "remove animations" turns them into short fades.

/**
 * Pages of one place: null is the first one and any other slides in over it from the right, and away again on the way
 * back (as the screens of Celander). The page that leaves keeps its content while it goes.
 */
@Composable
fun <T : Any> CePages(page: T?, modifier: Modifier = Modifier, content: @Composable (T?) -> Unit) {
    val motion = LocalMotion.current
    // The Box takes [modifier]: an AnimatedContent with a minimum size centres what is smaller while it changes size.
    Box(modifier) { AnimatedContent(
        page,
        transitionSpec = {
            val size = SizeTransform(clip = false) { _, _ -> motion.standard() }
            when {
                motion.reduced -> fadeIn(motion.fade()) togetherWith fadeOut(motion.fade())
                // The page below stays where it is until the new one covers it.
                targetState != null -> (slideInHorizontally(motion.navigation()) { it } togetherWith ExitTransition.KeepUntilTransitionsFinished).apply { targetContentZIndex = 1f }
                else -> (EnterTransition.None togetherWith slideOutHorizontally(motion.navigation()) { it }).apply { targetContentZIndex = 0f }
            } using size
        },
        contentAlignment = Alignment.TopStart,
        label = "pages",
        // While it moves, a page is a picture that is drawn once: not all its glass and shadows again in every frame.
    ) { Box(Modifier.graphicsLayer {
        compositingStrategy = if (transition.currentState != transition.targetState) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }) { content(it) } } }
}

/**
 * A whole screen that opens over the one below when [value] is not null (a device, a routine): see [CePages].
 * It has a background of its own, so its glass does not blur what the screen below gave to blur: that would show the
 * hidden screen through the cards, and work it out again in every frame.
 */
@Composable
fun <T : Any> CeOverlay(value: T?, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) =
    CePages(value, modifier) {
        if (it == null) Spacer(Modifier.fillMaxSize())
        else CompositionLocalProvider(com.ce.kit.ui.glass.LocalHazeState provides null) { content(it) }
    }

/** One thing takes the place of another (a title, a state, the device of a panel): they cross-fade and the size follows. */
@Composable
fun <T> CeSwap(
    target: T,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    contentKey: (T) -> Any? = { it },
    content: @Composable (T) -> Unit,
) {
    val motion = LocalMotion.current
    Box(modifier, contentAlignment) { AnimatedContent(
        target,
        transitionSpec = { fadeIn(motion.fade(MotionTokens.MEDIUM)) togetherWith fadeOut(motion.fade()) using SizeTransform(clip = false) { _, _ -> motion.standard() } },
        contentAlignment = contentAlignment,
        contentKey = contentKey,
        label = "swap",
    ) { content(it) } }
}

/** A block that opens in place when [value] is not null and closes with the last value it had. */
@Composable
fun <T : Any> CeReveal(value: T?, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val motion = LocalMotion.current
    var last by remember { mutableStateOf(value) }
    if (value != null && value != last) last = value
    AnimatedVisibility(value != null, modifier, motion.expandIn(), motion.shrinkOut(), label = "reveal") { last?.let { content(it) } }
}

/** [CeReveal] for what only depends on a condition. */
@Composable
fun CeReveal(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val motion = LocalMotion.current
    AnimatedVisibility(visible, modifier, motion.expandIn(), motion.shrinkOut(), label = "reveal") { content() }
}

/** False while the dialog or sheet inside a [CeLeaving] is on its way out: [GlassDialog] and [GlassSheet] read it to leave. */
val LocalOverlayOpen = compositionLocalOf { true }

private class Layer<T>(val value: T) {
    var open by mutableStateOf(true)
}

/** Longer than any exit of a dialog or a sheet. */
private const val LEAVE_MILLIS = 600L

/**
 * Where a [GlassDialog] or [GlassSheet] that exists only while [value] is not null goes: it stays, with the value it had,
 * until it has left the screen. Without this it vanished at once, because the caller simply stopped drawing it.
 */
@Composable
fun <T : Any> CeLeaving(value: T?, content: @Composable (T) -> Unit) {
    val outer = LocalOverlayOpen.current
    val layers = remember { mutableStateListOf<Layer<T>>() }
    LaunchedEffect(value) {
        layers.forEach { it.open = false }
        if (value != null) layers += Layer(value)
        // Android's own animation speed (developer options) stretches the exits too.
        delay((LEAVE_MILLIS * (currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f)).toLong())
        layers.removeAll { !it.open }
    }
    layers.forEach { layer ->
        key(layer) { CompositionLocalProvider(LocalOverlayOpen provides (outer && layer.open)) { content(layer.value) } }
    }
}

/** The fill of something that is only sometimes painted (a chosen row, a lit card): null fades out from the colour it had. */
@Composable
fun animatedFill(color: Color?, spec: FiniteAnimationSpec<Color> = LocalMotion.current.standard()): Color {
    var last by remember { mutableStateOf(color ?: Color.Transparent) }
    if (color != null && color != last) last = color
    val shown by animateColorAsState(color ?: last.copy(alpha = 0f), spec, label = "fill")
    return shown
}

/** An item of a list or grid that fades in and out and slides to its new place when the others change (it needs a key). */
@Composable
fun LazyItemScope.CeItem(content: @Composable () -> Unit) {
    val motion = LocalMotion.current
    Box(Modifier.animateItem(motion.fade(MotionTokens.MEDIUM), motion.standard(), motion.fade())) { content() }
}

/** [CeItem] for a grid. */
@Composable
fun LazyGridItemScope.CeItem(content: @Composable () -> Unit) {
    val motion = LocalMotion.current
    Box(Modifier.animateItem(motion.fade(MotionTokens.MEDIUM), motion.standard(), motion.fade())) { content() }
}

/** [CeItem] for a staggered grid. */
@Composable
fun LazyStaggeredGridItemScope.CeItem(content: @Composable () -> Unit) {
    val motion = LocalMotion.current
    Box(Modifier.animateItem(motion.fade(MotionTokens.MEDIUM), motion.standard(), motion.fade())) { content() }
}
