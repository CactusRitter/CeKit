package com.ce.kit.ui.settings

import android.content.res.Resources
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ce.kit.backup.NotABackupException
import com.ce.kit.backup.TooNewException
import com.ce.kit.ui.GlassDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * One thing a backup can carry ("Notes", "Settings"…), with its check box. A [parent] makes it a sub-option of another
 * section (images under notes): it shows only in the create dialog, indented, while the parent is checked.
 * [restoreDefault] says whether it starts checked in the restore dialog, given the sections the file carries.
 */
class BackupSection(
    val id: String,
    @StringRes val label: Int,
    val parent: String? = null,
    val restoreDefault: (present: Set<String>) -> Boolean = { true },
)

/** The strings the common backup page needs; each app keeps its own text in its `values` folders. */
class BackupTexts(
    @StringRes val title: Int,
    @StringRes val summary: Int,
    @StringRes val create: Int,
    @StringRes val import: Int,
    @StringRes val working: Int,
    @StringRes val createTitle: Int,
    @StringRes val createConfirm: Int,
    @StringRes val restoreTitle: Int,
    @StringRes val restoreConfirm: Int,
    /** "This is not a backup of <app>". */
    @StringRes val notThisApp: Int,
    @StringRes val tooNew: Int,
    /** "The copy failed: %1$s". */
    @StringRes val failed: Int,
    /** Only when the app has no [BackupSection]s: the question of the restore dialog (nothing to choose, just confirm). */
    @StringRes val restoreBody: Int = 0,
)

/** What an app does with its own backup file; the common controller only asks and shows the text it returns. */
interface BackupOps {
    /** The ids of the sections the file carries. Throws [NotABackupException] / [TooNewException] if it is not for this app. */
    suspend fun inspect(uri: Uri): Set<String>
    /** Writes the backup with the [chosen] sections; returns the text to show. */
    suspend fun export(uri: Uri, chosen: Set<String>): String
    /** Restores the [chosen] sections; returns the text to show. */
    suspend fun import(uri: Uri, chosen: Set<String>): String
    /** Suggested name of the file; [date] is `yyyy-MM-dd`. */
    fun fileName(chosen: Set<String>, date: String): String
}

/**
 * What the backup page and its dialogs share. It lives in the settings screen, not in the page, because [GlassDialog]
 * draws inside its parent and so has to sit at the root of the screen ([BackupDialogs] goes in the overlay).
 */
@Stable
class BackupController(
    private val ops: BackupOps,
    val sections: List<BackupSection>,
    val texts: BackupTexts,
    private val scope: CoroutineScope,
    private val resources: Resources,
) {
    /** The "what to back up" dialog is open. */
    var creating by mutableStateOf(false)
    /** The "what to restore" dialog is open; [present] stays set while it fades out. */
    var restoring by mutableStateOf(false)
    var present by mutableStateOf<Set<String>>(emptySet())
    private var pendingUri: Uri? = null
    /** The check boxes of whichever dialog is open. */
    var selected by mutableStateOf<Set<String>>(emptySet())
    var working by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
    // What the user chose in the create dialog, kept while the file picker is open.
    private var chosen: Set<String> = emptySet()
    /** Set by the page, which owns the file picker. */
    var launchCreate: ((fileName: String) -> Unit)? = null
    /** Asked before a file is made with the chosen sections (Cenotes: the phone's lock, for the protected notes); it calls `goOn` or nothing. */
    var beforeCreate: ((chosen: Set<String>, goOn: () -> Unit) -> Unit)? = null

    val modalOpen get() = creating || restoring

    /** What must survive the activity being recreated (a screen turn): the open dialogs, their check boxes, the file picked and the text shown. */
    internal fun snapshot(): ArrayList<Any?> = arrayListOf(
        creating, restoring, ArrayList(present), ArrayList(selected), message, pendingUri?.toString(), ArrayList(chosen),
    )

    @Suppress("UNCHECKED_CAST")
    internal fun load(saved: List<Any?>) {
        creating = saved[0] as Boolean
        restoring = saved[1] as Boolean
        present = (saved[2] as List<String>).toSet()
        selected = (saved[3] as List<String>).toSet()
        message = saved[4] as String?
        pendingUri = (saved[5] as String?)?.let(Uri::parse)
        chosen = (saved[6] as List<String>).toSet()
    }

    /** Runs [block] with the working flag, turning its errors into the text to show. */
    fun run(block: suspend () -> String) {
        working = true
        message = null
        scope.launch(Dispatchers.Main) {
            message = try {
                block()
            } catch (e: NotABackupException) {
                resources.getString(texts.notThisApp)
            } catch (e: TooNewException) {
                resources.getString(texts.tooNew)
            } catch (e: Exception) {
                resources.getString(texts.failed, e.localizedMessage ?: e.javaClass.simpleName)
            }
            working = false
        }
    }

    fun toggle(id: String, on: Boolean) {
        selected = if (on) selected + id else selected - id
    }

    fun openCreate() {
        // No sections: nothing to choose, straight to the file picker.
        if (sections.isEmpty()) { chosen = emptySet(); launchCreate?.invoke(ops.fileName(chosen, today())); return }
        selected = sections.map { it.id }.toSet()
        creating = true
    }

    private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())

    fun confirmCreate() {
        creating = false
        // A sub-option only counts while its parent is checked.
        chosen = selected.filter { id -> sections.first { it.id == id }.parent.let { it == null || it in selected } }.toSet()
        val goOn = { launchCreate?.invoke(ops.fileName(chosen, today())); Unit }
        beforeCreate?.invoke(chosen, goOn) ?: goOn()
    }

    fun export(uri: Uri) = run { ops.export(uri, chosen) }

    fun onPicked(uri: Uri) = run {
        val inside = ops.inspect(uri)
        pendingUri = uri
        present = inside
        selected = sections.filter { it.parent == null && it.id in inside && it.restoreDefault(inside) }.map { it.id }.toSet()
        restoring = true
        ""
    }

    fun confirmRestore() {
        val uri = pendingUri ?: return
        val what = selected
        restoring = false
        run { ops.import(uri, what) }
    }
}

/** [scope]: where the work runs; give the app's own when the work must survive the screen being recreated (a restore that changes the language). */
@Composable
fun rememberBackupController(ops: BackupOps, sections: List<BackupSection>, texts: BackupTexts, scope: CoroutineScope? = null): BackupController {
    val scope = scope ?: rememberCoroutineScope()
    val resources = LocalResources.current
    val saver = remember(ops, scope) {
        Saver<BackupController, ArrayList<Any?>>(
            save = { it.snapshot() },
            restore = { BackupController(ops, sections, texts, scope, resources).also { c -> c.load(it) } },
        )
    }
    // rememberSaveable: the dialogs and the status text come back after a screen turn.
    return rememberSaveable(ops, saver = saver) { BackupController(ops, sections, texts, scope, resources) }
}

/** The two file pickers of the backup, for a screen that draws its own buttons. They feed [controller]. */
class BackupFiles(val create: () -> Unit, val restore: () -> Unit)

@Composable
fun rememberBackupFiles(controller: BackupController): BackupFiles {
    val createLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) controller.export(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) controller.onPicked(uri)
    }
    // The create dialog asks the page to open the file picker.
    controller.launchCreate = { name -> createLauncher.launch(name) }
    // Any file: some devices label a .zip with another type (x-zip, x-compressed…) and the picker would grey it
    // out. The app's inspect checks that it is its own backup and says so if it is not.
    return remember(controller) { BackupFiles(create = controller::openCreate, restore = { importLauncher.launch(arrayOf("*/*")) }) }
}

/**
 * Backups are one .zip the user saves and picks with the system file picker (Drive, Downloads, a USB stick…). A dialog
 * asks what goes in (check boxes). Importing looks inside the file and asks what to restore. [extra] adds more
 * buttons to the row (Celander: import a calendar file); it gets whether they are enabled.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupPage(controller: BackupController, extra: @Composable (enabled: Boolean) -> Unit = {}) {
    val files = rememberBackupFiles(controller)
    val working = controller.working
    val texts = controller.texts

    SettingsCard {
        Text(stringResource(texts.title), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(texts.summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(stringResource(texts.create), selected = false, enabled = !working) { files.create() }
            ChoiceChip(stringResource(texts.import), selected = false, enabled = !working) { files.restore() }
            extra(!working)
        }
        val status = if (working) stringResource(texts.working) else controller.message
        if (!status.isNullOrEmpty()) {
            Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** The create and restore dialogs. Put them as the last child of a screen-sized box (see [BackupController]). */
@Composable
fun BackupDialogs(controller: BackupController) {
    val texts = controller.texts
    val roots = controller.sections.filter { it.parent == null }
    GlassDialog(
        visible = controller.creating,
        title = stringResource(texts.createTitle),
        message = "",
        confirmLabel = stringResource(texts.createConfirm),
        confirmEnabled = roots.any { it.id in controller.selected },
        onDismiss = { controller.creating = false },
        onConfirm = controller::confirmCreate,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            roots.forEach { root ->
                RestoreRow(root.label, root.id in controller.selected) { controller.toggle(root.id, it) }
                if (root.id in controller.selected) {
                    controller.sections.filter { it.parent == root.id }.forEach { child ->
                        RestoreRow(child.label, child.id in controller.selected, modifier = Modifier.padding(start = 32.dp)) {
                            controller.toggle(child.id, it)
                        }
                    }
                }
            }
        }
    }
    GlassDialog(
        visible = controller.restoring,
        title = stringResource(texts.restoreTitle),
        message = if (controller.sections.isEmpty() && texts.restoreBody != 0) stringResource(texts.restoreBody) else "",
        confirmLabel = stringResource(texts.restoreConfirm),
        confirmEnabled = controller.sections.isEmpty() || controller.selected.isNotEmpty(),
        onDismiss = { controller.restoring = false },
        onConfirm = controller::confirmRestore,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            roots.filter { it.id in controller.present }.forEach { s ->
                RestoreRow(s.label, s.id in controller.selected) { controller.toggle(s.id, it) }
            }
        }
    }
}
