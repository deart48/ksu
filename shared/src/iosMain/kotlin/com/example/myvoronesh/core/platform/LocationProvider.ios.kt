package com.example.myvoronesh.core.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.CoreLocation.CLAuthorizationStatus
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.Foundation.NSError
import platform.darwin.NSObject

@OptIn(ExperimentalForeignApi::class)
actual class PlatformLocationProvider : LocationProvider {

    private val locationManager = CLLocationManager()

    private val _currentLocation = MutableStateFlow<GeoPoint?>(null)
    actual override val currentLocation: StateFlow<GeoPoint?> = _currentLocation.asStateFlow()

    private val _hasPermission = MutableStateFlow(isAuthorized(CLLocationManager.authorizationStatus()))
    actual override val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    private val delegate = object : NSObject(), CLLocationManagerDelegateProtocol {
        override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
            val latest = didUpdateLocations.lastOrNull() as? CLLocation ?: return
            val accuracy = latest.horizontalAccuracy.takeIf { it >= 0.0 }
            val point = latest.coordinate.useContents {
                GeoPoint(latitude = latitude, longitude = longitude, accuracyMeters = accuracy)
            }
            _currentLocation.value = point
        }

        override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
            val authorized = isAuthorized(CLLocationManager.authorizationStatus())
            _hasPermission.value = authorized
            if (authorized) {
                manager.requestLocation()
            }
        }

        override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
            // Keep last known coordinates if available
        }
    }

    init {
        locationManager.desiredAccuracy = kCLLocationAccuracyBest
        locationManager.delegate = delegate
    }

    private fun isAuthorized(status: CLAuthorizationStatus): Boolean =
        status == kCLAuthorizationStatusAuthorizedWhenInUse ||
            status == kCLAuthorizationStatusAuthorizedAlways

    actual override fun requestLocationUpdate() {
        val status = CLLocationManager.authorizationStatus()
        val authorized = isAuthorized(status)
        _hasPermission.value = authorized
        if (authorized) {
            locationManager.requestLocation()
        } else {
            locationManager.requestWhenInUseAuthorization()
        }
    }
}
