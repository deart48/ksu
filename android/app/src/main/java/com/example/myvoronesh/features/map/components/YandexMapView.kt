package com.example.myvoronesh.features.map.components

import android.graphics.PointF
import android.util.Log
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myvoronesh.BuildConfig
import com.example.myvoronesh.R
import com.example.myvoronesh.features.map.models.QuestPoint
import com.yandex.mapkit.Animation
import com.yandex.mapkit.MapKitFactory
import com.yandex.mapkit.geometry.Point
import com.yandex.mapkit.map.CameraPosition
import com.yandex.mapkit.map.IconStyle
import com.yandex.mapkit.map.MapObjectTapListener
import com.yandex.mapkit.map.PlacemarkMapObject
import com.yandex.mapkit.mapview.MapView
import com.yandex.runtime.image.ImageProvider

@Composable
fun YandexMapView(
    points: List<QuestPoint>,
    mapUpdateTrigger: Int,
    onPointClick: (QuestPoint) -> Unit,
    modifier: Modifier = Modifier,
    initialPosition: Point = Point(51.672040, 39.184300),
    initialZoom: Float = 12f
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    var mapView by remember { mutableStateOf<MapView?>(null) }
    var isMapReady by remember { mutableStateOf(false) }

    val placemarks = remember { mutableMapOf<String, PlacemarkMapObject>() }
    val tapListeners = remember { mutableMapOf<String, MapObjectTapListener>() }
    val renderedVisitedState = remember { mutableMapOf<String, Boolean>() }
    val pointsById = remember { mutableMapOf<String, QuestPoint>() }

    val onPointClickState = rememberUpdatedState(onPointClick)

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            try {
                if (!MapKitFactory.getInstance().isValid) {
                    val apiKey = BuildConfig.MAPKIT_API_KEY
                    if (apiKey.isNotBlank()) {
                        MapKitFactory.setApiKey(apiKey)
                        MapKitFactory.initialize(ctx)
                    }
                }
            } catch (e: Exception) {
                Log.e("MapDebug", "MapKit init error: ${e.message}")
            }

            MapView(ctx).apply {
                map.move(
                    CameraPosition(initialPosition, initialZoom, 0f, 0f),
                    Animation(Animation.Type.SMOOTH, 0f),
                    null
                )
                isMapReady = true

                map.addCameraListener { _, _, _, finished ->
                    if (finished) {
                        isMapReady = true
                    }
                }

                mapView = this
            }
        }
    )

    LaunchedEffect(isMapReady, points, mapUpdateTrigger) {
        if (!isMapReady) return@LaunchedEffect

        val mv = mapView ?: return@LaunchedEffect
        val currentPointIds = points.map { it.id }.toSet()

        val removedIds = placemarks.keys.filterNot { it in currentPointIds }
        removedIds.forEach { id ->
            placemarks.remove(id)?.let { placemark ->
                runCatching { mv.map.mapObjects.remove(placemark) }
            }
            tapListeners.remove(id)
            renderedVisitedState.remove(id)
            pointsById.remove(id)
        }

        points.forEach { questPoint ->
            pointsById[questPoint.id] = questPoint
            val iconRes = if (questPoint.visited) R.drawable.pin_v else R.drawable.pin
            val existingPlacemark = placemarks[questPoint.id]

            if (existingPlacemark == null) {
                try {
                    val placemark = mv.map.mapObjects.addPlacemark(
                        Point(questPoint.latitude, questPoint.longitude)
                    )
                    placemark.setIcon(
                        ImageProvider.fromResource(context, iconRes),
                        IconStyle().apply {
                            scale = 1.0f
                            anchor = PointF(0.5f, 1.0f)
                        }
                    )

                    val pointId = questPoint.id
                    val tapListener = MapObjectTapListener { _, _ ->
                        val latestPoint = pointsById[pointId] ?: questPoint
                        onPointClickState.value(latestPoint)
                        true
                    }
                    placemark.addTapListener(tapListener)

                    placemarks[pointId] = placemark
                    tapListeners[pointId] = tapListener
                    renderedVisitedState[pointId] = questPoint.visited
                } catch (e: Exception) {
                    Log.e("MapDebug", "Error adding point: ${e.message}")
                }
            } else {
                try {
                    existingPlacemark.geometry = Point(questPoint.latitude, questPoint.longitude)
                    if (renderedVisitedState[questPoint.id] != questPoint.visited) {
                        existingPlacemark.setIcon(
                            ImageProvider.fromResource(context, iconRes),
                            IconStyle().apply {
                                scale = 1.0f
                                anchor = PointF(0.5f, 1.0f)
                            }
                        )
                        renderedVisitedState[questPoint.id] = questPoint.visited
                    }
                } catch (e: Exception) {
                    Log.e("MapDebug", "Error updating point: ${e.message}")
                }
            }
        }
    }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    runCatching {
                        MapKitFactory.getInstance().onStart()
                        mapView?.onStart()
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    runCatching {
                        mapView?.onStop()
                        MapKitFactory.getInstance().onStop()
                    }
                }
                else -> {}
            }
        }
        lifecycle.addObserver(observer)

        onDispose {
            lifecycle.removeObserver(observer)
            placemarks.clear()
            tapListeners.clear()
            renderedVisitedState.clear()
            pointsById.clear()
        }
    }
}
