package com.ce.kit.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/**
 * [content] centred and no wider than [maxWidth]: on a phone it simply fills the screen, on a tablet or an open
 * foldable a single screen stays in the middle instead of stretching (as Cemail and Cenotes do). The background
 * goes outside, so it still covers the whole window.
 */
@Composable
fun Centered(modifier: Modifier = Modifier, maxWidth: Dp = CeSizes.maxContentWidth, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.fillMaxHeight().widthIn(max = maxWidth).fillMaxWidth()) { content() }
    }
}

/**
 * The same as [Centered] for one element: fills the screen on a phone; on a wider window it keeps to [maxWidth] in the
 * middle. Use it in place of `fillMaxSize()` on a screen's main column.
 */
fun Modifier.centeredContent(maxWidth: Dp = CeSizes.maxContentWidth): Modifier =
    fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = maxWidth).fillMaxWidth()
