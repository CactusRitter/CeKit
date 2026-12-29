package com.ce.kit.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.ce.kit.ui.glass.GlassButtonSize
import com.ce.kit.ui.glass.GlassIconButton
import com.ce.kit.ui.glass.GlassPill
import com.ce.kit.ui.glass.PillIcon
import com.ce.kit.ui.glass.onBackdrop
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay

/**
 * The header of a screen you go back from: the back button where every screen has its button, the title (and a small
 * [subtitle]) in the middle, and whatever the screen needs at the other end. No bar behind it.
 */
@Composable
fun CeBackHeader(
    onBack: (() -> Unit)?,
    backDescription: String,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleColor: Color = Color.Unspecified,
    titleModifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    end: @Composable () -> Unit = {},
) {
    CeHeader(
        start = { if (onBack != null) GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, backDescription, onBack, hazeState = hazeState) },
        title = { Box(titleModifier) { CeHeaderTitle(title, subtitle, subtitleColor, shrinkToFit = true) } },
        modifier = modifier,
        end = end,
    )
}

/** Searching, the same in every app: the header turns into the back button and a pill to type in. */
@Composable
fun CeSearchHeader(
    query: String,
    onQuery: (String) -> Unit,
    hint: String,
    backDescription: String,
    clearDescription: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
    hazeState: HazeState? = null,
) {
    val colors = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(150) // after the header has come in, so the keyboard does not fight the animation
        runCatching { focus.requestFocus() }
    }
    Row(
        modifier.fillMaxWidth().height(CeHeaderHeight),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, backDescription, onBack, hazeState = hazeState)
        GlassPill(Modifier.weight(1f), height = GlassButtonSize, hazeState = hazeState) {
            Box(Modifier.weight(1f).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1)
                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = hint },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                )
            }
            if (query.isNotEmpty()) PillIcon(Icons.Filled.Close, clearDescription, { onQuery("") })
        }
    }
}

/**
 * Choosing several, the same in every app: the header turns into the button that ends it, where every screen has its button,
 * how many there are, and a pill with what can be done with them. Only the number is shown (a word never fits); [spoken]
 * says it whole to TalkBack.
 */
@Composable
fun CeSelectionHeader(
    count: Int,
    spoken: String,
    closeDescription: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    actions: @Composable RowScope.() -> Unit,
) {
    Row(modifier.fillMaxWidth().height(CeHeaderHeight), verticalAlignment = Alignment.CenterVertically) {
        GlassIconButton(Icons.Filled.Close, closeDescription, onClose, hazeState = hazeState)
        Text(
            count.toString(),
            Modifier.weight(1f).padding(horizontal = 8.dp).semantics { contentDescription = spoken },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = onBackdrop(MaterialTheme.colorScheme.onSurface),
            maxLines = 1,
            softWrap = false,
        )
        GlassPill(hazeState = hazeState, content = actions)
    }
}

/**
 * For a row that scrolls sideways: the edge with more behind it fades out, so the last item does not look cut off.
 * Goes before `horizontalScroll`, or on a `LazyRow` with its state.
 */
fun Modifier.fadingSides(state: ScrollableState, width: Dp = 28.dp): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val w = width.toPx()
        if (state.canScrollForward) drawRect(
            Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - w, endX = size.width),
            blendMode = BlendMode.DstIn,
        )
        if (state.canScrollBackward) drawRect(
            Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = 0f, endX = w),
            blendMode = BlendMode.DstIn,
        )
    }

/**
 * A sideways scrolling row of things that cast a shadow (glass cards). [fadingSides] and the scroll cut at their own edge, and
 * the shadows with it: this one reaches [side] past each end (the margin of the page) and leaves room above and below, while
 * taking up the same space as before. In that extra room it lies over its neighbours, so nothing that is tapped goes right next to it.
 */
fun Modifier.sideScroll(state: ScrollState, side: Dp, above: Dp = 14.dp, below: Dp = 34.dp): Modifier = layout { measurable, constraints ->
    val (x, up, down) = Triple(side.roundToPx(), above.roundToPx(), below.roundToPx())
    val row = measurable.measure(constraints.offset(horizontal = 2 * x, vertical = up + down))
    layout((row.width - 2 * x).coerceAtLeast(0), (row.height - up - down).coerceAtLeast(0)) { row.place(-x, -up) }
}.fadingSides(state).horizontalScroll(state).padding(start = side, end = side, top = above, bottom = below)
