import com.google.gson.Gson
import com.google.gson.JsonObject
import config.Security
import config.UserRoles
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import repository.*
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.*

class Phase4FeaturesAndHardeningTest {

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
    fun `ratings reviews and favorites endpoints persist and return accurate aggregates`() {
        TestSupport.seedFullVoronezhDatasetInDb()
        val u1 = TestSupport.seedUser("reviewer_1")
        val u2 = TestSupport.seedUser("reviewer_2")
        val t1 = Security.generateAccessToken(u1, UserRoles.USER)
        val t2 = Security.generateAccessToken(u2, UserRoles.USER)

        // u1 visits arch_1 first; rating must NOT overwrite visited=true
        PointRepository.setPointVisited(u1, "arch_1", true)

        TestSupport.withTestApp(uploadDir) {
            val r1 = client.post("/api/v1/points/arch_1/rating") {
                header(HttpHeaders.Authorization, "Bearer $t1")
                contentType(ContentType.Application.Json)
                setBody("""{"rating":5,"notes":"Потрясающий вид на водохранилище"}""")
            }
            assertEquals(HttpStatusCode.OK, r1.status)

            val r2 = client.post("/api/v1/points/arch_1/rating") {
                header(HttpHeaders.Authorization, "Bearer $t2")
                contentType(ContentType.Application.Json)
                setBody("""{"rating":4,"notes":"Красивый старинный храм"}""")
            }
            assertEquals(HttpStatusCode.OK, r2.status)

            val reviewsRes = client.get("/api/v1/points/arch_1/reviews")
            assertEquals(HttpStatusCode.OK, reviewsRes.status)
            val revData = gson.fromJson(reviewsRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertEquals(4.5, revData["averageRating"].asDouble, 0.01)
            assertEquals(2, revData["ratingsCount"].asInt)
            assertEquals(2, revData["reviews"].asJsonArray.size())

            // Verify visited remained true for u1
            val visitedStillTrue = transaction {
                UserPointProgress.selectAll()
                    .where { (UserPointProgress.userId eq u1) and (UserPointProgress.pointId eq "arch_1") }
                    .single()[UserPointProgress.visited]
            }
            assertTrue(visitedStillTrue)

            // Favorites CRUD
            val favAdd = client.post("/api/v1/favorites/arch_1") {
                header(HttpHeaders.Authorization, "Bearer $t1")
            }
            assertEquals(HttpStatusCode.Created, favAdd.status)

            val favAddBody = client.post("/api/v1/favorites") {
                header(HttpHeaders.Authorization, "Bearer $t1")
                contentType(ContentType.Application.Json)
                setBody("""{"pointId":"park_1"}""")
            }
            assertEquals(HttpStatusCode.Created, favAddBody.status)

            val favList = client.get("/api/v1/favorites") {
                header(HttpHeaders.Authorization, "Bearer $t1")
            }
            assertEquals(HttpStatusCode.OK, favList.status)
            val favData = gson.fromJson(favList.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertEquals(2, favData["pointIds"].asJsonArray.size())

            val favDel = client.delete("/api/v1/favorites/arch_1") {
                header(HttpHeaders.Authorization, "Bearer $t1")
            }
            assertEquals(HttpStatusCode.OK, favDel.status)

            val favAfterDel = client.get("/api/v1/favorites") {
                header(HttpHeaders.Authorization, "Bearer $t1")
            }
            assertEquals(1, gson.fromJson(favAfterDel.bodyAsText(), JsonObject::class.java)["data"].asJsonObject["pointIds"].asJsonArray.size())
        }
    }

    @Test
    fun `public photo feed thumbnails and likes work while private photos stay hidden`() {
        TestSupport.seedFullVoronezhDatasetInDb()
        val ownerId = TestSupport.seedUser("photo_creator")
        val viewerId = TestSupport.seedUser("photo_liker")
        val ownerToken = Security.generateAccessToken(ownerId, UserRoles.USER)
        val viewerToken = Security.generateAccessToken(viewerId, UserRoles.USER)

        TestSupport.withTestApp(uploadDir) {
            val pubUpload = client.submitFormWithBinaryData(
                url = "/api/v1/photos",
                formData = formData {
                    append("photo", TestSupport.VALID_PNG_BYTES, Headers.build {
                        append(HttpHeaders.ContentType, "image/png")
                        append(HttpHeaders.ContentDisposition, "filename=\"pub.png\"")
                    })
                    append("point_id", "arch_1")
                    append("description", "Public view")
                    append("is_public", "true")
                }
            ) {
                header(HttpHeaders.Authorization, "Bearer $ownerToken")
            }
            assertEquals(HttpStatusCode.Created, pubUpload.status)
            val pubData = gson.fromJson(pubUpload.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            val pubPhotoId = pubData["id"].asString
            val thumbUrl = pubData["thumbnailUrl"].asString
            assertTrue(thumbUrl.startsWith("photos/thumbs/"))
            assertTrue(File(uploadDir, thumbUrl).exists(), "Thumbnail file should exist on disk")

            // Private photo must NOT appear in /photos/public
            val privUpload = client.submitFormWithBinaryData(
                url = "/api/v1/photos",
                formData = formData {
                    append("photo", TestSupport.VALID_PNG_BYTES, Headers.build {
                        append(HttpHeaders.ContentType, "image/png")
                        append(HttpHeaders.ContentDisposition, "filename=\"priv.png\"")
                    })
                    append("point_id", "arch_1")
                    append("description", "Private shot")
                    append("is_public", "false")
                }
            ) {
                header(HttpHeaders.Authorization, "Bearer $ownerToken")
            }
            assertEquals(HttpStatusCode.Created, privUpload.status)

            // Viewer can download generated thumbnail for public photo
            val thumbFetch = client.get("/uploads/$thumbUrl") {
                header(HttpHeaders.Authorization, "Bearer $viewerToken")
            }
            assertEquals(HttpStatusCode.OK, thumbFetch.status)

            // Like toggle
            val likeRes = client.post("/api/v1/photos/$pubPhotoId/like") {
                header(HttpHeaders.Authorization, "Bearer $viewerToken")
            }
            assertEquals(HttpStatusCode.OK, likeRes.status)
            val likeData = gson.fromJson(likeRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertTrue(likeData["liked"].asBoolean)
            assertEquals(1, likeData["likesCount"].asInt)

            // Public feed shows only 1 public photo with likesCount=1, likedByMe=true
            val feedRes = client.get("/api/v1/photos/public") {
                header(HttpHeaders.Authorization, "Bearer $viewerToken")
            }
            assertEquals(HttpStatusCode.OK, feedRes.status)
            val feedData = gson.fromJson(feedRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            assertEquals(1, feedData["total"].asInt)
            val item = feedData["items"].asJsonArray.first().asJsonObject
            assertEquals(pubPhotoId, item["id"].asString)
            assertEquals(1, item["likesCount"].asInt)
            assertTrue(item["likedByMe"].asBoolean)
        }
    }

    @Test
    fun `streaks automatic achievement unlocks and leaderboard calculate accurate scores`() {
        val pois = TestSupport.seedFullVoronezhDatasetInDb()
        val u1 = TestSupport.seedUser("streak_leader")
        val u2 = TestSupport.seedUser("casual_explorer")
        val t1 = Security.generateAccessToken(u1, UserRoles.USER)

        // Streak progression: day 1 -> day 2 -> day 3 -> gap resets to 1
        val day0 = LocalDate.of(2026, 4, 10)
        UserRepository.updateActivityStreak(u1, day0)
        assertEquals(2 to 2, UserRepository.updateActivityStreak(u1, day0.plusDays(1)))
        assertEquals(3 to 3, UserRepository.updateActivityStreak(u1, day0.plusDays(2)))
        assertEquals(1 to 3, UserRepository.updateActivityStreak(u1, day0.plusDays(5)))

        // Complete the entire 'literature' quest (4 POIs) for u1
        val litPois = pois.filter { it.questId == "literature" }
        for (p in litPois) {
            PointRepository.setPointVisited(u1, p.id, true)
        }
        // u2 visits 1 point
        PointRepository.setPointVisited(u2, "park_1", true)

        TestSupport.withTestApp(uploadDir) {
            val achRes = client.get("/api/v1/achievements") {
                header(HttpHeaders.Authorization, "Bearer $t1")
            }
            assertEquals(HttpStatusCode.OK, achRes.status)
            val achArray = gson.fromJson(achRes.bodyAsText(), JsonObject::class.java)["data"].asJsonArray
            assertEquals(10, achArray.size())

            val unlockedIds = achArray
                .map { it.asJsonObject }
                .filter { it["unlocked"].asBoolean }
                .map { it["id"].asString }
                .toSet()

            assertTrue("first_step" in unlockedIds)
            assertTrue("quest_master" in unlockedIds)
            assertTrue("bookworm" in unlockedIds)

            val lbRes = client.get("/api/v1/leaderboard") {
                header(HttpHeaders.Authorization, "Bearer $t1")
            }
            assertEquals(HttpStatusCode.OK, lbRes.status)
            val lbData = gson.fromJson(lbRes.bodyAsText(), JsonObject::class.java)["data"].asJsonObject
            val entries = lbData["entries"].asJsonArray
            assertEquals(2, entries.size())
            assertEquals(u1, entries[0].asJsonObject["userId"].asString)
            assertEquals(1, entries[0].asJsonObject["rank"].asInt)
            assertTrue(entries[0].asJsonObject["totalScore"].asInt > entries[1].asJsonObject["totalScore"].asInt)
        }
    }

    @Test
    fun `password reset TTL token flow updates password revokes sessions and rejects expired or reused tokens`() {
        val userId = TestSupport.seedUser("reset_user", password = "old_password", email = "reset@voronezh.test")

        TestSupport.withTestApp(uploadDir) {
            // Login first to create an active refresh session
            val loginRes = client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"login":"reset_user","password":"old_password"}""")
            }
            assertEquals(HttpStatusCode.OK, loginRes.status)
            val oldRefreshToken = gson.fromJson(loginRes.bodyAsText(), JsonObject::class.java)["refreshToken"].asString

            // Endpoint accepts forgot-password cleanly for both existing and non-existing emails (no enumeration)
            val forgotRes = client.post("/api/v1/auth/forgot-password") {
                contentType(ContentType.Application.Json)
                setBody("""{"email":"reset@voronezh.test"}""")
            }
            assertEquals(HttpStatusCode.OK, forgotRes.status)
            assertFalse(forgotRes.bodyAsText().contains("token_hash"))

            val unknownForgot = client.post("/api/v1/auth/forgot-password") {
                contentType(ContentType.Application.Json)
                setBody("""{"email":"nobody@voronezh.test"}""")
            }
            assertEquals(HttpStatusCode.OK, unknownForgot.status)

            // Expired token is rejected
            val expiredToken = PasswordResetRepository.createResetToken(
                emailOrLogin = "reset@voronezh.test",
                ttlMinutes = 5,
                now = LocalDateTime.now().minusMinutes(10)
            )!!
            val expiredResetRes = client.post("/api/v1/auth/reset-password") {
                contentType(ContentType.Application.Json)
                setBody("""{"token":"$expiredToken","newPassword":"new_password_123"}""")
            }
            assertEquals(HttpStatusCode.BadRequest, expiredResetRes.status)

            // Fresh valid token resets password and revokes old refresh session
            val validToken = PasswordResetRepository.createResetToken("reset@voronezh.test")!!
            val validResetRes = client.post("/api/v1/auth/reset-password") {
                contentType(ContentType.Application.Json)
                setBody("""{"token":"$validToken","newPassword":"new_password_123"}""")
            }
            assertEquals(HttpStatusCode.OK, validResetRes.status)

            // Reusing same token fails
            val reuseRes = client.post("/api/v1/auth/reset-password") {
                contentType(ContentType.Application.Json)
                setBody("""{"token":"$validToken","newPassword":"another_password"}""")
            }
            assertEquals(HttpStatusCode.BadRequest, reuseRes.status)

            // Old refresh token was revoked
            val refreshAfterReset = client.post("/api/v1/auth/refresh") {
                contentType(ContentType.Application.Json)
                setBody("""{"refreshToken":"$oldRefreshToken"}""")
            }
            assertEquals(HttpStatusCode.Unauthorized, refreshAfterReset.status)

            // Login succeeds with new password and fails with old password
            val oldPwLogin = client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"login":"reset_user","password":"old_password"}""")
            }
            assertEquals(HttpStatusCode.Unauthorized, oldPwLogin.status)

            val newPwLogin = client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"login":"reset_user","password":"new_password_123"}""")
            }
            assertEquals(HttpStatusCode.OK, newPwLogin.status)
        }
        assertNotNull(userId)
    }

    @Test
    fun `XForwardedHeaders extracts real client IP behind Nginx Proxy Manager`() {
        TestSupport.seedUser("proxy_user", password = "password123")

        TestSupport.withTestApp(uploadDir) {
            val loginRes = client.post("/api/v1/auth/login") {
                header("X-Forwarded-For", "203.0.113.42, 10.0.0.5")
                header("X-Forwarded-Proto", "https")
                contentType(ContentType.Application.Json)
                setBody("""{"login":"proxy_user","password":"password123"}""")
            }
            assertEquals(HttpStatusCode.OK, loginRes.status)

            val recordedIps = transaction {
                UserSessions.selectAll().map { it[UserSessions.ipAddress] }
            }
            assertEquals(listOf("203.0.113.42"), recordedIps)
        }
    }
}
