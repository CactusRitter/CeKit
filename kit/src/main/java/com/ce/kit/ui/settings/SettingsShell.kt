package com.ce.kit.ui.settings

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
 * The frame of Settings, the same in every Ce app: glass background, a pill with Back and the page title, and the
 * page below it, scrolling in a column that [Dockable] can move left, centre or right on a wide screen. Going deeper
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
    val frame: @Composable BoxScope.() -> Unit = {
        CompositionLocalProvider(LocalPlainBackdrop provides true) { Dockable(dock, onDock) {
            Column(
                Modifier.fillMaxSize()
                    .then(if (modalOpen) Modifier.clearAndSetSemantics { } else Modifier)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            ) {
                // No bar: the back button sits where every screen has its button, the title in the middle.
                CeHeader(
                    start = { GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.settings_back), onBack) },
                    title = { com.ce.kit.ui.CeHeaderTitle(title, subtitle, subtitleColor, shrinkToFit = true) },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                AnimatedContent(
                    targetState = route,
                    modifier = Modifier.weight(1f),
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
                    Column(
                        // The page goes on under the system bar at the bottom, as the lists do, and ends above it.
                        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                            // The space under the header scrolls too: without it the shadow of a first card is cut straight.
                            .padding(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 24.dp)
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) { page(target) }
                }
            }
        } }
        overlay()
    }
    if (background) GlassBackground(content = frame) else Box(Modifier.fillMaxSize(), content = frame)
}

/** A bundled raw text (the changelog, res/raw/changelog), read once. */
@Composable
fun rememberRawText(resId: Int): String {
    val context = LocalContext.current
    return remember(resId) { context.resources.openRawResource(resId).bufferedReader().use { it.readText() } }
}
