package com.example.myvoronesh.core.platform

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import com.example.myvoronesh.core.ui.theme.MyVoroneshTheme
import kotlinx.cinterop.ExperimentalForeignApi
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.map_unavailable_subtitle
import myvoronesh.shared.generated.resources.map_unavailable_title
import org.jetbrains.compose.resources.stringResource
import platform.UIKit.UIView

interface IosMapViewAdapter {
    val view: UIView
    fun updatePins(pins: List<MapPin>)
    fun updateRoute(routePoints: List<GeoPoint>)
    fun updateUserLocation(userLocation: GeoPoint?)
    fun focus(target: GeoPoint)
}

object IosMapKitBridge {
    var mapAdapterFactory: ((
        initialLat: Double,
        initialLon: Double,
        initialZoom: Float,
        onPinClick: (String) -> Unit
    ) -> IosMapViewAdapter)? = null
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun NativeVoronezhMap(
    pins: List<MapPin>,
    routePoints: List<GeoPoint>,
    userLocation: GeoPoint?,
    focusTarget: GeoPoint?,
    mapUpdateTrigger: Int,
    onPinClick: (String) -> Unit,
    modifier: Modifier,
    initialLatitude: Double,
    initialLongitude: Double,
    initialZoom: Float
) {
    val tokens = MyVoroneshTheme.colors
    val onPinClickState = rememberUpdatedState(onPinClick)
    val factory = IosMapKitBridge.mapAdapterFactory

    if (factory == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(tokens.bg2)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = tokens.card),
                border = BorderStroke(1.dp, tokens.lineStrong)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.map_unavailable_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.text,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(Res.string.map_unavailable_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.muted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        return
    }

    val adapter = remember(factory) {
        factory(initialLatitude, initialLongitude, initialZoom) { pinId ->
            onPinClickState.value(pinId)
        }
    }

    UIKitView(
        modifier = modifier,
        factory = { adapter.view },
        update = {
            adapter.updatePins(pins)
            adapter.updateRoute(routePoints)
            adapter.updateUserLocation(userLocation)
            focusTarget?.let { adapter.focus(it) }
        }
    )
}
