package com.ce.kit.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.ce.kit.ui.glass.pressScale
import com.ce.kit.ui.glass.popIn
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ce.kit.ui.glass.GlassKind
import com.ce.kit.ui.glass.glass

/**
 * The side menu (☰) of every Ce app, to use as `drawerContent` of a ModalNavigationDrawer: a transparent full-height sheet
 * (a tap outside the panel calls [onDismiss]) holding one frosted-glass panel (the card fill with real blur, never an opaque
 * white sheet) that scrolls. Put the rows in [content].
 */
@Composable
fun GlassDrawerSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalDrawerSheet(
        modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        drawerContainerColor = Color.Transparent,
        windowInsets = WindowInsets(0),
    ) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(12.dp)
                .fillMaxWidth(0.82f)
                // Swallows taps on the panel so only the area around it closes the drawer.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .glass(RoundedCornerShape(CeRadius.card), GlassKind.Card, elevation = 12.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp, horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content,
        )
    }
}

/**
 * One row of the side menu: a glass pill (raised, with the icon in the accent colour, when it is the [selected] one)
 * with an icon, a one-line [text] and, if there is one, a [count] at the end. [iconTint] overrides the icon colour (a
 * label's colour, a calendar's); [trailing] adds something after the count. Pass [revealed] (true while the menu is
 * open) and a [delayMillis] to make the rows pop in one after another each time the menu opens.
 */
@Composable
fun DrawerRow(
    icon: ImageVector,
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color? = null,
    count: Int? = null,
    revealed: Boolean? = null,
    delayMillis: Int = 0,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .then(if (revealed != null) Modifier.popIn(revealed, delayMillis = delayMillis, initialScale = 0.8f) else Modifier)
            .pressScale(0.96f)
            .fillMaxWidth()
            .glass(RoundedCornerShape(50), if (selected) GlassKind.Pinned else GlassKind.Card)
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, tint = iconTint ?: if (selected) colors.primary else colors.onSurface)
        Text(
            text,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (count != null && count > 0) {
            Text(count.toString(), style = MaterialTheme.typography.labelLarge, color = colors.primary)
        }
        trailing?.invoke(this)
    }
}

/** The small Settings button in the top corner of the side menu: always reachable, without taking a row. */
@Composable
fun DrawerSettingsButton(label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Box(
            Modifier
                .pressScale(0.85f)
                .size(44.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Settings, label, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
