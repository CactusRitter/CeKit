package com.ce.kit.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ce.kit.ui.glass.onBackdrop
import com.ce.kit.ui.glass.LimitedText

/** Height of the top row of every Ce screen. */
val CeHeaderHeight = 56.dp

/**
 * The top row of a Ce screen, the same in every app: a button (or nothing) at each end and the [title] in the middle.
 * The title is centred on the whole screen whenever it fits; if it does not, it takes all the room between the two
 * ends and moves off centre only as far as it must. Ends never overlap the title.
 */
@Composable
fun CeHeader(
    start: @Composable () -> Unit,
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = CeHeaderHeight,
    end: @Composable () -> Unit = {},
) {
    Layout(
        content = {
            Box { start() }
            Box { title() }
            Box { end() }
        },
        modifier = modifier.fillMaxWidth().height(height),
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val leading = measurables[0].measure(loose)
        val trailing = measurables[2].measure(loose)
        val gap = 8.dp.roundToPx()
        val width = constraints.maxWidth
        val centred = width - 2 * (maxOf(leading.width, trailing.width) + gap)
        val free = width - leading.width - trailing.width - 2 * gap
        val heading = measurables[1].measure(loose.copy(maxWidth = free.coerceAtLeast(0)))
        val x = if (heading.width <= centred) (width - heading.width) / 2 else leading.width + gap + (free - heading.width) / 2
        val h = constraints.maxHeight
        layout(width, h) {
            leading.placeRelative(0, (h - leading.height) / 2)
            heading.placeRelative(x, (h - heading.height) / 2)
            trailing.placeRelative(width - trailing.width, (h - trailing.height) / 2)
        }
    }
}

/**
 * The usual title for [CeHeader]: big and bold, with an optional small [subtitle] under it (its colour is
 * [subtitleColor], the error colour for a failure). With [shrinkToFit] a title that is too long gets smaller (down to
 * 16 sp) before it is cut.
 */
@Composable
fun CeHeaderTitle(text: String, subtitle: String? = null, subtitleColor: Color = Color.Unspecified, shrinkToFit: Boolean = false) = LimitedText(if (subtitle == null) 1.7f else 1.15f) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // Another tab, folder or section: the old title gives way to the new one instead of jumping.
        CeSwap(text, contentAlignment = Alignment.Center) { text -> if (shrinkToFit) BasicText(
            text,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                color = onBackdrop(MaterialTheme.colorScheme.onSurface),
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = MaterialTheme.typography.headlineSmall.fontSize),
        ) else Text(
            text,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = onBackdrop(MaterialTheme.colorScheme.onSurface),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        ) }
        CeSwap(subtitle, contentAlignment = Alignment.Center) { subtitle -> if (subtitle != null) Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = if (subtitleColor == Color.Unspecified) onBackdrop(MaterialTheme.colorScheme.onSurfaceVariant) else subtitleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        ) }
    }
}
