package com.ce.kit.ui.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Text that lives in something of a fixed height (a header, a bar) grows with the phone's text size only up to [max] times: beyond that it would be cut. */
@Composable
fun LimitedText(max: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    if (density.fontScale <= max) content()
    else CompositionLocalProvider(LocalDensity provides Density(density.density, max), content = content)
}

/** The names under the icons of a bar. */
internal const val BarTextLimit = 1.2f
