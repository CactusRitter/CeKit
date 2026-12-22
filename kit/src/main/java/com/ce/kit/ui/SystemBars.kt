package com.ce.kit.ui

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalConfiguration
import com.ce.kit.ui.theme.CeAppearance
import com.ce.kit.ui.theme.isDarkNow

/**
 * The app draws behind the clock and the navigation bar, with nothing over its background, and their icons follow the look
 * chosen in Settings (not the phone's light or dark mode). Call it once, first thing in `setContent`; the activity must not
 * call `enableEdgeToEdge` by itself: the library keeps the style of its first call and puts it back whenever the screen
 * changes (a turn, another window size), and the default one darkens a strip along the bottom.
 */
@Composable
fun CeSystemBars(settings: CeAppearance) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    val dark = settings.skin.darkBars(settings.isDarkNow())
    // Also after every change of the screen: by then the library has put its first style back.
    DisposableEffect(activity, dark, LocalConfiguration.current) {
        val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose {}
    }
}
