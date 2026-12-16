package com.example.myvoronesh.core.platform

import kotlinx.coroutines.flow.StateFlow

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double? = null
)

interface LocationProvider {
    val currentLocation: StateFlow<GeoPoint?>
    val hasPermission: StateFlow<Boolean>
    fun requestLocationUpdate()
}

expect class PlatformLocationProvider : LocationProvider {
    override val currentLocation: StateFlow<GeoPoint?>
    override val hasPermission: StateFlow<Boolean>
    override fun requestLocationUpdate()
}
