import com.google.gson.Gson
import com.google.gson.JsonObject
import config.Security
import config.UserRoles
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.transactions.transaction
import repository.PoiViews
import repository.PointRepository
import repository.RecommenderRepository
import storage.ObjectStorageProvider
import java.io.File
import java.time.LocalDateTime
import java.util.UUID
import kotlin.test.*

class AdminRoutesTest {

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
    fun `all admin routes require ADMIN role and return 401 or 403 otherwise`() {
        val userId = TestSupport.seedUser("non_admin_user", role = UserRoles.USER)
        val userToken = Security.generateAccessToken(userId, UserRoles.USER)

        val endpoints = listOf(
            HttpMethod.Get to "/api/v1/admin/poi",
            HttpMethod.Post to "/api/v1/admin/poi",
            HttpMethod.Get to "/api/v1/admin/collections",
            HttpMethod.Post to "/api/v1/admin/collections",
            HttpMethod.Get to "/api/v1/admin/tags",
            HttpMethod.Post to "/api/v1/admin/tags",
            HttpMethod.Get to "/api/v1/admin/achievements",
            HttpMethod.Get to "/api/v1/admin/analytics/overview",
            HttpMethod.Get to "/api/v1/admin/analytics/poi-views",
            HttpMethod.Get to "/api/v1/admin/anomalies"
        )

        TestSupport.withTestApp(uploadDir) {
            for ((method, path) in endpoints) {
                val unauth = client.request(path) { this.method = method }
                assertEquals(HttpStatusCode.Unauthorized, unauth.status, "Expected 401 for $method $path")

                val forbidden = client.request(path) {
                    this.method = method
                    header(HttpHeaders.Authorization, "Bearer $userToken")
                }
                assertEquals(HttpStatusCode.Forbidden, forbidden.status, "Expected 403 for $method $path")
            }
        }
    }

    @Test
    fun `admin CRUD for tags, collections, collection_poi ordering, and poi works end to end`() {
        val adminId = TestSupport.seedUser("cms_admin", role = UserRoles.ADMIN)
        val adminToken = Security.generateAccessToken(adminId, UserRoles.ADMIN)

        TestSupport.withTestApp(uploadDir) {
            // 1. Tags CRUD
            val createTagRes = client.post("/api/v1/admin/tags") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
                contentType(ContentType.Application.Json)
                setBody("""{"id":"history","name":"История","slug":"history","category":"theme"}""")
            }
            assertEquals(HttpStatusCode.Created, createTagRes.status)

            val dupTagRes = client.post("/api/v1/admin/tags") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
                contentType(ContentType.Application.Json)
                setBody("""{"id":"history2","name":"История","slug":"history-2"}""")
            }
            assertEquals(HttpStatusCode.Conflict, dupTagRes.status)

            val createTag2Res = client.post("/api/v1/admin/tags") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
                contentType(ContentType.Application.Json)
                setBody("""{"id":"river","name":"Набережная","slug":"river","category":"place"}""")
            }
            assertEquals(HttpStatusCode.Created, createTag2Res.status)

            val updateTagRes = client.put("/api/v1/admin/tags/river") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
                contentType(ContentType.Application.Json)
                setBody("""{"name":"Набережная и вода","slug":"river-water","category":"nature"}""")
            }
            assertEquals(HttpStatusCode.OK, updateTagRes.status)
            assertTrue(updateTagRes.bodyAsText().contains("Набережная и вода"))

            // 2. Collection CRUD
            val createColRes = client.post("/api/v1/admin/collections") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
                contentType(ContentType.Application.Json)
                setBody(
                    """
                    {
                      "id": "petrovsky_walk",
                      "title": "Петровский Воронеж",
                      "description": "Исторический маршрут",
                      "color": "#FF9898",
                      "difficulty": "easy",
                      "estimatedTimeMinutes": 90,
                      "orderIndex": 1,
                      "isQuest": true,
                      "isActive": true
                    }
                    """.trimIndent()
                )
            }
            assertEquals(HttpStatusCode.Created, createColRes.status)

            // 3. POI CRUD with coordinates, visitDurationMin, tagIds, and collectionId
            val createPoi1Res = client.post("/api/v1/admin/poi") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
                contentType(ContentType.Application.Json)
                setBody(
                    """
                    {
                      "title": "Адмиралтейская площадь",
                      "description": "Колыбель российского военно-морского флота.",
                      "shortDescription": "Историческая площадь у водохранилища",
                      "latitude": 51.6686,
                      "longitude": 39.2115,
                      "address": "Петровская набережная",
                      "visitDurationMin": 45,
                      "pointsReward": 25,
                      "isActive": true,
                      "tagIds": ["history", "river"],
                      "collectionId": "petrovsky_walk",
                      "orderIndex": 0
                    }
                    """.trimIndent()
                )
            }
            assertEquals(HttpStatusCode.Created, createPoi1Res.status)
            val poi1Json = gson.fromJson(createPoi1Res.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            val poi1Id = poi1Json["id"].asString
            assertEquals(45, poi1Json["visitDurationMin"].asInt)
            assertEquals(2, poi1Json["tagIds"].asJsonArray.size())
            assertEquals(1, poi1Json["collections"].asJsonArray.size())

            val createPoi2Res = client.post("/api/v1/admin/poi") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
                contentType(ContentType.Application.Json)
                setBody(
                    """
                    {
                      "title": "Корабль-музей Гото Предестинация",
                      "description": "Воссозданный линейный корабль петровской эпохи.",
                      "latitude": 51.6681,
                      "longitude": 39.2124,
                      "visitDurationMin": 50,
                      "pointsReward": 30,
                      "tagIds": ["history"]
                    }
                    """.trimIndent()
                )
            }
            assertEquals(HttpStatusCode.Created, createPoi2Res.status)
            val poi2Id = gson.fromJson(createPoi2Res.bodyAsText(), JsonObject::class.java)["data"].asJsonObject["id"].asString

            // Search & tag filter on GET /admin/poi
            val filteredListRes = client.get("/api/v1/admin/poi?search=Гото&tagId=history") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, filteredListRes.status)
            val filteredData = gson.fromJson(filteredListRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertEquals(1, filteredData["total"].asInt)
            assertEquals(poi2Id, filteredData["items"].asJsonArray[0].asJsonObject["id"].asString)

            // Update POI coordinates & tags
            val updatePoiRes = client.put("/api/v1/admin/poi/$poi2Id") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
                contentType(ContentType.Application.Json)
                setBody(
                    """
                    {
                      "title": "Гото Предестинация (обновл.)",
                      "description": "Обновлённое описание корабля-музея.",
                      "latitude": 51.6682,
                      "longitude": 39.2125,
                      "visitDurationMin": 60,
                      "pointsReward": 35,
                      "isActive": true,
                      "tagIds": ["history", "river"]
                    }
                    """.trimIndent()
                )
            }
            assertEquals(HttpStatusCode.OK, updatePoiRes.status)
            val updatedPoi = gson.fromJson(updatePoiRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertEquals(60, updatedPoi["visitDurationMin"].asInt)
            assertEquals(51.6682, updatedPoi["latitude"].asDouble, 0.0001)

            // 4. collection_poi ordering (PUT /collections/{id}/pois & POST & DELETE)
            val reorderRes = client.put("/api/v1/admin/collections/petrovsky_walk/pois") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
                contentType(ContentType.Application.Json)
                setBody("""{"items":[{"poiId":"$poi2Id","orderIndex":0},{"poiId":"$poi1Id","orderIndex":1}]}""")
            }
            assertEquals(HttpStatusCode.OK, reorderRes.status)
            val colDetail = gson.fromJson(reorderRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            val orderedPois = colDetail["pois"].asJsonArray
            assertEquals(2, orderedPois.size())
            assertEquals(poi2Id, orderedPois[0].asJsonObject["poiId"].asString)
            assertEquals(0, orderedPois[0].asJsonObject["orderIndex"].asInt)
            assertEquals(poi1Id, orderedPois[1].asJsonObject["poiId"].asString)
            assertEquals(1, orderedPois[1].asJsonObject["orderIndex"].asInt)

            // Public /api/v1/points reflects new order and updated POI
            val publicPointsRes = client.get("/api/v1/points?questId=petrovsky_walk")
            assertEquals(HttpStatusCode.OK, publicPointsRes.status)
            val publicPoints = gson.fromJson(publicPointsRes.bodyAsText(), com.google.gson.JsonArray::class.java)
            assertEquals(2, publicPoints.size())
            assertEquals(poi2Id, publicPoints[0].asJsonObject["id"].asString)

            // Remove one POI from collection
            val removePoiRes = client.delete("/api/v1/admin/collections/petrovsky_walk/pois/$poi1Id") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, removePoiRes.status)
            val afterRemove = gson.fromJson(removePoiRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertEquals(1, afterRemove["pois"].asJsonArray.size())

            // Soft delete POI, then hard delete
            val softDelRes = client.delete("/api/v1/admin/poi/$poi1Id?soft=true") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, softDelRes.status)
            val softPoi = gson.fromJson(
                client.get("/api/v1/admin/poi/$poi1Id") {
                    header(HttpHeaders.Authorization, "Bearer $adminToken")
                }.bodyAsText(),
                JsonObject::class.java
            )["data"].asJsonObject
            assertFalse(softPoi["isActive"].asBoolean)

            val hardDelRes = client.delete("/api/v1/admin/poi/$poi1Id") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, hardDelRes.status)
            assertEquals(
                HttpStatusCode.NotFound,
                client.get("/api/v1/admin/poi/$poi1Id") {
                    header(HttpHeaders.Authorization, "Bearer $adminToken")
                }.status
            )

            // Delete tag
            val delTagRes = client.delete("/api/v1/admin/tags/river") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, delTagRes.status)
        }
    }

    @Test
    fun `admin media uploads store and replace images in ObjectStorage and serve via uploads`() {
        TestSupport.seedFullVoronezhDatasetInDb()
        val adminId = TestSupport.seedUser("media_admin", role = UserRoles.ADMIN)
        val adminToken = Security.generateAccessToken(adminId, UserRoles.ADMIN)

        TestSupport.withTestApp(uploadDir) {
            // 1. Upload POI image
            val upload1 = client.submitFormWithBinaryData(
                url = "/api/v1/admin/poi/arch_1/image",
                formData = formData {
                    append("image", TestSupport.VALID_PNG_BYTES, Headers.build {
                        append(HttpHeaders.ContentType, "image/png")
                        append(HttpHeaders.ContentDisposition, "filename=\"arch1.png\"")
                    })
                }
            ) {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, upload1.status)
            val path1 = gson.fromJson(upload1.bodyAsText(), JsonObject::class.java)["data"].asJsonObject["relativePath"].asString
            assertTrue(path1.startsWith("points/arch_1_"))
            assertTrue(ObjectStorageProvider.get().exists(path1))

            // Serve via /uploads/...
            val fetch1 = client.get("/uploads/$path1") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, fetch1.status)
            assertContentEquals(TestSupport.VALID_PNG_BYTES, fetch1.readRawBytes())

            // 2. Replace POI image -> old object removed
            val upload2 = client.submitFormWithBinaryData(
                url = "/api/v1/admin/poi/arch_1/image",
                formData = formData {
                    append("image", TestSupport.VALID_PNG_BYTES, Headers.build {
                        append(HttpHeaders.ContentType, "image/png")
                        append(HttpHeaders.ContentDisposition, "filename=\"arch1_v2.png\"")
                    })
                }
            ) {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, upload2.status)
            val path2 = gson.fromJson(upload2.bodyAsText(), JsonObject::class.java)["data"].asJsonObject["relativePath"].asString
            assertNotEquals(path1, path2)
            assertFalse(ObjectStorageProvider.get().exists(path1), "Replaced POI image should be deleted from ObjectStorage")
            assertTrue(ObjectStorageProvider.get().exists(path2))

            // 3. Collection image + Achievement icon
            val colImg = client.submitFormWithBinaryData(
                url = "/api/v1/admin/collections/architecture/image",
                formData = formData {
                    append("image", TestSupport.VALID_PNG_BYTES, Headers.build {
                        append(HttpHeaders.ContentType, "image/png")
                        append(HttpHeaders.ContentDisposition, "filename=\"arch_col.png\"")
                    })
                }
            ) {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, colImg.status)
            val colPath = gson.fromJson(colImg.bodyAsText(), JsonObject::class.java)["data"].asJsonObject["relativePath"].asString
            assertTrue(colPath.startsWith("quests/architecture_"))

            val achImg = client.submitFormWithBinaryData(
                url = "/api/v1/admin/achievements/first_step/image",
                formData = formData {
                    append("image", TestSupport.VALID_PNG_BYTES, Headers.build {
                        append(HttpHeaders.ContentType, "image/png")
                        append(HttpHeaders.ContentDisposition, "filename=\"badge.png\"")
                    })
                }
            ) {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, achImg.status)
            val achPath = gson.fromJson(achImg.bodyAsText(), JsonObject::class.java)["data"].asJsonObject["relativePath"].asString
            assertTrue(achPath.startsWith("achievements/first_step_"))
        }
    }

    @Test
    fun `admin analytics overview and anomalies endpoints aggregate poi_views check-ins and conversion`() {
        TestSupport.seedFullVoronezhDatasetInDb()
        val u1 = TestSupport.seedUser("analytics_u1")
        val u2 = TestSupport.seedUser("analytics_u2")
        val adminId = TestSupport.seedUser("analytics_admin", role = UserRoles.ADMIN)
        val adminToken = Security.generateAccessToken(adminId, UserRoles.ADMIN)

        // Record views across 2 days + check-ins + 1 out-of-radius anomaly
        val todayDt = LocalDateTime.now().withHour(12).withMinute(0).withSecond(0).withNano(0)
        val yesterdayDt = todayDt.minusDays(1)

        transaction {
            listOf(
                Triple("arch_1", u1, todayDt),
                Triple("arch_1", u2, todayDt),
                Triple("arch_1", null, yesterdayDt),
                Triple("park_1", u1, yesterdayDt)
            ).forEach { (pid, uid, dt) ->
                PoiViews.insert {
                    it[id] = UUID.randomUUID().toString()
                    it[poiId] = pid
                    it[userId] = uid
                    it[viewedAt] = dt
                }
            }
        }

        PointRepository.togglePointVisitedWithGeo(
            userId = u1,
            pointId = "arch_1",
            request = dto.VisitToggleRequest(latitude = 51.6686, longitude = 39.2115, accuracyMeters = 10.0, visited = true),
            now = todayDt
        )
        // Out of radius anomaly on park_1
        PointRepository.togglePointVisitedWithGeo(
            userId = u2,
            pointId = "park_1",
            request = dto.VisitToggleRequest(latitude = 51.6000, longitude = 39.1000, accuracyMeters = 10.0, visited = true),
            now = todayDt
        )

        TestSupport.withTestApp(uploadDir) {
            // CORS preflight check for Web CMS origin
            val corsRes = client.options("/api/v1/admin/analytics/overview") {
                header(HttpHeaders.Origin, "http://localhost:5173")
                header(HttpHeaders.AccessControlRequestMethod, "GET")
                header(HttpHeaders.AccessControlRequestHeaders, "Authorization,Content-Type")
            }
            assertEquals(HttpStatusCode.OK, corsRes.status)

            val res = client.get("/api/v1/admin/analytics/overview?days=7&topLimit=5") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, res.status)

            val data = gson.fromJson(res.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertEquals(7, data["days"].asInt)
            assertEquals(7, data["dailyViews"].asJsonArray.size())

            val summary = data["summary"].asJsonObject
            assertEquals(39, summary["totalPois"].asInt)
            assertEquals(4, summary["totalViews"].asInt)
            assertEquals(1, summary["totalCheckIns"].asInt)
            assertEquals(1, summary["geoVerifiedCheckIns"].asInt)
            assertEquals(0.25, summary["overallConversionRate"].asDouble, 0.001)
            assertEquals(1, summary["totalGeoAnomalies"].asInt)

            val topPois = data["topPois"].asJsonArray
            val firstPoi = topPois[0].asJsonObject
            assertEquals("arch_1", firstPoi["poiId"].asString)
            assertEquals(3, firstPoi["viewsCount"].asInt)
            assertEquals(2, firstPoi["uniqueViewersCount"].asInt)
            assertEquals(1, firstPoi["checkInsCount"].asInt)

            val anomaliesRes = client.get("/api/v1/admin/anomalies?anomalyType=OUT_OF_RADIUS") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, anomaliesRes.status)
            val anomaliesData = gson.fromJson(anomaliesRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertEquals(1, anomaliesData["total"].asInt)
            assertEquals("analytics_u2", anomaliesData["items"].asJsonArray[0].asJsonObject["userLogin"].asString)
        }
    }
}
