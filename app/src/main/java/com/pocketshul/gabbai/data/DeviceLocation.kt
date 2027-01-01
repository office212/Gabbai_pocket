package com.pocketshul.gabbai.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Reads the position from the phone itself. No Google service and no network request is involved. */
class DeviceLocation(private val context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)

    val hasPermission: Boolean
        get() = PERMISSIONS.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    val isAvailable: Boolean get() = manager != null && manager.allProviders.any { it != LocationManager.PASSIVE_PROVIDER }
    val isSwitchedOn: Boolean get() = manager != null && LocationManagerCompat.isLocationEnabled(manager)

    /** A recent fix if there is one, otherwise a new one from whichever provider answers first. */
    @SuppressLint("MissingPermission")
    suspend fun current(timeoutMs: Long = 30_000): Location? {
        if (manager == null || !hasPermission) return null
        val providers = manager.getProviders(true)
        val last = providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.elapsedRealtimeNanos }
        val age = if (last == null) Long.MAX_VALUE else SystemClock.elapsedRealtimeNanos() - last.elapsedRealtimeNanos
        if (last != null && age < RECENT_NANOS && last.accuracy < 3_000) return last
        // An older position may be from another city, and would give wrong times without anyone noticing.
        val fallback = last?.takeIf { age < USABLE_NANOS }
        val active = providers.filter { it != LocationManager.PASSIVE_PROVIDER }
        if (active.isEmpty()) return fallback
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { continuation ->
                val signal = CancellationSignal()
                continuation.invokeOnCancellation { signal.cancel() }
                var waiting = active.size
                active.forEach { provider ->
                    val deliver = { location: Location? ->
                        waiting--
                        if (continuation.isActive && (location != null || waiting == 0)) continuation.resume(location)
                    }
                    runCatching {
                        LocationManagerCompat.getCurrentLocation(manager, provider, signal, ContextCompat.getMainExecutor(context)) { deliver(it) }
                    }.onFailure { deliver(null) }
                }
            }
        } ?: fallback
    }

    companion object {
        val PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        private const val RECENT_NANOS = 10 * 60 * 1_000_000_000L
        private const val USABLE_NANOS = 2 * 60 * 60 * 1_000_000_000L
    }
}
