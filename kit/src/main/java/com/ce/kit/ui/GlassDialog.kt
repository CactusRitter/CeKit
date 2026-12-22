package com.ce.kit.ui

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.animation.core.MutableTransitionState
import androidx.activity.compose.BackHandler
import com.ce.kit.ui.glass.GlassKind
import com.ce.kit.ui.glass.glass
import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.ce.kit.R
import com.ce.kit.ui.theme.LocalSkin

/**
 * Confirmation in the middle of the screen, frosted like the sheets: shown inside a screen that
 * hosts glass, it blurs the content behind it. Back and a tap on the scrim cancel.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun GlassDialog(
    visible: Boolean,
    title: String,
    message: String,
    /** Null for a dialog where tapping one of its rows is the answer, or that only shows something: just [dismissLabel]. */
    confirmLabel: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    /** Turns the confirm button off (for a form that is not filled in yet). */
    confirmEnabled: Boolean = true,
    /** The button that closes it ("Cancel" when null). */
    dismissLabel: String? = null,
    /** Extra content under the message, such as text fields; the dialog then rises above the keyboard. */
    content: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val motion = LocalMotion.current
    val cancelLabel = dismissLabel ?: stringResource(R.string.action_cancel)
    // Inside a [CeLeaving] it also closes when the caller drops it. It starts hidden, so a dialog born visible comes in too.
    val open = visible && LocalOverlayOpen.current
    val shown = remember { MutableTransitionState(false) }
    shown.targetState = open
    // The words stay as they were while it leaves: the caller has often let go of the name in them by then.
    val words = remember { arrayOf(title, message, confirmLabel.orEmpty()) }
    if (open) { words[0] = title; words[1] = message; words[2] = confirmLabel.orEmpty() }
    // On its way out it answers no more taps: one confirmation, one action.
    val dismiss = { if (open) onDismiss() }
    val currentDismiss by androidx.compose.runtime.rememberUpdatedState(dismiss)
    BackHandler(enabled = open, onBack = onDismiss)
    // Only things to tap: the keyboard of what was being written goes away and leaves its room.
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { if (confirmLabel == null) keyboard?.hide() }
    AnimatedVisibility(shown, enter = fadeIn(motion.fade()), exit = fadeOut(motion.fade())) {
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.scrim.copy(alpha = SCRIM_ALPHA))
                .then(if (content != null) Modifier.imePadding() else Modifier)
                .pointerInput(Unit) { detectTapGestures { currentDismiss() } }
                .semantics {
                    contentDescription = cancelLabel
                    onClick { dismiss(); true }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .padding(24.dp)
                    .widthIn(max = MaxDialogWidth)
                    .fillMaxWidth()
                    .animateEnterExit(
                        enter = if (motion.reduced) fadeIn(motion.fade()) else fadeIn(motion.enter()) + scaleIn(motion.enter(), MotionTokens.ZOOM_IN_SCALE),
                        exit = if (motion.reduced) fadeOut(motion.fade()) else fadeOut(motion.exit()) + scaleOut(motion.exit(), DIALOG_EXIT_SCALE),
                    )
                    .blockTouchesBelow()
                    .semantics {
                        paneTitle = title
                        dialog()
                    }
                    .glass(RoundedCornerShape(CeRadius.card), GlassKind.Menu, elevation = 10.dp),
            ) {
                Column(Modifier.padding(start = 24.dp, end = 16.dp, top = 24.dp, bottom = 12.dp)) {
                    Text(words[0], style = MaterialTheme.typography.titleLarge, color = colors.onSurface, modifier = Modifier.padding(end = 8.dp))
                    if (words[1].isNotEmpty()) Text(
                        words[1],
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp, end = 8.dp),
                    )
                    if (content != null) Box(Modifier.padding(top = 12.dp, end = 8.dp)) { content() }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                    ) {
                        TextAction(cancelLabel, onClick = dismiss)
                        if (words[2].isNotEmpty()) TextAction(
                            words[2],
                            onClick = { if (confirmEnabled && open) onConfirm() },
                            color = if (!confirmEnabled) colors.onSurfaceVariant.copy(alpha = 0.5f) else if (destructive) colors.error else colors.primary,
                        )
                    }
                }
            }
        }
    }
}

/** One choice in a [GlassDialog]: icon, name and, if it needs it, a line that explains it. Tapping it is the answer. */
@Composable
fun GlassDialogRow(icon: ImageVector, label: String, onClick: () -> Unit, summary: String? = null, danger: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(LocalSkin.current.shape(RoundedCornerShape(CeRadius.panel)))
            // On its way out the dialog answers no more taps: two quick ones must not do the thing twice (send, snooze).
            .clickable(enabled = LocalOverlayOpen.current, role = Role.Button, onClick = onClick)
            .heightIn(min = CeSizes.touchTarget)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, null, tint = if (danger) colors.error else colors.primary)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = if (danger) colors.error else colors.onSurface)
            if (summary != null) Text(summary, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** For a dialog that has a window of its own (a calendar, a search with the keyboard): it darkens the screen as [GlassDialog] does. */
@Composable
internal fun DialogDim() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect { window?.setDimAmount(SCRIM_ALPHA) }
}

private val MaxDialogWidth = 420.dp
private const val DIALOG_EXIT_SCALE = 0.96f

/** How much the screen behind a dialog is darkened (the scheme's scrim is opaque black). */
private const val SCRIM_ALPHA = 0.4f
