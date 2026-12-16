package com.example.myvoronesh.core.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

data class MapPin(
    val id: String,
    val questId: String,
    val title: String,
    val latitude: Double,
    val longitude: Double,
    val visited: Boolean,
    val accentColorHex: String,
    val isSelected: Boolean = false
)

@Composable
expect fun NativeVoronezhMap(
    pins: List<MapPin>,
    routePoints: List<GeoPoint>,
    userLocation: GeoPoint?,
    focusTarget: GeoPoint?,
    mapUpdateTrigger: Int,
    onPinClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    initialLatitude: Double = 51.672040,
    initialLongitude: Double = 39.184300,
    initialZoom: Float = 12f
)
