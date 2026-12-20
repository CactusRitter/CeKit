package com.ce.kit.ui

import com.ce.kit.ui.glass.LocalListOnRight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ce.kit.ui.glass.GlassKind
import com.ce.kit.ui.glass.glass
import kotlinx.coroutines.delay

/** What a [GlassSnackbarHost] shows. A new [id] is a new message. */
data class GlassSnack(
    val id: Long,
    val text: String,
    val actionLabel: String? = null,
    val durationMillis: Long = if (actionLabel != null) ACTION_DURATION else INFO_DURATION,
) {
    companion object {
        const val INFO_DURATION = 4_000L

        /** Messages with "Undo" stay longer so the action can still be reached comfortably. */
        const val ACTION_DURATION = 8_000L
    }
}

/**
 * The floating glass snackbar of every Ce app, with an optional action (usually "Undo"). The app owns the message
 * (it knows its own ids, queue and undo): it gives the current one, or null, and hears [onAction] and [onTimeout].
 * It is only as wide as its words, and one without an action lets taps through: it never keeps anyone waiting.
 */
@Composable
fun GlassSnackbarHost(
    message: GlassSnack?,
    onAction: (GlassSnack) -> Unit,
    onTimeout: (GlassSnack) -> Unit,
    modifier: Modifier = Modifier,
    /** Width of the floating buttons beside it (see floatingCorner): the message stays clear of them. */
    clearCorner: Dp = 0.dp,
) {
    val motion = LocalMotion.current
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(message?.id) {
        val current = message ?: return@LaunchedEffect
        // Screen reader users get the longer timeout the system recommends.
        val timeout = accessibility?.calculateRecommendedTimeoutMillis(
            current.durationMillis,
            containsIcons = false,
            containsText = true,
            containsControls = current.actionLabel != null,
        ) ?: current.durationMillis
        delay(timeout)
        onTimeout(current)
    }
    // Keep the last message visible during the exit animation.
    val last = remember { mutableStateOf(message) }
    if (message != null) last.value = message
    val shown = last.value
    val buttonsAtStart = LocalListOnRight.current
    AnimatedVisibility(
        visible = message != null,
        // Centred in the whole width, and moved aside only as much as the buttons need.
        modifier = modifier.fillMaxWidth().layout { measurable, constraints ->
            val clear = clearCorner.roundToPx()
            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = (constraints.maxWidth - clear).coerceAtLeast(0)))
            val middle = (constraints.maxWidth - placeable.width) / 2
            val x = if (buttonsAtStart) maxOf(middle, clear) else minOf(middle, constraints.maxWidth - clear - placeable.width)
            layout(constraints.maxWidth, placeable.height) { placeable.place(x, 0) }
        },
        enter = if (motion.reduced) fadeIn(motion.fade()) else fadeIn(motion.fade()) + slideInVertically(motion.standard()) { it / 2 },
        exit = if (motion.reduced) fadeOut(motion.fade()) else fadeOut(motion.fade()) + slideOutVertically(motion.standard()) { it / 2 },
    ) {
        val msg = shown ?: return@AnimatedVisibility
        Box(
            Modifier
                .widthIn(max = 560.dp)
                .then(if (msg.actionLabel != null) Modifier.blockTouchesBelow() else Modifier)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .glass(RoundedCornerShape(CeRadius.tile), GlassKind.Menu, elevation = 10.dp),
        ) {
            Row(
                Modifier.heightIn(min = 40.dp).padding(start = 16.dp, end = if (msg.actionLabel != null) 4.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    msg.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false).padding(vertical = 8.dp),
                )
                msg.actionLabel?.let { label -> TextAction(label, onClick = { onAction(msg) }) }
            }
        }
    }
}

/** Friendly empty state with concrete actions instead of a lone icon. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    primaryAction: Pair<String, () -> Unit>? = null,
    secondaryAction: Pair<String, () -> Unit>? = null,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(56.dp).background(colors.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = colors.primary, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        if (primaryAction != null || secondaryAction != null) {
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                primaryAction?.let { (label, action) -> AccentButton(label, action) }
                secondaryAction?.let { (label, action) -> SoftButton(label, action) }
            }
        }
    }
}

/** Short error message with a retry action. */
@Composable
fun ErrorState(message: String, retryLabel: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        SoftButton(retryLabel, onRetry)
    }
}

/**
 * Replaces Toasts: any code under [SnackHost] calls `LocalSnack.current.show(text)` and the message appears as a glass
 * snackbar (same look and timing as everywhere else in Ce).
 */
@Stable
class SnackController {
    var current by mutableStateOf<GlassSnack?>(null)
        private set
    private var counter = SNACK_ID_BASE

    fun show(text: String, durationMillis: Long = GlassSnack.INFO_DURATION) {
        current = GlassSnack(++counter, text, null, durationMillis)
    }

    /** Shows a string resource (the usual replacement for `Toast.makeText(context, @StringRes, ...)`). */
    fun show(context: android.content.Context, @androidx.annotation.StringRes textRes: Int) = show(context.getString(textRes))

    fun dismiss(snack: GlassSnack) {
        if (current?.id == snack.id) current = null
    }

    private companion object {
        // Far from the ids apps use for their own undo messages.
        const val SNACK_ID_BASE = 1L shl 48
    }
}

val LocalSnack = staticCompositionLocalOf { SnackController() }

/** Provides a [SnackController] to [content] and draws its snackbar on top, at the bottom of the screen. */
@Composable
fun SnackHost(modifier: Modifier = Modifier, bottomPadding: Dp = 96.dp, clearCorner: Dp = 0.dp, content: @Composable () -> Unit) {
    val controller = remember { SnackController() }
    CompositionLocalProvider(LocalSnack provides controller) {
        Box(modifier) {
            content()
            GlassSnackbarHost(
                message = controller.current,
                onAction = controller::dismiss,
                onTimeout = controller::dismiss,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(start = 16.dp, end = 16.dp, bottom = bottomPadding),
                clearCorner = clearCorner,
            )
        }
    }
}

