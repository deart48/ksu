import algorithm.GeoAntiCheat
import algorithm.PreviousVisitSnapshot
import com.google.gson.Gson
import com.google.gson.JsonObject
import config.Security
import config.UserRoles
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import repository.GeoAnomalies
import repository.PointRepository
import java.io.File
import java.time.LocalDateTime
import kotlin.test.*

class Phase4GeoAntiCheatTest {

    private val gson = Gson()
    private lateinit var uploadDir: File

    @BeforeTest
    fun setUp() {
        uploadDir = TestSupport.initTestEnvironment()
    }

    @AfterTest
    fun tearDown() {
        uploadDir.deleteRecursively()
    }

    @Test
    fun `GeoAntiCheat validates radius GPS accuracy tolerance and plausible velocity model`() {
        val poiLat = 51.6659 // Кольцовский сквер
        val poiLon = 39.2021
        val now = LocalDateTime.of(2026, 4, 15, 12, 0, 0)

        // 1. Inside base radius (~50m away)
        val inside = GeoAntiCheat.evaluateCheckIn(
            poiLatitude = poiLat,
            poiLongitude = poiLon,
            userLatitude = 51.6663,
            userLongitude = 39.2023,
            accuracyMeters = 15.0,
            previousVisit = null,
            now = now
        )
        assertTrue(inside.allowed)
        assertTrue(inside.geoVerified)
        assertEquals("FIRST_CHECK_IN", inside.plausibilityStatus)
        assertNull(inside.anomalyType)

        // 2. ~300m away with 80m GPS accuracy (effective radius = 250 + 80 = 330m -> allowed)
        val withinAccuracy = GeoAntiCheat.evaluateCheckIn(
            poiLatitude = poiLat,
            poiLongitude = poiLon,
            userLatitude = 51.6686,
            userLongitude = 39.2021,
            accuracyMeters = 80.0,
            previousVisit = null,
            now = now
        )
        assertTrue(withinAccuracy.allowed)
        assertTrue(withinAccuracy.distanceToPointMeters in 260.0..325.0)

        // 3. ~1200m away -> OUT_OF_RADIUS even with max accuracy cap
        val tooFar = GeoAntiCheat.evaluateCheckIn(
            poiLatitude = poiLat,
            poiLongitude = poiLon,
            userLatitude = 51.6767,
            userLongitude = 39.2021,
            accuracyMeters = 500.0,
            previousVisit = null,
            now = now
        )
        assertFalse(tooFar.allowed)
        assertEquals(GeoAntiCheat.ANOMALY_OUT_OF_RADIUS, tooFar.anomalyType)

        // 4. Teleportation: previous check-in ~5.5 km away (Monument of Glory) only 10 seconds ago (~550 m/s)
        val prevTeleport = PreviousVisitSnapshot(
            pointId = "78e6bfea-d8ef-11f0-b4b0-d88083cf072b",
            latitude = 51.70357,
            longitude = 39.182394,
            visitedAt = now.minusSeconds(10)
        )
        val teleportResult = GeoAntiCheat.evaluateCheckIn(
            poiLatitude = poiLat,
            poiLongitude = poiLon,
            userLatitude = poiLat,
            userLongitude = poiLon,
            accuracyMeters = 10.0,
            previousVisit = prevTeleport,
            now = now
        )
        assertFalse(teleportResult.allowed)
        assertEquals(GeoAntiCheat.ANOMALY_TELEPORT_SUSPECTED, teleportResult.anomalyType)
        assertTrue((teleportResult.speedFromPreviousMps ?: 0.0) > GeoAntiCheat.MAX_PLAUSIBLE_SPEED_MPS)

        // 5. Same 5.5 km trip over 45 minutes (~2.0 m/s) -> WALKING
        val prevWalk = prevTeleport.copy(visitedAt = now.minusMinutes(45))
        val walkResult = GeoAntiCheat.evaluateCheckIn(
            poiLatitude = poiLat,
            poiLongitude = poiLon,
            userLatitude = poiLat,
            userLongitude = poiLon,
            accuracyMeters = 10.0,
            previousVisit = prevWalk,
            now = now
        )
        assertTrue(walkResult.allowed)
        assertEquals("WALKING", walkResult.plausibilityStatus)
    }

    @Test
    fun `point check-in and visited toggle persist geo verification and log teleportation anomalies`() {
        TestSupport.seedCollection("parks", "Парки", orderIndex = 1)
        TestSupport.seedCollection("memory", "Память", orderIndex = 2)
        // ~4.4 km apart
        TestSupport.seedPoi("park_1", "parks", "Кольцовский сквер", latitude = 51.6659, longitude = 39.2021)
        TestSupport.seedPoi(
            "78e6bfea-d8ef-11f0-b4b0-d88083cf072b",
            "memory",
            "Памятник Славы",
            latitude = 51.70357,
            longitude = 39.182394
        )

        val userId = TestSupport.seedUser("geo_walker")
        val token = Security.generateAccessToken(userId, UserRoles.USER)

        // Direct repository check at t0 for park_1 (valid)
        val t0 = LocalDateTime.of(2026, 4, 15, 10, 0, 0)
        val r1 = PointRepository.togglePointVisitedWithGeo(
            userId = userId,
            pointId = "park_1",
            request = dto.VisitToggleRequest(latitude = 51.6660, longitude = 39.2020, accuracyMeters = 12.0, visited = true),
            now = t0
        )
        assertTrue(r1.visited)
        assertTrue(r1.geoVerified)

        // Teleport check 5 seconds later at Monument of Glory (4.4 km away) -> rejected & logged
        val r2 = PointRepository.togglePointVisitedWithGeo(
            userId = userId,
            pointId = "78e6bfea-d8ef-11f0-b4b0-d88083cf072b",
            request = dto.VisitToggleRequest(latitude = 51.70357, longitude = 39.182394, accuracyMeters = 10.0, visited = true),
            now = t0.plusSeconds(5)
        )
        assertFalse(r2.visited)
        assertTrue(r2.anomalyDetected)
        assertEquals("TELEPORT_SUSPECTED", r2.plausibilityStatus)

        val anomalyRows = transaction { GeoAnomalies.selectAll().toList() }
        assertEquals(1, anomalyRows.size)
        assertEquals("TELEPORT_SUSPECTED", anomalyRows.first()[GeoAnomalies.anomalyType])

        TestSupport.withTestApp(uploadDir) {
            // HTTP out-of-radius check-in -> 422 + anomaly logged
            val farRes = client.post("/api/v1/points/78e6bfea-d8ef-11f0-b4b0-d88083cf072b/visited/toggle") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody("""{"latitude":51.6000,"longitude":39.1000,"accuracyMeters":15.0}""")
            }
            assertEquals(HttpStatusCode.UnprocessableEntity, farRes.status)
            val farJson = gson.fromJson(farRes.bodyAsText(), JsonObject::class.java)
            assertFalse(farJson["success"].asBoolean)
            assertTrue(farJson["data"].asJsonObject["anomalyDetected"].asBoolean)
            assertEquals("OUT_OF_RADIUS", farJson["data"].asJsonObject["plausibilityStatus"].asString)

            // Anomaly history endpoint lists both anomalies
            val anomaliesRes = client.get("/api/v1/points/anomalies") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            assertEquals(HttpStatusCode.OK, anomaliesRes.status)
            val anomaliesJson = gson.fromJson(anomaliesRes.bodyAsText(), JsonObject::class.java)
            assertEquals(2, anomaliesJson["data"].asJsonArray.size())

            // Legacy empty-body toggle remains backwards-compatible
            val legacyToggle = client.post("/api/v1/points/park_1/visited/toggle") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            assertEquals(HttpStatusCode.OK, legacyToggle.status)
            val legacyJson = gson.fromJson(legacyToggle.bodyAsText(), JsonObject::class.java)
            assertTrue(legacyJson["success"].asBoolean)
            assertFalse(legacyJson["data"].asJsonObject["visited"].asBoolean)
        }
    }

    @Test
    fun `offline check-in clientRecordedAt supports ISO-8601 and epoch millis, validates bounds, and handles out-of-order sync`() {
        TestSupport.seedCollection("parks", "Парки", orderIndex = 1)
        TestSupport.seedCollection("memory", "Память", orderIndex = 2)
        // ~4.4 km apart
        TestSupport.seedPoi("park_1", "parks", "Кольцовский сквер", latitude = 51.6659, longitude = 39.2021)
        TestSupport.seedPoi(
            "78e6bfea-d8ef-11f0-b4b0-d88083cf072b",
            "memory",
            "Памятник Славы",
            latitude = 51.70357,
            longitude = 39.182394
        )
        TestSupport.seedPoi("park_2", "parks", "Петровский сквер", latitude = 51.6722, longitude = 39.2131)

        val userId = TestSupport.seedUser("offline_walker")
        val token = Security.generateAccessToken(userId, UserRoles.USER)

        val nowInstant = java.time.Instant.now()
        val twoHoursAgoIso = nowInstant.minusSeconds(7200).toString()
        val oneHourAgoEpochMillis = nowInstant.minusSeconds(3600).toEpochMilli()
        val futureIso = nowInstant.plusSeconds(3600).toString()
        val staleIso = nowInstant.minusSeconds(31L * 24 * 3600).toString()

        TestSupport.withTestApp(uploadDir) {
            // 1. Newer check-in synced first (1 hour ago via numeric epoch millis) at Monument of Glory
            val newerRes = client.post("/api/v1/points/78e6bfea-d8ef-11f0-b4b0-d88083cf072b/check-in") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody("""{"latitude":51.70357,"longitude":39.182394,"accuracyMeters":10.0,"clientRecordedAt":$oneHourAgoEpochMillis}""")
            }
            assertEquals(HttpStatusCode.OK, newerRes.status)
            val newerData = gson.fromJson(newerRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertTrue(newerData["visited"].asBoolean)
            assertTrue(newerData["geoVerified"].asBoolean)
            assertNotNull(newerData["recordedAt"])

            // 2. Older offline check-in (2 hours ago via ISO-8601) at Koltsovsky Park synced AFTER newer check-in ->
            //    4.4 km over 1 hour = ~1.22 m/s (plausible, NOT false-positive teleport!)
            val olderRes = client.post("/api/v1/points/park_1/check-in") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody("""{"latitude":51.6659,"longitude":39.2021,"accuracyMeters":12.0,"clientRecordedAt":"$twoHoursAgoIso"}""")
            }
            assertEquals(HttpStatusCode.OK, olderRes.status)
            val olderData = gson.fromJson(olderRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertTrue(olderData["visited"].asBoolean)
            assertTrue(olderData["geoVerified"].asBoolean)

            // 3. Offline check-in only 5 seconds after Monument of Glory (4.4 km away) -> TELEPORT_SUSPECTED
            val fiveSecAfterNewerIso = nowInstant.minusSeconds(3595).toString()
            val teleportRes = client.post("/api/v1/points/park_2/check-in") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody("""{"latitude":51.6722,"longitude":39.2131,"accuracyMeters":10.0,"clientRecordedAt":"$fiveSecAfterNewerIso"}""")
            }
            assertEquals(HttpStatusCode.UnprocessableEntity, teleportRes.status)
            assertEquals(
                "TELEPORT_SUSPECTED",
                gson.fromJson(teleportRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject["plausibilityStatus"].asString
            )

            // 4. Reject future, stale, and malformed clientRecordedAt with 400
            val futureRes = client.post("/api/v1/points/park_2/check-in") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody("""{"latitude":51.6722,"longitude":39.2131,"clientRecordedAt":"$futureIso"}""")
            }
            assertEquals(HttpStatusCode.BadRequest, futureRes.status)

            val staleRes = client.post("/api/v1/points/park_2/check-in") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody("""{"latitude":51.6722,"longitude":39.2131,"clientRecordedAt":"$staleIso"}""")
            }
            assertEquals(HttpStatusCode.BadRequest, staleRes.status)

            val malformedRes = client.post("/api/v1/points/park_2/check-in") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody("""{"latitude":51.6722,"longitude":39.2131,"clientRecordedAt":"not-a-timestamp"}""")
            }
            assertEquals(HttpStatusCode.BadRequest, malformedRes.status)
        }
    }
}
