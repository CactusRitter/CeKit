package com.ce.kit.places

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.ce.kit.log.AppLog
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** A place to watch for the entry [id]: on leaving it ([leave]) or on arriving. */
data class Fence(val id: String, val latitude: Double, val longitude: Double, val leave: Boolean)

/** The entries ([Fence.id]) whose place was just left ([leaving]) or arrived at. None when nothing was really crossed. */
data class Crossing(val ids: Set<String>, val leaving: Boolean)

/**
 * Reminders at a place. Google Play services watches the places on the device itself and wakes the app when one is
 * crossed, even while it is closed. Apps that use it add `kitLibs.play.services.location`, the location permissions and
 * a receiver of their own, not exported, that hands its intent to [crossing] and then calls [watch] again.
 *
 * Indoors the location sometimes jumps hundreds of metres and Android says the place was left. So a departure counts only
 * once a fresh reading agrees. Android then believes the device is away and would not report the real departure, so a few
 * minutes later the place is watched again from scratch ([RECHECK_MS]).
 */
object Geofences {
    private const val TAG = "places"

    /** How near a place counts as being there, in metres (Android's geofences work well from about 100 m). */
    const val RADIUS = 150f

    /** Android's limit per app. */
    private const val MAX_FENCES = 100

    private const val PREFS = "ce_places"
    private const val KEY_RECHECK = "recheck"
    private const val ACTION_RECHECK = "com.ce.kit.places.RECHECK"

    /** How long after a false departure the place is watched again from scratch. */
    private const val RECHECK_MS = 5 * 60 * 1000L

    /** A broadcast has little time to finish: the fresh reading gets this long. */
    private const val FIX_MS = 8_000L

    private val mutex = Mutex()

    /** What this process already asked for: asking again could lose a crossing that is just being noticed. */
    private var watched: List<Fence>? = null

    /** Whether the app may know where the device is; [background]: also while it is closed, precisely enough for a place. */
    fun allowed(context: Context, background: Boolean = false): Boolean {
        fun has(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
        if (!background) return has(Manifest.permission.ACCESS_FINE_LOCATION) || has(Manifest.permission.ACCESS_COARSE_LOCATION)
        return has(Manifest.permission.ACCESS_FINE_LOCATION) &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || has(Manifest.permission.ACCESS_BACKGROUND_LOCATION))
    }

    /** Whether Android can watch places at all: not while the location, or its "Location Accuracy", is off in its settings. */
    fun available(context: Context): Boolean =
        context.getSystemService(LocationManager::class.java)?.let { LocationManagerCompat.isLocationEnabled(it) && it.isProviderEnabled(LocationManager.NETWORK_PROVIDER) } == true

    /** Watches [fences] and nothing else. Call after any change and when the app starts: a restart forgets them. */
    @SuppressLint("MissingPermission") // checked by allowed()
    suspend fun watch(context: Context, receiver: Class<out BroadcastReceiver>, fences: List<Fence>) = mutex.withLock {
        val wanted = fences.take(MAX_FENCES)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val recheck = prefs.getStringSet(KEY_RECHECK, null).orEmpty().toSet()
        val again = recheckDue && recheck.isNotEmpty()
        if (wanted == watched && !again) return@withLock
        val ready = allowed(context, background = true)
        val client = LocationServices.getGeofencingClient(context)
        val pending = pending(context, receiver)
        watched = null
        runCatching { client.removeGeofences(pending).await() }
        if (wanted.isEmpty()) {
            watched = wanted
            return@withLock
        }
        if (!ready) {
            AppLog.i(TAG, "${wanted.size} place(s) waiting for the location permission")
            return@withLock
        }
        // After a false departure: if the device is outside by now, Android says so at once.
        val (doubtful, others) = wanted.partition { again && it.leave && it.id in recheck }
        runCatching {
            // Already there when the reminder is set: it waits until the next time one arrives (or leaves).
            for ((group, trigger) in listOf(others to 0, doubtful to GeofencingRequest.INITIAL_TRIGGER_EXIT)) {
                if (group.isEmpty()) continue
                client.addGeofences(GeofencingRequest.Builder().setInitialTrigger(trigger).addGeofences(group.map(::geofence)).build(), pending).await()
            }
        }
            .onSuccess {
                watched = wanted
                if (again) {
                    recheckDue = false
                    prefs.edit().remove(KEY_RECHECK).apply()
                }
                AppLog.i(TAG, "watching ${wanted.size} place(s)${if (doubtful.isEmpty()) "" else ", ${doubtful.size} checked again"}")
            }
            .onFailure { AppLog.e(TAG, "could not watch the places", it) }
    }

    /** The few minutes after a false departure are over: the next [watch] looks at those places again. */
    @Volatile private var recheckDue = false

    /**
     * What the receiver's [intent] says was crossed, once a departure is confirmed; null when it says nothing of use. Call
     * [watch] afterwards in any case. Takes up to [FIX_MS].
     */
    suspend fun crossing(context: Context, receiver: Class<out BroadcastReceiver>, intent: Intent): Crossing? {
        if (intent.action == ACTION_RECHECK) {
            recheckDue = true
            return Crossing(emptySet(), leaving = true)
        }
        val event = GeofencingEvent.fromIntent(intent) ?: return null
        if (event.hasError()) {
            // Location was switched off: Play services dropped the places, so the next change asks for them again.
            AppLog.i(TAG, "geofence error ${event.errorCode}")
            watched = null
            return null
        }
        val crossed = event.triggeringGeofences.orEmpty()
        val leaving = event.geofenceTransition == Geofence.GEOFENCE_TRANSITION_EXIT
        if (!leaving) return Crossing(crossed.map { it.requestId }.toSet(), leaving = false)
        val here = freshLocation(context) ?: event.triggeringLocation
        val (inside, left) = crossed.partition { g -> here != null && stillThere(metres(here, g.latitude, g.longitude), here.accuracy, g.radius) }
        if (inside.isNotEmpty()) {
            AppLog.i(TAG, "${inside.size} place(s) not really left: the location jumped")
            checkAgainLater(context, receiver, inside.map { it.requestId })
        }
        return Crossing(left.map { it.requestId }.toSet(), leaving = true)
    }

    /**
     * Whether a reading at [distance] metres of a place says one is still there. A good one counts as it is; a vague one
     * (hundreds of metres, from the mobile network) only says one left if even its nearest edge is outside.
     */
    internal fun stillThere(distance: Float, accuracy: Float, radius: Float): Boolean =
        if (accuracy <= GOOD_ACCURACY) distance <= radius else distance - accuracy <= radius

    private const val GOOD_ACCURACY = 100f

    private fun metres(from: Location, latitude: Double, longitude: Double): Float =
        FloatArray(1).also { Location.distanceBetween(from.latitude, from.longitude, latitude, longitude, it) }[0]

    @SuppressLint("MissingPermission") // checked by allowed()
    private suspend fun freshLocation(context: Context): Location? {
        if (!allowed(context, background = true)) return null
        val request = CurrentLocationRequest.Builder().setPriority(Priority.PRIORITY_HIGH_ACCURACY)
            .setMaxUpdateAgeMillis(0).setDurationMillis(FIX_MS).build()
        return withTimeoutOrNull(FIX_MS + 500) {
            runCatching { LocationServices.getFusedLocationProviderClient(context).getCurrentLocation(request, null).awaitOrNull() }.getOrNull()
        }
    }

    /** Wakes [receiver] in a few minutes, so that the places [ids] are watched again from scratch. */
    private fun checkAgainLater(context: Context, receiver: Class<out BroadcastReceiver>, ids: List<String>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_RECHECK, prefs.getStringSet(KEY_RECHECK, null).orEmpty() + ids).apply()
        val wake = PendingIntent.getBroadcast(
            context, 1, Intent(context, receiver).setAction(ACTION_RECHECK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        context.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + RECHECK_MS, wake)
    }

    private fun geofence(fence: Fence): Geofence = Geofence.Builder()
        .setRequestId(fence.id)
        .setCircularRegion(fence.latitude, fence.longitude, RADIUS)
        .setExpirationDuration(Geofence.NEVER_EXPIRE)
        .setTransitionTypes(if (fence.leave) Geofence.GEOFENCE_TRANSITION_EXIT else Geofence.GEOFENCE_TRANSITION_ENTER)
        // A few minutes of slack let Android save battery; a reminder at a place does not need to be to the second.
        .setNotificationResponsiveness(2 * 60 * 1000)
        .build()

    private fun pending(context: Context, receiver: Class<out BroadcastReceiver>): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, receiver),
        // Mutable: Google Play services adds which places were crossed to the intent.
        PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0),
    )
}

/** Waits for a Google Play services task without blocking (its result, or its error thrown). */
internal suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resumeWith(Result.success(it)) }
    addOnFailureListener { cont.resumeWith(Result.failure(it)) }
    addOnCanceledListener { cont.cancel() }
}

/** The same for a task that may end with nothing (no location could be read). */
private suspend fun <T> Task<T>.awaitOrNull(): T? = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resumeWith(Result.success(it)) }
    addOnFailureListener { cont.resumeWith(Result.success(null)) }
    addOnCanceledListener { cont.resumeWith(Result.success(null)) }
}
