package ph.para.app.location

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.LocationRequest
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.RequiresPermission
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import ph.para.shared.model.LngLat
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds

private const val EVERY_MS = 1_000L

/** An older fix of the phone's may be from another street. */
private val RECENT = 1.minutes

/** Reads the place from Android itself, so the app needs nothing from Google Play. */
class PhoneLocationSource(
    private val context: Context,
) : LocationSource {
    private val manager = context.getSystemService(LocationManager::class.java)

    override fun isAllowed(): Boolean = isGranted(ACCESS_COARSE_LOCATION) || isExactAllowed()

    private fun isExactAllowed() = isGranted(ACCESS_FINE_LOCATION)

    private fun isGranted(permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission") // isAllowed() asks, in a way lint can't follow.
    override fun updates(): Flow<LocationUpdate> =
        callbackFlow {
            check(isAllowed()) { "The commuter has not let the app read the location" }
            val providers = providers()
            var last: Fix? = null
            var isTurnedOff = false

            fun tellIfTurnedOff() {
                if (isTurnedOff || providers.any(manager::isProviderEnabled)) return
                isTurnedOff = true
                last = null
                trySend(LocationUpdate.TurnedOff)
            }

            fun tellIfTurnedOn() {
                if (!isTurnedOff) return
                isTurnedOff = false
                trySend(LocationUpdate.TurnedOn)
            }

            fun take(fix: Fix) {
                if (!fix.replaces(last)) return
                last = fix
                trySend(LocationUpdate.At(fix.point, fix.accuracyM, fix.speedMps))
            }

            val listener =
                object : LocationListener {
                    override fun onLocationChanged(location: Location) = take(location.toFix())

                    override fun onProviderEnabled(provider: String) = tellIfTurnedOn()

                    override fun onProviderDisabled(provider: String) = tellIfTurnedOff()

                    @Deprecated("Android 9 and older still call it, and crash when it is missing.")
                    override fun onStatusChanged(
                        provider: String?,
                        status: Int,
                        extras: Bundle?,
                    ) = Unit
                }

            tellIfTurnedOff()
            providers
                .mapNotNull { manager.getLastKnownLocation(it)?.toFix() }
                .filter { sinceStart() - it.at < RECENT }
                .minByOrNull { it.accuracyM }
                ?.let(::take)
            for (provider in providers) {
                manager.ask(provider, listener)
            }
            awaitClose { manager.removeUpdates(listener) }
        }.conflate()

    @RequiresPermission(anyOf = [ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION])
    private fun LocationManager.ask(
        provider: String,
        listener: LocationListener,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Said outright: by default the joined provider saves power and may leave satellites off.
            val request =
                LocationRequest
                    .Builder(EVERY_MS)
                    .setQuality(LocationRequest.QUALITY_HIGH_ACCURACY)
                    .build()
            requestLocationUpdates(provider, request, context.mainExecutor, listener)
        } else {
            requestLocationUpdates(provider, EVERY_MS, 0f, listener, Looper.getMainLooper())
        }
    }

    /** From Android 12 the phone joins them itself. Before that, satellites and towers apart. */
    private fun providers(): List<String> {
        val has = manager.allProviders
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            LocationManager.FUSED_PROVIDER in has
        ) {
            return listOf(LocationManager.FUSED_PROVIDER)
        }
        return buildList {
            if (isExactAllowed()) add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }.filter { it in has }
    }
}

private fun sinceStart(): Duration = SystemClock.elapsedRealtimeNanos().nanoseconds

private fun Location.toFix() =
    Fix(
        provider = provider.orEmpty(),
        point = LngLat(lng = longitude, lat = latitude),
        // One that doesn't say may be anywhere, and reads as nought.
        accuracyM = if (hasAccuracy()) accuracy else Float.MAX_VALUE,
        at = elapsedRealtimeNanos.nanoseconds,
        speedMps = if (hasSpeed()) speed else 0f,
    )
