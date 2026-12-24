package com.ce.kit.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ce.kit.R
import com.ce.kit.backup.AutoBackup
import com.ce.kit.backup.AutoBackupProblem
import com.ce.kit.backup.AutoBackupState
import com.ce.kit.ui.CeReveal
import com.ce.kit.ui.glass.GlassSwitch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The automatic copy in Settings → Backup: its switch and, while it is on, where the copies go, the last one, "Copy now"
 * and "Change folder". Switching it on opens the system's folder picker and makes the first copy at once.
 *
 * [scope]: the app's own, so a copy goes on if the screen is left. [note]: something the user must know about the file
 * (Cenotes: it carries the protected notes, not encrypted). [beforeOn]: asked before the folder (Cenotes: the phone's
 * lock); it calls `goOn` or nothing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoBackupCard(scope: CoroutineScope, note: String? = null, beforeOn: ((goOn: () -> Unit) -> Unit)? = null) {
    val context = LocalContext.current
    val state by AutoBackup.state.collectAsState()
    val colors = MaterialTheme.colorScheme
    var refused by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder ->
        if (folder != null) {
            refused = !AutoBackup.turnOn(folder)
            if (!refused) scope.launch { AutoBackup.run(force = true) }
        }
    }
    val choose = {
        try {
            picker.launch(null)
        } catch (_: ActivityNotFoundException) {
            refused = true
        }
    }
    val toggle = { on: Boolean ->
        refused = false
        if (!on) AutoBackup.turnOff() else beforeOn?.invoke(choose) ?: choose()
    }

    SettingsCard {
        Row(
            Modifier.fillMaxWidth().toggleable(value = state.on, role = Role.Switch, onValueChange = toggle),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.kit_auto_backup_title), style = MaterialTheme.typography.titleSmall)
                val body = if (!state.on) R.string.kit_auto_backup_off else if (state.onThisDevice) R.string.kit_auto_backup_on_device else R.string.kit_auto_backup_on_cloud
                Text(stringResource(body, AutoBackup.DAYS) + if (state.on && AutoBackup.months > 0) " " + stringResource(R.string.kit_auto_backup_months) else "", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            GlassSwitch(state.on, null)
        }
        CeReveal(refused) { Text(stringResource(R.string.kit_auto_backup_refused), style = MaterialTheme.typography.bodySmall, color = colors.error) }
        CeReveal(state.on) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val folder = state.folder?.let { listOf(placeName(context, it), state.folderName).filter(String::isNotBlank).distinct().joinToString(" · ") }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.kit_auto_backup_folder, folder.orEmpty()), style = MaterialTheme.typography.bodyMedium)
                    Text(lastCopy(context, state), style = MaterialTheme.typography.bodyMedium, color = colors.primary)
                }
                state.problem?.takeIf { !state.running }?.let {
                    Text(stringResource(if (it == AutoBackupProblem.NO_FOLDER) R.string.kit_auto_backup_no_folder_here else R.string.kit_auto_backup_failed), style = MaterialTheme.typography.bodySmall, color = colors.error)
                }
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(stringResource(R.string.kit_auto_backup_now), selected = false, enabled = !state.running) { scope.launch { AutoBackup.run(force = true) } }
                    ChoiceChip(stringResource(R.string.kit_auto_backup_change), selected = false, enabled = !state.running) { choose() }
                }
            }
        }
    }
}

@Composable
private fun lastCopy(context: Context, state: AutoBackupState): String {
    if (state.running) return stringResource(R.string.kit_auto_backup_running)
    if (state.lastAt == 0L) return stringResource(R.string.kit_auto_backup_none)
    val at = DateUtils.formatDateTime(context, state.lastAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH)
    val last = stringResource(R.string.kit_auto_backup_last, at) + if (state.lastWhat.isNotBlank()) " · " + state.lastWhat else ""
    return if (state.checkedAt > state.lastAt) last + ". " + stringResource(R.string.kit_auto_backup_unchanged) else last
}

/** "Drive", "OneDrive"… or this device, for the folder's place. */
@Composable
private fun placeName(context: Context, folder: Uri): String {
    if (com.ce.kit.backup.AutoBackupState(folder).onThisDevice) return stringResource(R.string.kit_auto_backup_this_device)
    return folder.authority?.let { context.packageManager.resolveContentProvider(it, 0) }?.applicationInfo?.loadLabel(context.packageManager)?.toString().orEmpty()
}
