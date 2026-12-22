package com.ce.kit.log

import android.app.Activity
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * What nobody sees until it is too late: how much the app keeps and whether it grows, and how often Android closes it.
 * One line a day in a private file, and a few facts of the moment. Only sizes and counts, never contents. It goes at
 * the end of the shared activity log ([AppLog.text]) and is shown nowhere: it is for whoever looks into a problem.
 */
object Health {
    /** Lines kept: about two months. */
    private const val MAX_DAYS = 60

    /** Starting is not the moment to go through every file. */
    private const val SETTLE_MILLIS = 20_000L

    /** How many of each thing the app keeps ("mails" to 805), from the app. */
    @Volatile var counts: (suspend () -> Map<String, Number>)? = null

    @Volatile private var startMillis: Long? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun file(context: Context) = File(context.filesDir, "health.log")

    internal fun start(context: Context) {
        measureStart(context)
        scope.launch {
            delay(SETTLE_MILLIS)
            try { note(context) } catch (_: Exception) { /* it must never break the app */ }
        }
    }

    /** From the process being born to its first screen, when it was opened by the user. */
    private fun measureStart(context: Context) {
        val app = context.applicationContext as? Application ?: return
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                app.unregisterActivityLifecycleCallbacks(this)
                // Longer than this, the process was already there for something else.
                startMillis = (SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()).takeIf { it < 15_000 }
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    /** Today's line, once a day. */
    private suspend fun note(context: Context) {
        val f = file(context)
        val lines = if (f.exists()) f.readLines().filter { it.isNotBlank() } else emptyList()
        val today = LocalDate.now().toString()
        if (lines.lastOrNull()?.startsWith(today) == true) return
        val things = try { counts?.invoke().orEmpty() } catch (_: Exception) { emptyMap() }
        val memory = context.getSystemService(ActivityManager::class.java).getProcessMemoryInfo(intArrayOf(Process.myPid())).firstOrNull()?.totalPss
        f.writeText(added(lines, line(today, sizes(context), things, memory?.let { it / 1024 }, startMillis)).joinToString("\n", postfix = "\n"))
    }

    internal fun added(lines: List<String>, new: String): List<String> = (lines + new).takeLast(MAX_DAYS)

    internal fun line(day: String, sizes: Map<String, Long>, counts: Map<String, Number>, memoryMb: Int?, startMillis: Long?): String = buildList {
        add(day)
        sizes.forEach { (name, bytes) -> add("$name=${short(bytes)}") }
        memoryMb?.let { add("memory=${it}MB") }
        startMillis?.let { add("start=${it}ms") }
        counts.forEach { (name, n) -> add("$name=$n") }
    }.joinToString(" ")

    /** "0.4MB", "12MB": enough to see something grow. */
    internal fun short(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb < 10) "%.1fMB".format(java.util.Locale.ROOT, mb) else "${mb.toInt()}MB"
    }

    private fun sizes(context: Context): Map<String, Long> = linkedMapOf(
        "databases" to size(context.getDatabasePath("x").parentFile),
        "files" to size(context.filesDir),
        "prefs" to size(File(context.dataDir, "shared_prefs")),
        "cache" to size(context.cacheDir),
    )

    private fun size(dir: File?): Long = dir?.walkBottomUp()?.filter { it.isFile }?.sumOf { it.length() } ?: 0

    /** The days noted and how things are now, for the end of the shared log. */
    fun report(context: Context): String = buildString {
        val f = file(context)
        if (f.exists()) append(f.readText().trimEnd()).append('\n')
        appendLine("now: " + line("", sizes(context), emptyMap(), null, null).trim())
        biggest(context).forEach { (path, bytes, n) -> appendLine("  $path ${short(bytes)}, $n file(s)") }
        appendLine("android: " + allowed(context).joinToString(", "))
        exits(context).forEach { appendLine("  closed $it") }
    }

    /** The folders that take the most, one level below the app's own. */
    private fun biggest(context: Context): List<Triple<String, Long, Int>> =
        listOf(context.filesDir, context.cacheDir).flatMap { root ->
            root.listFiles().orEmpty().filter { it.isDirectory }.map { d -> Triple("${root.name}/${d.name}", size(d), d.walkBottomUp().count { it.isFile }) }
        }.filter { it.second > 100_000 }.sortedByDescending { it.second }.take(8)

    /** What Android lets the app do: without these, things simply do not happen. */
    private fun allowed(context: Context): List<String> = buildList {
        add("notifications " + if (NotificationManagerCompat.from(context).areNotificationsEnabled()) "on" else "OFF")
        if (Build.VERSION.SDK_INT >= 31) add("exact alarms " + if (context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()) "on" else "OFF")
        add("battery " + if (context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)) "unrestricted" else "optimised")
        if (Build.VERSION.SDK_INT >= 28) add("standby bucket ${context.getSystemService(UsageStatsManager::class.java).appStandbyBucket}")
    }

    private val time = DateTimeFormatter.ofPattern("MM-dd HH:mm")

    /** The last times Android closed the app for a reason worth knowing (a crash, not answering, memory, too much work). */
    private fun exits(context: Context): List<String> {
        if (Build.VERSION.SDK_INT < 30) return emptyList()
        val names = mapOf(
            ApplicationExitInfo.REASON_CRASH to "by a crash", ApplicationExitInfo.REASON_CRASH_NATIVE to "by a native crash",
            ApplicationExitInfo.REASON_ANR to "for not answering", ApplicationExitInfo.REASON_LOW_MEMORY to "for lack of memory",
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE to "for using too much", ApplicationExitInfo.REASON_INITIALIZATION_FAILURE to "while starting",
        )
        return try {
            val all = context.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 0)
            all.filter { it.reason in names }.take(10).map {
                val at = Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).format(time)
                "$at ${names[it.reason]}${if (it.pss > 0) ", ${it.pss / 1024}MB" else ""}${it.description?.let { d -> ": ${d.take(120)}" }.orEmpty()}"
            } + "in all ${all.size} time(s) that Android remembers"
        } catch (_: Exception) {
            emptyList()
        }
    }
}
