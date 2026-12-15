package com.example.myvoronesh.core.utils

import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.features.map.models.QuestPoint
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_RADIUS_METERS = 6_371_000.0

fun haversineDistanceMeters(
    lat1: Double,
    lon1: Double,
    lat2: Double,
    lon2: Double
): Double {
    val dLat = (lat2 - lat1) * PI / 180.0
    val dLon = (lon2 - lon1) * PI / 180.0
    val rLat1 = lat1 * PI / 180.0
    val rLat2 = lat2 * PI / 180.0

    val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
        cos(rLat1) * cos(rLat2) * sin(dLon / 2.0) * sin(dLon / 2.0)
    val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
    return EARTH_RADIUS_METERS * c
}

fun formatDistanceMeters(meters: Double): String {
    val rounded = meters.roundToInt().coerceAtLeast(0)
    return if (rounded < 1000) {
        "$rounded м"
    } else {
        val tenths = (rounded / 100.0).roundToInt()
        val kmWhole = tenths / 10
        val kmFrac = tenths % 10
        if (kmFrac == 0) "$kmWhole км" else "$kmWhole,$kmFrac км"
    }
}

fun totalRouteDistanceMeters(
    points: List<QuestPoint>,
    start: GeoPoint? = null
): Double {
    if (points.isEmpty()) return 0.0
    var total = 0.0
    if (start != null) {
        total += haversineDistanceMeters(
            start.latitude,
            start.longitude,
            points.first().latitude,
            points.first().longitude
        )
    }
    for (i in 0 until points.size - 1) {
        total += haversineDistanceMeters(
            points[i].latitude,
            points[i].longitude,
            points[i + 1].latitude,
            points[i + 1].longitude
        )
    }
    return total
}

/**
 * Pure-Kotlin client-side TSP route preview using Nearest-Neighbor construction
 * followed by 2-opt local swaps to remove crossings.
 */
fun optimizeRouteNearestNeighbor2Opt(
    points: List<QuestPoint>,
    start: GeoPoint? = null
): List<QuestPoint> {
    if (points.size <= 2) return points

    val remaining = points.toMutableList()
    val ordered = mutableListOf<QuestPoint>()

    var currentLat = start?.latitude ?: remaining.first().latitude
    var currentLon = start?.longitude ?: remaining.first().longitude

    if (start == null) {
        ordered.add(remaining.removeAt(0))
    }

    while (remaining.isNotEmpty()) {
        var bestIdx = 0
        var bestDist = Double.MAX_VALUE
        for (i in remaining.indices) {
            val d = haversineDistanceMeters(
                currentLat,
                currentLon,
                remaining[i].latitude,
                remaining[i].longitude
            )
            if (d < bestDist) {
                bestDist = d
                bestIdx = i
            }
        }
        val next = remaining.removeAt(bestIdx)
        ordered.add(next)
        currentLat = next.latitude
        currentLon = next.longitude
    }

    // 2-opt refinement pass (keeps anchor at index 0 fixed when start == null)
    var improved = true
    var iterations = 0
    val firstMutableIndex = if (start == null) 1 else 0
    while (improved && iterations < 50) {
        improved = false
        iterations++
        for (i in firstMutableIndex until ordered.size - 1) {
            for (k in i + 1 until ordered.size) {
                val candidate = ordered.toMutableList()
                var left = i
                var right = k
                while (left < right) {
                    val tmp = candidate[left]
                    candidate[left] = candidate[right]
                    candidate[right] = tmp
                    left++
                    right--
                }
                if (totalRouteDistanceMeters(candidate, start) + 1e-6 < totalRouteDistanceMeters(ordered, start)) {
                    ordered.clear()
                    ordered.addAll(candidate)
                    improved = true
                }
            }
        }
    }

    return ordered
}
