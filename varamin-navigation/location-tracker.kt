package com.danemadsen.atlas.location

import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import com.danemadsen.atlas.routing.GeoPoint
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Offline-friendly position stream. It shows a recent cached/network fix
 * immediately when available, while GPS continues to acquire a precise fix.
 * Approximate fixes update the map only; navigation announcements wait for GPS.
 */
object LocationTracker {
    private const val GPS_INTERVAL_MS = 1_000L
    private const val NETWORK_INTERVAL_MS = 4_000L
    private const val NETWORK_MIN_DISTANCE_METERS = 8f
    private const val LAST_KNOWN_MAX_AGE_MS = 180_000L
    private const val MAX_CACHE_ACCURACY_METERS = 250f
    private const val MIN_CACHED_ACCURACY_METERS = 50f

    fun fixes(context: Context): Flow<Fix> = callbackFlow {
        val manager = context.getSystemService(LocationManager::class.java)
        if (manager == null) {
            close(IllegalStateException("Location service is unavailable"))
            return@callbackFlow
        }

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
        ).filter { provider ->
            runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
        }

        fun toFix(location: Location, approximate: Boolean): Fix {
            val accuracy = if (location.hasAccuracy()) location.accuracy else null
            return Fix(
                point = GeoPoint(location.longitude, location.latitude),
                bearing = if (!approximate && location.hasBearing()) location.bearing.toDouble() else null,
                at_ms = if (approximate) System.currentTimeMillis() else location.time,
                accuracy_m = if (approximate) {
                    accuracy?.coerceAtLeast(MIN_CACHED_ACCURACY_METERS)
                } else accuracy,
                speed_mps = if (!approximate && location.hasSpeed()) location.speed else null,
                at_elapsed_ms = if (approximate) {
                    SystemClock.elapsedRealtime()
                } else {
                    location.elapsedRealtimeNanos / 1_000_000L
                },
                isApproximate = approximate,
            )
        }

        // Seed the map with a recent known position rather than leaving it
        // blank while a cold GPS receiver searches for satellites.
        val nowWall = System.currentTimeMillis()
        val cached = providers.mapNotNull { provider ->
            val location = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
                ?: return@mapNotNull null
            val age = (nowWall - location.time).coerceAtLeast(0L)
            if (
                age > LAST_KNOWN_MAX_AGE_MS ||
                !location.hasAccuracy() ||
                location.accuracy > MAX_CACHE_ACCURACY_METERS
            ) {
                null
            } else {
                Triple(provider, location, age)
            }
        }.minWithOrNull(
            compareBy<Triple<String, Location, Long>> { it.second.accuracy }
                .thenBy { it.third },
        )

        cached?.let { (_, location, _) ->
            trySend(toFix(location, approximate = true))
        }

        val listener = LocationListener { location ->
            val approximate = location.provider != LocationManager.GPS_PROVIDER
            trySend(toFix(location, approximate))
        }

        var registeredProviders = 0
        for (provider in providers) {
            try {
                val interval = if (provider == LocationManager.GPS_PROVIDER) {
                    GPS_INTERVAL_MS
                } else {
                    NETWORK_INTERVAL_MS
                }
                val minDistance = if (provider == LocationManager.GPS_PROVIDER) {
                    0f
                } else {
                    NETWORK_MIN_DISTANCE_METERS
                }
                manager.requestLocationUpdates(
                    provider,
                    interval,
                    minDistance,
                    listener,
                    Looper.getMainLooper(),
                )
                registeredProviders++
            } catch (denied: SecurityException) {
                android.util.Log.w("LocationTracker", "Permission denied for $provider", denied)
            } catch (unavailable: IllegalArgumentException) {
                android.util.Log.w("LocationTracker", "Provider unavailable: $provider", unavailable)
            }
        }

        if (registeredProviders == 0) {
            close(IllegalStateException("No enabled location provider is available"))
            return@callbackFlow
        }

        awaitClose { runCatching { manager.removeUpdates(listener) } }
    }

    data class Fix(
        val point: GeoPoint,
        val bearing: Double?,
        val at_ms: Long = System.currentTimeMillis(),
        val accuracy_m: Float? = null,
        val speed_mps: Float? = null,
        val at_elapsed_ms: Long = 0L,
        /** Last-known or network-provider data: display only, not for turn events. */
        val isApproximate: Boolean = false,
    )
}
