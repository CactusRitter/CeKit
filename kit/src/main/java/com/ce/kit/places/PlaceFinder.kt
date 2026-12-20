package com.ce.kit.places

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.ce.kit.R
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** A place found by its address or name (not saved yet). */
internal data class FoundPlace(val name: String, val detail: String, val latitude: Double, val longitude: Double)

private suspend fun geocode(context: Context, block: Geocoder.(Geocoder.GeocodeListener) -> Unit, legacy: Geocoder.() -> List<Address>?): List<Address> =
    withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext emptyList()
        val g = Geocoder(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                g.block(object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) = cont.resume(addresses)
                    override fun onError(errorMessage: String?) = cont.resume(emptyList())
                })
            }
        } else {
            g.legacy().orEmpty()
        }
    }

private fun Address.toFound(fallback: String): FoundPlace {
    val lines = (0..maxAddressLineIndex).mapNotNull { getAddressLine(it) }
    val title = featureName?.takeIf { it.isNotBlank() && it.any(Char::isLetter) } ?: thoroughfare ?: lines.firstOrNull() ?: fallback
    return FoundPlace(title, lines.joinToString(", "), latitude, longitude)
}

/** Addresses and places matching [query] (Android's geocoder, which Google Play services provides). */
@Suppress("DEPRECATION")
internal suspend fun findPlaces(context: Context, query: String): List<FoundPlace> =
    geocode(context, { getFromLocationName(query, 6, it) }, { getFromLocationName(query, 6) }).map { it.toFound(query) }

/** Where the device is now, with the address there as its suggested name. */
@SuppressLint("MissingPermission") // asked for before this is called
@Suppress("DEPRECATION")
internal suspend fun currentPlace(context: Context): FoundPlace? {
    val location = LocationServices.getFusedLocationProviderClient(context)
        .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await() ?: return null
    val address = runCatching {
        geocode(context, { getFromLocation(location.latitude, location.longitude, 1, it) }, { getFromLocation(location.latitude, location.longitude, 1) })
    }.getOrDefault(emptyList()).firstOrNull()
    val fallback = context.getString(R.string.kit_place_here_name)
    return address?.toFound(fallback)?.copy(latitude = location.latitude, longitude = location.longitude)
        ?: FoundPlace(fallback, "%.5f, %.5f".format(Locale.ROOT, location.latitude, location.longitude), location.latitude, location.longitude)
}
