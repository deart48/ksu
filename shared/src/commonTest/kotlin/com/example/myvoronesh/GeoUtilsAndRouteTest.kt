package com.example.myvoronesh

import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.core.utils.formatDistanceMeters
import com.example.myvoronesh.core.utils.haversineDistanceMeters
import com.example.myvoronesh.core.utils.optimizeRouteNearestNeighbor2Opt
import com.example.myvoronesh.core.utils.totalRouteDistanceMeters
import com.example.myvoronesh.features.map.models.QuestPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeoUtilsAndRouteTest {

    private fun poi(id: String, lat: Double, lon: Double) = QuestPoint(
        id = id,
        questId = "architecture",
        title = "Point $id",
        description = "Desc $id",
        latitude = lat,
        longitude = lon
    )

    @Test
    fun haversine_returnsZeroForSamePointAndReasonableCityDistance() {
        assertEquals(0.0, haversineDistanceMeters(51.672, 39.208, 51.672, 39.208), 0.01)

        // Koltsovsky Square to Admiralty Square in Voronezh (~1.1 - 1.5 km)
        val dist = haversineDistanceMeters(51.665946, 39.202068, 51.673858, 39.211716)
        assertTrue(dist in 900.0..1800.0, "Unexpected distance: $dist")
    }

    @Test
    fun formatDistanceMeters_formatsMetersAndKilometers() {
        assertEquals("450 м", formatDistanceMeters(450.2))
        assertEquals("1,4 км", formatDistanceMeters(1420.0))
        assertEquals("2 км", formatDistanceMeters(2000.0))
    }

    @Test
    fun optimizeRouteNearestNeighbor2Opt_improvesCrossedOrder() {
        // Zig-zag order on a line/square that clearly wastes distance if unoptimized
        val p1 = poi("1", 51.6600, 39.2000)
        val p2 = poi("2", 51.6800, 39.2200)
        val p3 = poi("3", 51.6650, 39.2050)
        val p4 = poi("4", 51.6720, 39.2120)

        val unoptimized = listOf(p1, p2, p3, p4)
        val start = GeoPoint(51.6590, 39.1990)
        val optimized = optimizeRouteNearestNeighbor2Opt(unoptimized, start)

        assertEquals(4, optimized.size)
        assertEquals(setOf("1", "2", "3", "4"), optimized.map { it.id }.toSet())
        assertTrue(
            totalRouteDistanceMeters(optimized, start) < totalRouteDistanceMeters(unoptimized, start),
            "Expected optimized route to be shorter than zig-zag order"
        )
        assertEquals(listOf("1", "3", "4", "2"), optimized.map { it.id })
    }
}
