package com.ce.kit.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ce.kit.ui.glass.LocalListOnRight
import com.ce.kit.ui.glass.glassSpring
import com.ce.kit.ui.glass.onBackdrop
import com.ce.kit.ui.glass.softBounceSpring

/**
 * Tablets and open foldables ([WindowTokens.expandedWidth] and up): the list on the start side (the end side when
 * [LocalListOnRight] says so) and the open item beside it. The list takes about a third of the width (360 to 480 dp);
 * with nothing open, the other side shows [emptyIcon] and [emptyText]. [openKey] is the open item (null = none); a new
 * key comes in with its own animation, and [contentKey] tells two keys apart when they are not simply equal.
 */
@Composable
fun <K : Any> TwoPane(
    list: @Composable () -> Unit,
    openKey: K?,
    emptyIcon: ImageVector,
    emptyText: String,
    contentKey: (K?) -> Any? = { it },
    pane: @Composable (K) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val listWidth = (maxWidth * 0.36f).coerceIn(360.dp, 480.dp)
        val listOnRight = LocalListOnRight.current
        Row(Modifier.fillMaxSize()) {
            if (!listOnRight) Box(Modifier.width(listWidth).fillMaxHeight()) { list() }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                AnimatedContent(
                    targetState = openKey,
                    contentKey = contentKey,
                    transitionSpec = {
                        (fadeIn(glassSpring()) + scaleIn(softBounceSpring(), initialScale = 0.96f)) togetherWith fadeOut(glassSpring())
                    },
                    label = "twoPaneDetail",
                ) { key ->
                    if (key != null) {
                        pane(key)
                    } else {
                        PaneHint(emptyIcon, emptyText)
                    }
                }
            }
            if (listOnRight) Box(Modifier.width(listWidth).fillMaxHeight()) { list() }
        }
    }
}

/** What an empty pane says in its middle: an icon and what to do to fill it. */
@Composable
fun PaneHint(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, Modifier.size(48.dp), tint = onBackdrop(MaterialTheme.colorScheme.onSurfaceVariant))
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = onBackdrop(MaterialTheme.colorScheme.onSurfaceVariant),
            )
        }
    }
}
