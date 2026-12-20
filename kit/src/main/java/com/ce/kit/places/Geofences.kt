package com.ce.kit.places

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.ce.kit.log.AppLog
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A place to watch for the entry [id]: on leaving it ([leave]) or on arriving. */
data class Fence(val id: String, val latitude: Double, val longitude: Double, val leave: Boolean)

/** The entries ([Fence.id]) whose place was just left ([leaving]) or arrived at. */
data class Crossing(val ids: Set<String>, val leaving: Boolean)

/**
 * Reminders at a place. Google Play services watches the places on the device itself and wakes the app when one is
 * crossed, even while it is closed. Apps that use it add `kitLibs.play.services.location`, the location permissions and
 * a receiver of their own, not exported, that hands its intent to [crossing].
 */
object Geofences {
    private const val TAG = "places"

    /** How near a place counts as being there, in metres (Android's geofences work well from about 100 m). */
    const val RADIUS = 150f

    /** Android's limit per app. */
    private const val MAX_FENCES = 100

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
        if (wanted == watched) return@withLock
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
        val request = GeofencingRequest.Builder()
            // Already there when the reminder is set: it waits until the next time one arrives (or leaves).
            .setInitialTrigger(0)
            .addGeofences(wanted.map(::geofence))
            .build()
        runCatching { client.addGeofences(request, pending).await() }
            .onSuccess { watched = wanted; AppLog.i(TAG, "watching ${wanted.size} place(s)") }
            .onFailure { AppLog.e(TAG, "could not watch the places", it) }
    }

    /** What the receiver's [intent] says was crossed; null when it says nothing of use. */
    fun crossing(intent: Intent): Crossing? {
        val event = GeofencingEvent.fromIntent(intent) ?: return null
        if (event.hasError()) {
            // Location was switched off: Play services dropped the places, so the next change asks for them again.
            AppLog.i(TAG, "geofence error ${event.errorCode}")
            watched = null
            return null
        }
        val ids = event.triggeringGeofences.orEmpty().map { it.requestId }.toSet()
        return Crossing(ids, leaving = event.geofenceTransition == Geofence.GEOFENCE_TRANSITION_EXIT)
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
