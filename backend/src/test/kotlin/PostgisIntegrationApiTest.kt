import com.google.gson.Gson
import com.google.gson.JsonObject
import config.AppConfig
import config.DataBase
import config.Security
import config.UserRoles
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.transactions.transaction
import repository.QuestRepository
import repository.StatsRepository
import java.io.File
import java.nio.file.Files
import java.time.Instant
import kotlin.test.*

/**
 * End-to-end Ktor HTTP API integration tests running against a REAL PostgreSQL + PostGIS database
 * (with Flyway V1..V3 migrations applied, GIST spatial index, ST_DWithin / ST_Distance / <-> KNN,
 * JWT refresh rotation in user_sessions, geo anti-cheat, TSP, Admin PostGIS CRUD, and /uploads ACL).
 *
 * Activates automatically when `TEST_DB_URL` is provided (e.g. in GitHub Actions `ci.yml`
 * with the `postgis/postgis:16-3.4` service container).
 */
class PostgisIntegrationApiTest {

    private val gson = Gson()

    private fun withRealPostgisApp(
        block: suspend io.ktor.server.testing.ApplicationTestBuilder.(
            ds: com.zaxxer.hikari.HikariDataSource,
            uploadDir: File
        ) -> Unit
    ) {
        val dbUrl = System.getenv("TEST_DB_URL")?.takeIf { it.isNotBlank() } ?: return
        val dbUser = System.getenv("TEST_DB_USER") ?: "postgres"
        val dbPassword = System.getenv("TEST_DB_PASSWORD") ?: "postgres"

        // Guard against accidentally wiping a non-test database
        val allowClean = dbUrl.contains("test", ignoreCase = true) ||
            System.getenv("TEST_DB_ALLOW_CLEAN").equals("true", ignoreCase = true)
        assertTrue(
            allowClean,
            "Refusing to run destructive Flyway clean on non-test DB URL '$dbUrl' (set TEST_DB_ALLOW_CLEAN=true to override)"
        )

        val uploadDir = Files.createTempDirectory("ksu-postgis-api-test-").toFile()
        val ds = DataBase.createHikariDataSource(dbUrl, dbUser, dbPassword, maxPoolSize = 6)
        try {
            val flyway = Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .cleanDisabled(false)
                .load()
            flyway.clean()
            val migrated = flyway.migrate()
            assertEquals(3, migrated.migrationsExecuted, "Expected V1, V2, V3 migrations to execute on PostGIS")

            DataBase.connectDataSource(ds)
            AppConfig.baseUrl = "http://localhost:8080"
            AppConfig.uploadDir = uploadDir.canonicalPath
            AppConfig.maxPhotoSizeBytes = 10L * 1024 * 1024
            AppConfig.maxAvatarSizeBytes = 5L * 1024 * 1024
            AppConfig.jwtSecret = TestSupport.TEST_JWT_SECRET
            AppConfig.jwtIssuer = TestSupport.TEST_JWT_ISSUER
            AppConfig.jwtAudience = TestSupport.TEST_JWT_AUDIENCE
            AppConfig.jwtAccessTtlMinutes = 15L
            AppConfig.jwtRefreshTtlDays = 30L
            AppConfig.storageBackend = "local"
            AppConfig.corsAllowedOrigins = emptyList()
            storage.ObjectStorageProvider.resetToLocal()

            TestSupport.withTestApp(uploadDir) {
                block(ds, uploadDir)
            }
        } finally {
            ds.close()
            uploadDir.deleteRecursively()
        }
    }

    @Test
    fun `auth lifecycle refresh rotation and logout revocation work on real PostgreSQL`() =
        withRealPostgisApp { _, _ ->
            // 1. Register new user
            val registerRes = client.post("/api/v1/auth/register") {
                contentType(ContentType.Application.Json)
                setBody("""{"login":"pg_explorer","password":"Password123!"}""")
            }
            assertEquals(HttpStatusCode.Created, registerRes.status)
            val regJson = gson.fromJson(registerRes.bodyAsText(), JsonObject::class.java)
            val access1 = regJson["accessToken"].asString
            val refresh1 = regJson["refreshToken"].asString
            assertTrue(access1.isNotBlank() && refresh1.isNotBlank())

            // 2. Access protected profile with signed JWT
            val profileRes = client.get("/api/v1/profile") {
                header(HttpHeaders.Authorization, "Bearer $access1")
            }
            assertEquals(HttpStatusCode.OK, profileRes.status)
            assertEquals("pg_explorer", gson.fromJson(profileRes.bodyAsText(), JsonObject::class.java)["login"].asString)

            // 3. Rotate refresh token
            val refreshRes = client.post("/api/v1/auth/refresh") {
                contentType(ContentType.Application.Json)
                setBody("""{"refreshToken":"$refresh1"}""")
            }
            assertEquals(HttpStatusCode.OK, refreshRes.status)
            val refreshJson = gson.fromJson(refreshRes.bodyAsText(), JsonObject::class.java)
            val access2 = refreshJson["accessToken"].asString
            val refresh2 = refreshJson["refreshToken"].asString
            assertNotEquals(refresh1, refresh2)

            // 4. Reusing rotated refresh token must fail with 401
            val replayRes = client.post("/api/v1/auth/refresh") {
                contentType(ContentType.Application.Json)
                setBody("""{"refreshToken":"$refresh1"}""")
            }
            assertEquals(HttpStatusCode.Unauthorized, replayRes.status)

            // 5. Logout revokes active refresh session
            val logoutRes = client.post("/api/v1/auth/logout") {
                header(HttpHeaders.Authorization, "Bearer $access2")
                contentType(ContentType.Application.Json)
                setBody("""{"refreshToken":"$refresh2"}""")
            }
            assertEquals(HttpStatusCode.OK, logoutRes.status)

            val afterLogoutRefresh = client.post("/api/v1/auth/refresh") {
                contentType(ContentType.Application.Json)
                setBody("""{"refreshToken":"$refresh2"}""")
            }
            assertEquals(HttpStatusCode.Unauthorized, afterLogoutRefresh.status)
        }

    @Test
    fun `PostGIS spatial ST_DWithin and KNN distance feed returns accurate Voronezh results`() =
        withRealPostgisApp { ds, _ ->
            // Query feed around Voronezh center (51.6659, 39.2021) within 2500m
            val narrowRes = client.get("/api/v1/feed?lat=51.6659&lon=39.2021&radiusMeters=2500&limit=50")
            assertEquals(HttpStatusCode.OK, narrowRes.status)
            val narrowItems = gson.fromJson(narrowRes.bodyAsText(), JsonObject::class.java)["data"]
                .asJsonObject["items"].asJsonArray

            assertTrue(narrowItems.size() > 0, "PostGIS 2.5km radius around Voronezh center must return POIs")
            for (elem in narrowItems) {
                val dist = elem.asJsonObject["distanceMeters"].asDouble
                assertTrue(dist <= 2500.01, "Returned POI distance $dist exceeds ST_DWithin radius 2500m")
            }

            // Verify wider radius (15km) returns strictly more or equal POIs matching direct PostGIS SQL count
            val wideRes = client.get("/api/v1/feed?lat=51.6659&lon=39.2021&radiusMeters=15000&limit=50")
            assertEquals(HttpStatusCode.OK, wideRes.status)
            val wideItems = gson.fromJson(wideRes.bodyAsText(), JsonObject::class.java)["data"]
                .asJsonObject["items"].asJsonArray
            assertTrue(wideItems.size() >= narrowItems.size())

            val directPostgisCount = ds.connection.use { conn ->
                conn.createStatement().use { st ->
                    st.executeQuery(
                        """
                        SELECT COUNT(*) FROM poi
                        WHERE is_active = TRUE
                          AND ST_DWithin(
                            location,
                            ST_SetSRID(ST_MakePoint(39.2021, 51.6659), 4326)::geography,
                            2500
                          )
                        """.trimIndent()
                    ).use { rs ->
                        rs.next()
                        rs.getInt(1)
                    }
                }
            }
            assertEquals(
                directPostgisCount,
                narrowItems.size(),
                "HTTP /api/v1/feed count must exactly match PostGIS ST_DWithin count"
            )
        }

    @Test
    fun `geo check-in anti-cheat teleportation detector and offline clientRecordedAt work on PostgreSQL`() =
        withRealPostgisApp { _, _ ->
            val userId = TestSupport.seedUser("pg_geo_user", role = UserRoles.USER)
            val adminId = TestSupport.seedUser("pg_geo_admin", role = UserRoles.ADMIN)
            val userToken = Security.generateAccessToken(userId, UserRoles.USER)
            val adminToken = Security.generateAccessToken(adminId, UserRoles.ADMIN)

            // Fetch real seeded coordinates for two distant Voronezh POIs
            val pointsRes = client.get("/api/v1/points")
            assertEquals(HttpStatusCode.OK, pointsRes.status)
            val pointsArr = gson.fromJson(pointsRes.bodyAsText(), com.google.gson.JsonArray::class.java)
            val firstPoi = pointsArr.first().asJsonObject
            val firstId = firstPoi["id"].asString
            val firstLat = firstPoi["latitude"].asDouble
            val firstLon = firstPoi["longitude"].asDouble

            // Find a second POI at least 3 km away from the first
            val farPoi = pointsArr.map { it.asJsonObject }.first { p ->
                algorithm.GeoUtils.haversineDistanceMeters(
                    firstLat,
                    firstLon,
                    p["latitude"].asDouble,
                    p["longitude"].asDouble
                ) > 3000.0
            }
            val farId = farPoi["id"].asString
            val farLat = farPoi["latitude"].asDouble
            val farLon = farPoi["longitude"].asDouble

            // 1. Legit offline check-in at first POI recorded 20 seconds ago
            val t1 = Instant.now().minusSeconds(20).toString()
            val checkIn1 = client.post("/api/v1/points/$firstId/check-in") {
                header(HttpHeaders.Authorization, "Bearer $userToken")
                contentType(ContentType.Application.Json)
                setBody("""{"latitude":$firstLat,"longitude":$firstLon,"accuracyMeters":15.0,"clientRecordedAt":"$t1"}""")
            }
            assertEquals(HttpStatusCode.OK, checkIn1.status)
            val data1 = gson.fromJson(checkIn1.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertTrue(data1["visited"].asBoolean)
            assertTrue(data1["geoVerified"].asBoolean)
            assertFalse(data1["anomalyDetected"].asBoolean)

            // 2. Teleportation check-in 5 seconds later at a POI >3 km away -> 422 + persisted anomaly
            val t2 = Instant.now().minusSeconds(15).toString()
            val teleportRes = client.post("/api/v1/points/$farId/check-in") {
                header(HttpHeaders.Authorization, "Bearer $userToken")
                contentType(ContentType.Application.Json)
                setBody("""{"latitude":$farLat,"longitude":$farLon,"accuracyMeters":10.0,"clientRecordedAt":"$t2"}""")
            }
            assertEquals(HttpStatusCode.UnprocessableEntity, teleportRes.status)
            val data2 = gson.fromJson(teleportRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertTrue(data2["anomalyDetected"].asBoolean)
            assertFalse(data2["visited"].asBoolean)

            // 3. Anomaly visible both to the user and in Admin analytics
            val userAnomRes = client.get("/api/v1/points/anomalies") {
                header(HttpHeaders.Authorization, "Bearer $userToken")
            }
            assertEquals(HttpStatusCode.OK, userAnomRes.status)
            val userAnoms = gson.fromJson(userAnomRes.bodyAsText(), JsonObject::class.java)["data"].asJsonArray
            assertEquals(1, userAnoms.size())

            val adminAnomRes = client.get("/api/v1/admin/anomalies") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, adminAnomRes.status)
            assertTrue(gson.fromJson(adminAnomRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject["items"].asJsonArray.size() >= 1)
        }

    @Test
    fun `admin PostGIS POI CRUD immediately updates spatial feed and TSP route endpoints work on PostgreSQL`() =
        withRealPostgisApp { _, _ ->
            val adminId = TestSupport.seedUser("pg_cms_admin", role = UserRoles.ADMIN)
            val adminToken = Security.generateAccessToken(adminId, UserRoles.ADMIN)
            val userId = TestSupport.seedUser("pg_route_user", role = UserRoles.USER)
            val userToken = Security.generateAccessToken(userId, UserRoles.USER)

            // 1. Admin creates a brand-new POI with PostGIS geography(Point, 4326) near Voronezh center
            val createRes = client.post("/api/v1/admin/poi") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
                contentType(ContentType.Application.Json)
                setBody(
                    """
                    {
                      "title": "ПостГИС Тестовая Точка",
                      "description": "Проверка реального PostGIS geography через Admin API",
                      "shortDescription": "PostGIS API test",
                      "latitude": 51.6660,
                      "longitude": 39.2022,
                      "address": "Центр Воронежа",
                      "visitDurationMin": 35,
                      "pointsReward": 20,
                      "isActive": true,
                      "tagIds": ["parks"],
                      "collectionId": "parks",
                      "orderIndex": 99
                    }
                    """.trimIndent()
                )
            }
            assertEquals(HttpStatusCode.Created, createRes.status)
            val createdId = gson.fromJson(createRes.bodyAsText(), JsonObject::class.java)["data"]
                .asJsonObject["id"].asString

            // 2. Spatial feed within 250m of (51.6660, 39.2022) must immediately find the new POI via PostGIS
            val nearbyRes = client.get("/api/v1/feed?lat=51.6660&lon=39.2022&radiusMeters=250&limit=20")
            assertEquals(HttpStatusCode.OK, nearbyRes.status)
            val nearbyIds = gson.fromJson(nearbyRes.bodyAsText(), JsonObject::class.java)["data"]
                .asJsonObject["items"].asJsonArray
                .map { it.asJsonObject["poi"].asJsonObject["id"].asString }
            assertTrue(createdId in nearbyIds, "Newly created Admin POI must appear in PostGIS ST_DWithin feed")

            // 3. Optimize TSP route and save/read/delete it on PostgreSQL
            val optRes = client.post("/api/v1/routes/optimize") {
                header(HttpHeaders.Authorization, "Bearer $userToken")
                contentType(ContentType.Application.Json)
                setBody("""{"poiIds":["arch_1","park_1","$createdId"],"startLatitude":51.6659,"startLongitude":39.2021,"algorithm":"auto"}""")
            }
            assertEquals(HttpStatusCode.OK, optRes.status)
            val optData = gson.fromJson(optRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertEquals(3, optData["orderedPoiIds"].asJsonArray.size())
            assertEquals(3, optData["points"].asJsonArray.size())
            assertEquals("exact", optData["algorithmUsed"].asString)

            val saveRes = client.post("/api/v1/routes") {
                header(HttpHeaders.Authorization, "Bearer $userToken")
                contentType(ContentType.Application.Json)
                setBody("""{"title":"PostGIS Walk","poiIds":["arch_1","park_1","$createdId"],"totalDistanceMeters":1250.5,"algorithm":"exact"}""")
            }
            assertEquals(HttpStatusCode.Created, saveRes.status)
            val routeId = gson.fromJson(saveRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject["id"].asString

            val listRoutesRes = client.get("/api/v1/routes") {
                header(HttpHeaders.Authorization, "Bearer $userToken")
            }
            assertEquals(HttpStatusCode.OK, listRoutesRes.status)
            val savedRouteIds = gson.fromJson(listRoutesRes.bodyAsText(), JsonObject::class.java)["data"]
                .asJsonArray.map { it.asJsonObject["id"].asString }
            assertTrue(routeId in savedRouteIds, "Saved route must be listed by GET /api/v1/routes")

            val delRouteRes = client.delete("/api/v1/routes/$routeId") {
                header(HttpHeaders.Authorization, "Bearer $userToken")
            }
            assertEquals(HttpStatusCode.OK, delRouteRes.status)

            // 4. Clean up created POI
            val delPoiRes = client.delete("/api/v1/admin/poi/$createdId") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, delPoiRes.status)
        }

    @Test
    fun `protected uploads ACL and batched SQL query counts hold on real PostgreSQL`() =
        withRealPostgisApp { _, _ ->
            val ownerId = TestSupport.seedUser("pg_photo_owner", role = UserRoles.USER)
            val otherId = TestSupport.seedUser("pg_photo_other", role = UserRoles.USER)
            val ownerToken = Security.generateAccessToken(ownerId, UserRoles.USER)
            val otherToken = Security.generateAccessToken(otherId, UserRoles.USER)

            // Upload private photo as owner
            val uploadRes = client.submitFormWithBinaryData(
                url = "/api/v1/photos",
                formData = formData {
                    append("point_id", "arch_1")
                    append("description", "Private PG photo")
                    append("is_public", "false")
                    append(
                        "photo",
                        TestSupport.VALID_PNG_BYTES,
                        Headers.build {
                            append(HttpHeaders.ContentType, "image/png")
                            append(HttpHeaders.ContentDisposition, "filename=\"pg_test.png\"")
                        }
                    )
                }
            ) {
                header(HttpHeaders.Authorization, "Bearer $ownerToken")
            }
            assertEquals(HttpStatusCode.Created, uploadRes.status)
            val relPath = gson.fromJson(uploadRes.bodyAsText(), JsonObject::class.java)["data"]
                .asJsonObject["photoUrl"].asString

            // Unauthenticated -> 401; other user -> 403; owner -> 200
            assertEquals(HttpStatusCode.Unauthorized, client.get("/uploads/$relPath").status)
            assertEquals(
                HttpStatusCode.Forbidden,
                client.get("/uploads/$relPath") {
                    header(HttpHeaders.Authorization, "Bearer $otherToken")
                }.status
            )
            assertEquals(
                HttpStatusCode.OK,
                client.get("/uploads/$relPath") {
                    header(HttpHeaders.Authorization, "Bearer $ownerToken")
                }.status
            )

            // Verify batched O(1) SQL statement counts on real PostgreSQL (6 seeded collections, 39 POIs)
            val (quests, questSqlCount) = TestSupport.countSqlStatements {
                QuestRepository.getAllQuests(ownerId)
            }
            assertEquals(6, quests.size)
            assertTrue(questSqlCount <= 3, "Expected <= 3 SQL queries for getAllQuests on PG, got $questSqlCount")

            val (stats, statsSqlCount) = TestSupport.countSqlStatements {
                StatsRepository.getStats(ownerId)
            }
            assertEquals(39, stats.totalPoints)
            assertEquals(6, stats.totalQuests)
            assertTrue(statsSqlCount <= 4, "Expected <= 4 SQL queries for getStats on PG, got $statsSqlCount")
        }
}
