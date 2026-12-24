package com.ce.kit.ui.settings

import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.hazeSource
import com.ce.kit.ui.glass.LocalHazeState
import com.ce.kit.ui.glass.GlassLayers
import com.ce.kit.ui.CeUnderHeader
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import com.ce.kit.ui.glass.LocalPlainBackdrop
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.ce.kit.R
import com.ce.kit.ui.Dockable
import com.ce.kit.ui.glass.GlassBackground
import com.ce.kit.ui.CeHeader
import com.ce.kit.ui.glass.GlassIconButton
import com.ce.kit.ui.glass.glassSpring
import com.ce.kit.ui.glass.softBounceSpring

/**
 * The frame of Settings, the same in every Ce app: glass background, a header with Back and the page title, and the
 * page, which scrolls under it in a column that [Dockable] can move left, centre or right on a wide screen. Going deeper
 * grows the new page in from a little smaller; going back does the opposite.
 *
 * The app keeps its own routes ([route], any type) and says how deep each one is ([depth]: 0 for the main page).
 * [onBack] is the pill's arrow and the system Back (the app decides: up one page, or leave Settings).
 * [background] false when the app already draws the glass background behind every screen (a shared backdrop): the
 * shell then adds none, so there is no seam between screens.
 * [modalOpen]: while a dialog is open, the page is hidden from accessibility services.
 * [overlay] draws on top of everything, outside the scroll: dialogs go there, because GlassDialog fills its container.
 */
@Composable
fun <R> SettingsShell(
    route: R,
    title: String,
    depth: (R) -> Int,
    onBack: () -> Unit,
    dock: Int,
    onDock: (Int) -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {},
    background: Boolean = true,
    modalOpen: Boolean = false,
    /** A line under the title (what these settings belong to, or an error for a moment). */
    subtitle: String? = null,
    subtitleColor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
    page: @Composable ColumnScope.(R) -> Unit,
) {
    BackHandler(onBack = onBack)
    val shared = LocalHazeState.current
    val haze = shared ?: rememberHazeState()
    val frame: @Composable BoxScope.() -> Unit = {
        CompositionLocalProvider(LocalPlainBackdrop provides true) { Dockable(dock, onDock) {
            // Whether the page has something under the header, which then blurs it.
            var scrolled by remember { mutableStateOf(false) }
            CeUnderHeader(
                scrolled,
                header = {
                    // No bar: the back button sits where every screen has its button, the title in the middle.
                    CeHeader(
                        start = { GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.settings_back), onBack) },
                        title = { com.ce.kit.ui.CeHeaderTitle(title, subtitle, subtitleColor, shrinkToFit = true) },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                },
                modifier = Modifier
                    .then(if (modalOpen) Modifier.clearAndSetSemantics { } else Modifier)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                hazeState = haze,
            ) { top ->
                AnimatedContent(
                    targetState = route,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        if (depth(targetState) >= depth(initialState)) {
                            (fadeIn(glassSpring()) + scaleIn(softBounceSpring(), initialScale = 0.94f)) togetherWith
                                (fadeOut(tween(120)) + scaleOut(glassSpring(), targetScale = 1.03f))
                        } else {
                            (fadeIn(glassSpring()) + scaleIn(softBounceSpring(), initialScale = 1.04f)) togetherWith
                                (fadeOut(tween(120)) + scaleOut(glassSpring(), targetScale = 0.94f))
                        }.using(SizeTransform(clip = false))
                    },
                    label = "settingsPage",
                ) { target ->
                    val scroll = rememberScrollState()
                    // Only the page that stays says it, not the one that is leaving.
                    if (target == route) LaunchedEffect(scroll) { snapshotFlow { scroll.canScrollBackward }.collect { scrolled = it } }
                    Column(
                        // The page goes on under the header and under the system bar at the bottom, as the lists do.
                        Modifier.fillMaxSize().imePadding().verticalScroll(scroll)
                            .padding(start = 12.dp, top = top + 8.dp, end = 12.dp, bottom = 24.dp)
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) { page(target) }
                }
            }
        } }
        overlay()
    }
    Box(Modifier.fillMaxSize()) {
        // Beside the page and not around it: what is blurred cannot hold the glass that blurs it.
        // On a shared background nobody gives to blur, the same one is painted again here (its part of the window, so there is
        // no seam): without it the header blurs onto a plain colour, and its edge shows.
        if (background || shared == null) GlassBackground(Modifier.hazeSource(haze, zIndex = GlassLayers.BACKGROUND), wholeWindow = !background) {}
        frame()
    }
}

/** A bundled raw text (the changelog, res/raw/changelog), read once. */
@Composable
fun rememberRawText(resId: Int): String {
    val context = LocalContext.current
    return remember(resId) { context.resources.openRawResource(resId).bufferedReader().use { it.readText() } }
}
