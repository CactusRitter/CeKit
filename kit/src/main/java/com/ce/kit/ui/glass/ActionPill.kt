package com.ce.kit.ui.glass

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ce.kit.ui.CeRadius
import com.ce.kit.ui.theme.LocalSkin
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

/** Height of an [ActionPill]. */
val ActionPillHeight = 64.dp

/** On a wide screen the pill stays as wide as on a phone, in the middle: its actions are always as near one another. */
val ActionPillMaxWidth = 420.dp

/** Opacity under the glass of a pill that floats over text: what scrolls below never shows through it. */
const val PILL_FLOOR = 0.3f

/**
 * The bottom pill with the main actions of what is open (a message, a note, an event): icon and name of up to five
 * [PillAction]s, always in the same place and within reach of the thumb. The rest go in the menu at the top.
 */
@Composable
fun ActionPill(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalHazeState.current,
    content: @Composable RowScope.() -> Unit,
) = Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    GlassPill(Modifier.widthIn(max = ActionPillMaxWidth).fillMaxWidth(), height = ActionPillHeight, hazeState = hazeState, floor = PILL_FLOOR, content = content)
}

/**
 * One action of an [ActionPill]. [danger] draws it in the error colour, [selected] in the accent (a switch that is on),
 * [iconTint] colours only the icon. Not [enabled], it stays in its place, dimmed. [menu] is a menu that opens from it.
 */
@Composable
fun RowScope.PillAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    danger: Boolean = false,
    selected: Boolean = false,
    iconTint: Color? = null,
    enabled: Boolean = true,
    menu: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val tint = (if (danger) colors.error else if (selected) colors.primary else colors.onSurface).let { if (enabled) it else it.copy(alpha = 0.38f) }
    Box(Modifier.weight(1f)) {
        Column(
            Modifier
                .fillMaxWidth()
                .pressScale(0.9f)
                .clip(LocalSkin.current.shape(RoundedCornerShape(CeRadius.panel)))
                .clickable(enabled, role = Role.Button, onClick = onClick)
                .padding(vertical = 6.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, null, Modifier.size(24.dp), tint = iconTint ?: tint)
            LimitedText(BarTextLimit) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        menu()
    }
}

/*
 * How a card ends above an ActionPill. While there is more below, its content fades out above the pill; coming to the
 * end the fade shortens and the card's bottom edge rises with the last lines until it rests above the pill.
 * Everything follows the scroll position and is read while laying out or drawing, never recomposing.
 */

/** The strip of the card covered by the pill and the 8dp above it. */
val PillHiddenBottom = ActionPillHeight + 8.dp

/** The least a card is shortened: it ends behind the middle of the pill, so its corners never peek out around the pill's. */
val PillCardOverlap = ActionPillHeight / 2

/** Length of the fade above that strip while there is more below. */
val PillFadeBottom = 28.dp

/**
 * [trim]: how much shorter the card is at the bottom. [fade]: length of the fade. [lift]: how far the content is moved
 * up (only for content whose end room falls short). All in screen pixels.
 */
data class PageEnd(val trim: Float, val fade: Float, val lift: Float)

/** [inset]: the strip under the pill; [fade]: the full fade; [shortfall]: end room the content lacks; [least]: the smallest trim ([PillCardOverlap]). */
fun pageEnd(scroll: Float, max: Float, inset: Float, fade: Float, shortfall: Float = 0f, least: Float = 0f): PageEnd {
    val range = max.coerceAtLeast(0f)
    val left = (range - scroll).coerceAtLeast(0f)
    val missing = if (range > 0f) shortfall.coerceAtLeast(0f) else 0f
    // The lift grows over a stretch long enough for the content to keep following the finger smoothly.
    val lift = if (missing == 0f) 0f else {
        val stretch = maxOf(missing * 3, minOf(range, inset * 4))
        missing * (1f - left / stretch).coerceIn(0f, 1f)
    }
    val toGo = left + missing - lift
    return PageEnd((inset - toGo).coerceIn(least, inset), fade * (toGo / inset).coerceIn(0f, 1f), lift)
}

/** Makes a card's background or frame [trim] pixels shorter than the room it has. */
fun Modifier.trimBottom(trim: Density.() -> Float): Modifier = layout { measurable, constraints ->
    val height = (constraints.maxHeight - trim().roundToInt()).coerceAtLeast(0)
    val placed = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
    layout(placed.width, constraints.maxHeight) { placed.place(0, 0) }
}

/** [base] drawn [trim] pixels short of the bottom. */
private class Trimmed(val base: Shape, val trim: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        base.createOutline(Size(size.width, (size.height - trim).coerceAtLeast(0f)), layoutDirection, density)
}

/**
 * Clips the content of a card to its shortened [shape] and fades it out above the pill. [hidden]: how much of the bottom
 * the pill covers now (less while it comes and goes).
 */
fun Modifier.endingAbovePill(shape: Shape, end: Density.() -> PageEnd, hidden: Density.() -> Dp = { PillHiddenBottom }): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
    this.shape = Trimmed(shape, end().trim)
    clip = true
}.drawWithContent {
    drawContent()
    val covered = hidden().toPx()
    if (covered <= 0f) return@drawWithContent
    val h = size.height
    val hold = (covered / h).coerceIn(0f, 1f)
    val ramp = ((covered + end().fade) / h).coerceIn(hold, 1f)
    drawRect(
        Brush.verticalGradient(0f to Color.Black, 1f - ramp to Color.Black, 1f - hold to Color.Transparent, 1f to Color.Transparent),
        blendMode = BlendMode.DstIn,
    )
}
