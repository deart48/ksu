package com.example.myvoronesh.core.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.PointF
import android.util.Log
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myvoronesh.core.ui.theme.MyVoroneshTheme
import com.yandex.mapkit.Animation
import com.yandex.mapkit.MapKitFactory
import com.yandex.mapkit.geometry.Point
import com.yandex.mapkit.geometry.Polyline
import com.yandex.mapkit.map.CameraPosition
import com.yandex.mapkit.map.IconStyle
import com.yandex.mapkit.map.MapObjectTapListener
import com.yandex.mapkit.map.PlacemarkMapObject
import com.yandex.mapkit.map.PolylineMapObject
import com.yandex.mapkit.mapview.MapView
import com.yandex.runtime.image.ImageProvider
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.map_unavailable_subtitle
import myvoronesh.shared.generated.resources.map_unavailable_title
import org.jetbrains.compose.resources.stringResource

object AndroidMapKitController {
    private const val TAG = "MyVoroneshMapKit"

    @Volatile
    var isInitialized: Boolean = false
        private set

    @Synchronized
    fun ensureInitialized(
        context: Context,
        apiKey: String = AndroidBuildConfigHolder.mapkitApiKey
    ): Boolean {
        if (isInitialized) return true
        if (apiKey.isBlank()) {
            Log.w(TAG, "MAPKIT_API_KEY is blank; skipping MapKit initialization.")
            return false
        }
        return try {
            MapKitFactory.setApiKey(apiKey)
            MapKitFactory.initialize(context.applicationContext)
            isInitialized = true
            true
        } catch (t: Throwable) {
            Log.e(TAG, "MapKit initialization failed", t)
            false
        }
    }

    fun onStart() {
        if (isInitialized) {
            runCatching { MapKitFactory.getInstance().onStart() }
        }
    }

    fun onStop() {
        if (isInitialized) {
            runCatching { MapKitFactory.getInstance().onStop() }
        }
    }
}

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
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val tokens = MyVoroneshTheme.colors
    val mapKitReady = remember(context) {
        AndroidMapKitController.ensureInitialized(context)
    }

    if (!mapKitReady) {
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

    var mapView by remember { mutableStateOf<MapView?>(null) }
    var isMapReady by remember { mutableStateOf(false) }

    val placemarks = remember { mutableMapOf<String, PlacemarkMapObject>() }
    val tapListeners = remember { mutableMapOf<String, MapObjectTapListener>() }
    val renderedStates = remember { mutableMapOf<String, Triple<Boolean, Boolean, String>>() }
    var routeObject by remember { mutableStateOf<PolylineMapObject?>(null) }
    var userPlacemark by remember { mutableStateOf<PlacemarkMapObject?>(null) }

    val onPinClickState = rememberUpdatedState(onPinClick)

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            MapView(ctx).apply {
                map.move(
                    CameraPosition(Point(initialLatitude, initialLongitude), initialZoom, 0f, 0f),
                    Animation(Animation.Type.SMOOTH, 0f),
                    null
                )
                isMapReady = true
                map.addCameraListener { _, _, _, finished ->
                    if (finished) isMapReady = true
                }
                mapView = this
            }
        }
    )

    LaunchedEffect(isMapReady, pins, mapUpdateTrigger) {
        if (!isMapReady) return@LaunchedEffect
        val mv = mapView ?: return@LaunchedEffect
        val currentIds = pins.map { it.id }.toSet()

        placemarks.keys.filterNot { it in currentIds }.forEach { removedId ->
            placemarks.remove(removedId)?.let { pm ->
                runCatching { mv.map.mapObjects.remove(pm) }
            }
            tapListeners.remove(removedId)
            renderedStates.remove(removedId)
        }

        pins.forEach { pin ->
            val renderKey = Triple(pin.visited, pin.isSelected, pin.accentColorHex)
            val existing = placemarks[pin.id]
            if (existing == null) {
                runCatching {
                    val pm = mv.map.mapObjects.addPlacemark(Point(pin.latitude, pin.longitude))
                    pm.setIcon(
                        ImageProvider.fromBitmap(createPinBitmap(pin.accentColorHex, pin.visited, pin.isSelected)),
                        IconStyle().apply {
                            scale = 1.0f
                            anchor = PointF(0.5f, 0.5f)
                        }
                    )
                    val pinId = pin.id
                    val listener = MapObjectTapListener { _, _ ->
                        onPinClickState.value(pinId)
                        true
                    }
                    pm.addTapListener(listener)
                    placemarks[pinId] = pm
                    tapListeners[pinId] = listener
                    renderedStates[pinId] = renderKey
                }
            } else {
                runCatching {
                    existing.geometry = Point(pin.latitude, pin.longitude)
                    if (renderedStates[pin.id] != renderKey) {
                        existing.setIcon(
                            ImageProvider.fromBitmap(createPinBitmap(pin.accentColorHex, pin.visited, pin.isSelected)),
                            IconStyle().apply {
                                scale = 1.0f
                                anchor = PointF(0.5f, 0.5f)
                            }
                        )
                        renderedStates[pin.id] = renderKey
                    }
                }
            }
        }
    }

    LaunchedEffect(isMapReady, routePoints) {
        if (!isMapReady) return@LaunchedEffect
        val mv = mapView ?: return@LaunchedEffect
        routeObject?.let { prev ->
            runCatching { mv.map.mapObjects.remove(prev) }
            routeObject = null
        }
        if (routePoints.size >= 2) {
            runCatching {
                val poly = Polyline(routePoints.map { Point(it.latitude, it.longitude) })
                routeObject = mv.map.mapObjects.addPolyline(poly).apply {
                    setStrokeColor(AndroidColor.parseColor("#FFEA5C"))
                    strokeWidth = 5f
                }
            }
        }
    }

    LaunchedEffect(isMapReady, userLocation) {
        if (!isMapReady) return@LaunchedEffect
        val mv = mapView ?: return@LaunchedEffect
        if (userLocation == null) {
            userPlacemark?.let { pm ->
                runCatching { mv.map.mapObjects.remove(pm) }
                userPlacemark = null
            }
        } else {
            val point = Point(userLocation.latitude, userLocation.longitude)
            val existing = userPlacemark
            if (existing == null) {
                runCatching {
                    userPlacemark = mv.map.mapObjects.addPlacemark(point).apply {
                        setIcon(
                            ImageProvider.fromBitmap(createUserDotBitmap()),
                            IconStyle().apply { anchor = PointF(0.5f, 0.5f) }
                        )
                    }
                }
            } else {
                existing.geometry = point
            }
        }
    }

    LaunchedEffect(isMapReady, focusTarget) {
        if (!isMapReady || focusTarget == null) return@LaunchedEffect
        val mv = mapView ?: return@LaunchedEffect
        runCatching {
            val currentZoom = mv.map.cameraPosition.zoom.coerceAtLeast(13.5f)
            mv.map.move(
                CameraPosition(Point(focusTarget.latitude, focusTarget.longitude), currentZoom, 0f, 0f),
                Animation(Animation.Type.SMOOTH, 0.35f),
                null
            )
        }
    }

    DisposableEffect(lifecycle, mapView) {
        val mv = mapView
        if (mv == null) {
            onDispose { }
        } else {
            var isMapViewStarted = false
            fun startMapView() {
                if (!isMapViewStarted && AndroidMapKitController.isInitialized) {
                    runCatching {
                        mv.onStart()
                        isMapViewStarted = true
                    }
                }
            }
            fun stopMapView() {
                if (isMapViewStarted) {
                    runCatching { mv.onStop() }
                    isMapViewStarted = false
                }
            }

            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                startMapView()
            }

            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> startMapView()
                    Lifecycle.Event.ON_STOP -> stopMapView()
                    else -> {}
                }
            }
            lifecycle.addObserver(observer)
            onDispose {
                lifecycle.removeObserver(observer)
                stopMapView()
                placemarks.clear()
                tapListeners.clear()
                renderedStates.clear()
            }
        }
    }
}

private fun createPinBitmap(accentHex: String, visited: Boolean, isSelected: Boolean): Bitmap {
    val size = if (isSelected) 96 else 78
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = size / 2f
    val cy = size / 2f
    val accent = runCatching { AndroidColor.parseColor(accentHex) }.getOrElse { AndroidColor.parseColor("#FFEA5C") }

    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        alpha = if (isSelected) 95 else 55
    }
    canvas.drawCircle(cx, cy, size * 0.45f, haloPaint)

    val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (visited) AndroidColor.parseColor("#1A1C21") else accent
    }
    canvas.drawCircle(cx, cy, size * 0.30f, outerPaint)

    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = if (isSelected) 5f else 3.5f
        color = if (visited) accent else AndroidColor.parseColor("#0E0F12")
    }
    canvas.drawCircle(cx, cy, size * 0.30f, strokePaint)

    val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (visited) accent else AndroidColor.parseColor("#0E0F12")
    }
    canvas.drawCircle(cx, cy, size * 0.11f, centerPaint)

    return bitmap
}

private fun createUserDotBitmap(): Bitmap {
    val size = 56
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = size / 2f
    val cy = size / 2f

    canvas.drawCircle(
        cx,
        cy,
        size * 0.44f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#FFEA5C")
            alpha = 70
        }
    )
    canvas.drawCircle(
        cx,
        cy,
        size * 0.25f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
    )
    canvas.drawCircle(
        cx,
        cy,
        size * 0.17f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#2563EB") }
    )
    return bitmap
}
