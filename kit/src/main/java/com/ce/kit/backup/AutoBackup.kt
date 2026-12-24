package com.ce.kit.backup

import android.app.PendingIntent
import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.Settings
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ce.kit.CeKit
import com.ce.kit.R
import com.ce.kit.log.AppLog
import com.ce.kit.notify.Notifications
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/** What an app gives for its automatic copy. */
class AutoBackupSource(
    /** For the notice when it stops working. */
    @param:DrawableRes val icon: Int,
    /** Writes a whole backup, with everything the app can carry; returns what went in, to show it ("63 notes"). */
    val write: suspend (File) -> String,
    /** Reads the file just written as if to restore it; throws if it is not a good one. */
    val check: suspend (File) -> Unit,
    /** Changes when what would go into the copy changes: the same as last time makes no new copy. */
    val signature: suspend () -> String,
    /** Nothing worth keeping yet: an app just installed must not push the good copies out. */
    val isEmpty: suspend () -> Boolean,
    /** Besides the last days, the last copy of each of so many months stays: for what is written over years and cannot be made again. */
    val months: Int = 0,
)

enum class AutoBackupProblem {
    /** The folder is gone or cannot be written any more: the user has to choose one again. */
    NO_FOLDER,
    /** Something else went wrong; it is tried again. */
    FAILED,
}

data class AutoBackupState(
    /** The folder chosen; null when the automatic copy is off. */
    val folder: Uri? = null,
    val folderName: String = "",
    val running: Boolean = false,
    /** When the last copy was made (0 = none yet) and what it carries. */
    val lastAt: Long = 0,
    val lastWhat: String = "",
    /** When it was last seen that there was nothing new to copy. */
    val checkedAt: Long = 0,
    val problem: AutoBackupProblem? = null,
) {
    val on: Boolean get() = folder != null
    val onThisDevice: Boolean get() = folder?.let(BackupFolder::onThisDevice) == true
}

/**
 * The copy that makes itself: once a day, if something changed, one zip in a folder the user chose (Drive or another
 * cloud, through the system's folder picker: no account nor permission of ours). The copies of the last [DAYS] days with
 * changes stay, one a day. Several devices may share the folder: each one only ever deletes its own. The app calls [init] in `Application.onCreate`, before WorkManager may start the process.
 */
object AutoBackup {
    const val DAYS = 7

    /** So many days failing in a row before bothering with a notification (a folder that is gone says so at once). */
    private const val PATIENCE = 3
    private const val WORK = "auto_backup"
    private const val CHANNEL = "auto_backup"
    private const val NOTICE = 0x0BAC
    private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")

    private lateinit var app: Context
    private lateinit var prefs: SharedPreferences
    private var source: AutoBackupSource? = null
    private val busy = Mutex()

    private val _state = MutableStateFlow(AutoBackupState())
    val state: StateFlow<AutoBackupState> = _state

    /** How many months keep a copy, besides the last days. */
    val months: Int get() = source?.months ?: 0

    /** This device in the name of its copies: the model and, for two of the same, a little of what Android calls this one. */
    private val device: String by lazy {
        @SuppressLint("HardwareIds") val id = Settings.Secure.getString(app.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        Build.MODEL.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_') + "-%04x".format(id.hashCode() and 0xffff)
    }

    fun init(context: Context, source: AutoBackupSource) {
        app = context.applicationContext
        prefs = app.getSharedPreferences("auto_backup", Context.MODE_PRIVATE)
        this.source = source
        _state.value = AutoBackupState(
            folder = prefs.getString("folder", null)?.let(Uri::parse),
            folderName = prefs.getString("folder_name", "").orEmpty(),
            lastAt = prefs.getLong("last_at", 0),
            lastWhat = prefs.getString("last_what", "").orEmpty(),
            checkedAt = prefs.getLong("checked_at", 0),
            problem = prefs.getString("problem", null)?.let { p -> AutoBackupProblem.entries.firstOrNull { it.name == p } },
        )
    }

    /** Starts copying to [folder] (from the folder picker); false if that place does not let the app write there from now on. */
    fun turnOn(folder: Uri): Boolean {
        val place = BackupFolder(app, folder)
        if (!place.keep()) {
            AppLog.i("autobackup", "the folder of ${folder.authority} gives no lasting permission")
            return false
        }
        _state.value.folder?.takeIf { it != folder }?.let { BackupFolder(app, it).release() }
        val look = runCatching { place.look() }.getOrNull()
        val name = look?.name.orEmpty()
        // Another folder starts from nothing: the first copy is made even if nothing changed.
        prefs.edit().clear().putString("folder", folder.toString()).putString("folder_name", name).putBoolean("renames", look?.renames == true).apply()
        _state.value = AutoBackupState(folder, name)
        schedule()
        AppLog.i("autobackup", "on, ${folder.authority}")
        return true
    }

    /** Stops; the copies already made stay where they are. */
    fun turnOff() {
        _state.value.folder?.let { BackupFolder(app, it).release() }
        prefs.edit().clear().apply()
        _state.value = AutoBackupState()
        WorkManager.getInstance(app).cancelUniqueWork(WORK)
        NotificationManagerCompat.from(app).cancel(NOTICE)
        AppLog.i("autobackup", "off")
    }

    private fun schedule() {
        val folder = _state.value.folder ?: return
        // A cloud waits for wifi: a copy may weigh as much as all the pictures.
        val network = if (BackupFolder.onThisDevice(folder)) NetworkType.NOT_REQUIRED else NetworkType.UNMETERED
        val work = PeriodicWorkRequestBuilder<AutoBackupWorker>(24, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(network).setRequiresBatteryNotLow(true).build())
            .setInitialDelay(12, TimeUnit.HOURS) // the first one is made at once, by turnOn's caller
            .build()
        WorkManager.getInstance(app).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, work)
    }

    /** Makes a copy now if there is something new, or in any case with [force] ("Copy now"). True unless it failed. */
    suspend fun run(force: Boolean): Boolean = withContext(Dispatchers.IO) {
        busy.withLock {
            val source = source ?: return@withLock true
            val folder = _state.value.folder ?: return@withLock true
            if (source.isEmpty()) return@withLock true
            _state.update { it.copy(running = true) }
            try {
                copy(source, folder, force)
                prefs.edit().remove("problem").remove("fails").apply()
                _state.update { it.copy(problem = null) }
                NotificationManagerCompat.from(app).cancel(NOTICE)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed(e)
                false
            } finally {
                _state.update { it.copy(running = false) }
            }
        }
    }

    private suspend fun copy(source: AutoBackupSource, folder: Uri, force: Boolean) {
        val place = BackupFolder(app, folder)
        if (!place.allowed()) throw NoFolderException("no permission")
        // Drive takes files in a folder that is in the trash without a word, and empties it with them a month later.
        if (!place.look().renames && prefs.getBoolean("renames", false)) throw NoFolderException("the folder is in the trash")
        val signature = source.signature()
        val now = System.currentTimeMillis()
        // The folder was looked at above also when nothing changed: that it is gone has to be known before it is needed.
        if (!force && prefs.getLong("last_at", 0) > 0 && signature == prefs.getString("signature", null)) {
            prefs.edit().putLong("checked_at", now).apply()
            _state.update { it.copy(checkedAt = now) }
            return
        }
        val file = File(app.cacheDir, "auto-backup.zip")
        try {
            val what = source.write(file)
            source.check(file)
            place.put(file, fileName(CeKit.config.appName, LocalDateTime.now(), device))
            prefs.edit().putLong("last_at", now).putString("last_what", what).putString("signature", signature).putLong("checked_at", now).apply()
            _state.update { it.copy(lastAt = now, lastWhat = what, checkedAt = now) }
            AppLog.i("autobackup", "copied: $what, ${file.length() / 1024} KB")
        } finally {
            file.delete()
        }
        // The copy is made: an old one that cannot be deleted is no reason to call it a failure.
        runCatching {
            val files = place.files()
            val extra = tooMany(CeKit.config.appName, files.map { it.name }, device, source.months)
            files.filter { it.name in extra }.forEach { place.delete(it) }
        }.onFailure { AppLog.e("autobackup", "old copies could not be deleted", it) }
    }

    private fun failed(e: Exception) {
        AppLog.e("autobackup", "no copy made", e)
        val problem = if (e is NoFolderException) AutoBackupProblem.NO_FOLDER else AutoBackupProblem.FAILED
        val told = prefs.getString("problem", null) == problem.name
        val fails = prefs.getInt("fails", 0) + 1
        prefs.edit().putString("problem", problem.name).putInt("fails", fails).apply()
        _state.update { it.copy(problem = problem) }
        if (if (problem == AutoBackupProblem.NO_FOLDER) !told else fails == PATIENCE) notice(problem)
    }

    private fun notice(problem: AutoBackupProblem) {
        Notifications.ensureChannel(app, CHANNEL, app.getString(R.string.kit_auto_backup_title))
        if (!Notifications.permissionGranted(app)) return
        val text = app.getString(if (problem == AutoBackupProblem.NO_FOLDER) R.string.kit_auto_backup_no_folder else R.string.kit_auto_backup_failed)
        val open = app.packageManager.getLaunchIntentForPackage(app.packageName)
        val notification = NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(source?.icon ?: android.R.drawable.stat_sys_warning)
            .setContentTitle(app.getString(R.string.kit_auto_backup_notice, CeKit.config.appName))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open?.let { PendingIntent.getActivity(app, NOTICE, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) })
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(app).notify(NOTICE, notification)
        } catch (e: SecurityException) {
            AppLog.e("autobackup", "no notification", e)
        }
    }

    /** "Cenotes-auto-2026-12-23-1320-SM_S942B-1a2b.zip": the folder may be shared with other apps, other devices and copies made by hand. */
    internal fun fileName(app: String, at: LocalDateTime, device: String): String = "$app-auto-${at.format(stamp)}-$device.zip"

    /**
     * Which of the files [names] are no longer needed: of each day only the last copy stays, and only of the last [DAYS]
     * days that have one, and the last of each of the last [months] months. A file that is not an automatic copy of [app] is
     * never among them, nor one of another device; those of before they carried the device count as of this one.
     */
    internal fun tooMany(app: String, names: List<String>, device: String, months: Int = 0): Set<String> {
        val ours = Regex("""${Regex.escape(app)}-auto-(\d{4}-\d{2}-\d{2})-\d{4}(?:-${Regex.escape(device)})?\.zip""")
        val byDay = names.mapNotNull { name -> ours.matchEntire(name)?.let { it.groupValues[1] to name } }.groupBy({ it.first }, { it.second })
        val days = byDay.toSortedMap(reverseOrder())
        val monthly = days.entries.groupBy { it.key.take(7) }.values.take(months).map { it.first().value }
        val keep = (days.values.take(DAYS) + monthly).map { it.max() }.toSet()
        return byDay.values.flatten().toSet() - keep
    }
}

/** The daily work: it must keep its name, WorkManager stores it. */
class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    // A failure is not retried at once: it is noted, shown in Settings, and tomorrow is another day.
    override suspend fun doWork(): Result {
        AutoBackup.run(force = false)
        return Result.success()
    }
}
