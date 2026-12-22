package com.ce.kit.log

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import com.ce.kit.CeKit
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * A small activity log kept in a private file, so a problem on the phone can be understood later without a
 * cable: backups, updates, reminders and errors. It records counts and error types, never the text, titles or
 * images of notes, nor any key or secret. It leaves the phone only when the user shares it.
 */
object AppLog {
    private const val MAX_BYTES = 200_000
    private val time = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")
    private var dir: File? = null
    private val lock = Any()

    fun init(context: Context) {
        dir = context.applicationContext.filesDir
        i("app", "start ${CeKit.config.versionName} (${CeKit.config.versionCode}) · Android ${android.os.Build.VERSION.RELEASE} · ${android.os.Build.MODEL}")
    }

    private fun file() = dir?.let { File(it, "activity.log") }

    fun i(tag: String, message: String) = append("I", tag, message)

    fun e(tag: String, message: String, error: Throwable? = null) {
        append("E", tag, message + (error?.let { " → " + describe(it) } ?: ""))
        if (error != null) Log.w(CeKit.config.appName, "$tag: $message", error)
    }

    /**
     * An error in one line. What failed to be read (a JSON error quotes a piece of it) is somebody's content, so of those
     * only the type is kept.
     */
    internal fun describe(error: Throwable): String {
        val type = error.javaClass.simpleName
        val quotesContent = generateSequence(error.javaClass as Class<*>) { it.superclass }.any { "JSON" in it.simpleName || "Serialization" in it.simpleName }
        return if (quotesContent) type else "$type: ${error.message?.take(300)?.let(::withoutAddresses)}"
    }

    private val address = Regex("""[\p{L}\p{N}._%+\-]+@([\p{L}\p{N}\-]+\.[\p{L}\p{N}.\-]+)""")

    /** Mail servers put addresses in their errors, and the log may be passed on: only the server's name stays. */
    internal fun withoutAddresses(text: String): String = address.replace(text) { "…@" + it.groupValues[1] }

    private fun append(level: String, tag: String, message: String) {
        // Also to logcat (the entries never carry note text), so a cable test can follow it live.
        Log.println(if (level == "E") Log.WARN else Log.INFO, "${CeKit.config.appName}Log", "$tag $message")
        val f = file() ?: return
        synchronized(lock) {
            try {
                if (f.exists() && f.length() > MAX_BYTES) {
                    // Keep the newer half of the file.
                    val text = f.readText()
                    f.writeText(text.substring(text.length / 2).substringAfter('\n'))
                }
                f.appendText("${LocalDateTime.now().format(time)} $level/$tag $message\n")
            } catch (_: Exception) {
                // logging must never break the app
            }
        }
    }

    /** The whole log, followed by the last crash if there is one and by how the app is doing ([Health]). */
    fun text(context: Context): String {
        val log = synchronized(lock) { file()?.takeIf { it.exists() }?.readText().orEmpty() }
        val crash = CrashLog.read(context)?.let { "\n--- last crash ---\n$it\n" }.orEmpty()
        val health = try { "\n--- health ---\n${Health.report(context)}" } catch (_: Exception) { "" }
        return log + crash + health
    }

    fun clear(context: Context) = synchronized(lock) {
        file()?.delete()
        CrashLog.clear(context)
        i("app", "log cleared")
    }

    /** Opens Android's share sheet with the log as a .txt file (Drive, Telegram, e-mail...). */
    fun share(context: Context, title: String) {
        val out = File(context.cacheDir, "shared").apply { mkdirs() }.let { File(it, "${CeKit.config.appName.lowercase()}-log.txt") }
        out.writeText(text(context))
        val uri = FileProvider.getUriForFile(context, CeKit.fileAuthority(context), out)
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, "${CeKit.config.appName} ${CeKit.config.versionName} log")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
