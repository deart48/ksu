package com.example.myvoronesh.core.platform

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

actual class PlatformLocationProvider(
    private val context: Context
) : LocationProvider {

    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _currentLocation = MutableStateFlow<GeoPoint?>(null)
    actual override val currentLocation: StateFlow<GeoPoint?> = _currentLocation.asStateFlow()

    private val _hasPermission = MutableStateFlow(checkPermission())
    actual override val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    private fun checkPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    actual override fun requestLocationUpdate() {
        val granted = checkPermission()
        _hasPermission.value = granted
        val lm = locationManager
        if (!granted || lm == null) return

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER
        )

        var bestLast: Location? = null
        for (provider in providers) {
            runCatching {
                if (lm.isProviderEnabled(provider)) {
                    val last = lm.getLastKnownLocation(provider)
                    if (last != null && (bestLast == null || last.time > bestLast!!.time)) {
                        bestLast = last
                    }
                }
            }
        }
        bestLast?.let {
            _currentLocation.value = GeoPoint(
                latitude = it.latitude,
                longitude = it.longitude,
                accuracyMeters = if (it.hasAccuracy()) it.accuracy.toDouble() else null
            )
        }

        val activeProvider = providers.firstOrNull {
            runCatching { lm.isProviderEnabled(it) }.getOrDefault(false)
        } ?: return

        runCatching {
            @Suppress("DEPRECATION")
            lm.requestSingleUpdate(
                activeProvider,
                object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        _currentLocation.value = GeoPoint(
                            latitude = location.latitude,
                            longitude = location.longitude,
                            accuracyMeters = if (location.hasAccuracy()) location.accuracy.toDouble() else null
                        )
                    }
                },
                Looper.getMainLooper()
            )
        }
    }
}
