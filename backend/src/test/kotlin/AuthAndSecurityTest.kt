import com.google.gson.Gson
import com.google.gson.JsonObject
import config.Security
import config.UserRoles
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import repository.UserSessions
import java.io.File
import java.time.Instant
import java.util.Base64
import kotlin.test.*

class AuthAndSecurityTest {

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
    fun `health endpoints respond on both root and api v1`() {
        TestSupport.withTestApp(uploadDir) {
            val rootHealth = client.get("/health")
            assertEquals(HttpStatusCode.OK, rootHealth.status)
            assertTrue(rootHealth.bodyAsText().contains("\"status\": \"ok\""))

            val v1Health = client.get("/api/v1/health")
            assertEquals(HttpStatusCode.OK, v1Health.status)
            assertTrue(v1Health.bodyAsText().contains("\"status\": \"ok\""))
        }
    }

    @Test
    fun `register login refresh rotation and logout flow works with hashed refresh tokens`() {
        TestSupport.withTestApp(uploadDir) {
            // 1. Register
            val registerRes = client.post("/api/v1/auth/register") {
                contentType(ContentType.Application.Json)
                setBody("""{"login":"alice_vrn","password":"password123"}""")
            }
            assertEquals(HttpStatusCode.Created, registerRes.status)
            val registerJson = gson.fromJson(registerRes.bodyAsText(), JsonObject::class.java)
            assertTrue(registerJson["success"].asBoolean)
            val accessToken = registerJson["accessToken"].asString
            val refreshToken1 = registerJson["refreshToken"].asString
            val userObj = registerJson["user"].asJsonObject
            assertEquals("USER", userObj["role"].asString)
            assertFalse(accessToken.startsWith("test-token-"))

            // Verify raw refresh token is NEVER stored in DB — only SHA-256 hash
            val storedHashes = transaction {
                UserSessions.selectAll().map { it[UserSessions.refreshTokenHash] }
            }
            assertEquals(1, storedHashes.size)
            assertNotEquals(refreshToken1, storedHashes.first())
            assertEquals(Security.hashToken(refreshToken1), storedHashes.first())

            // 2. Authenticated profile access succeeds
            val profileRes = client.get("/api/v1/profile") {
                header(HttpHeaders.Authorization, "Bearer $accessToken")
            }
            assertEquals(HttpStatusCode.OK, profileRes.status)
            assertTrue(profileRes.bodyAsText().contains("alice_vrn"))

            // 3. Refresh rotates refresh token
            val refreshRes = client.post("/api/v1/auth/refresh") {
                contentType(ContentType.Application.Json)
                setBody("""{"refreshToken":"$refreshToken1"}""")
            }
            assertEquals(HttpStatusCode.OK, refreshRes.status)
            val refreshJson = gson.fromJson(refreshRes.bodyAsText(), JsonObject::class.java)
            val refreshToken2 = refreshJson["refreshToken"].asString
            val accessToken2 = refreshJson["accessToken"].asString
            assertNotEquals(refreshToken1, refreshToken2)

            // 4. Replaying old refresh token is rejected (401)
            val replayRes = client.post("/api/v1/auth/refresh") {
                contentType(ContentType.Application.Json)
                setBody("""{"refreshToken":"$refreshToken1"}""")
            }
            assertEquals(HttpStatusCode.Unauthorized, replayRes.status)

            // 5. Logout revokes active refresh token
            val logoutRes = client.post("/api/v1/auth/logout") {
                header(HttpHeaders.Authorization, "Bearer $accessToken2")
                contentType(ContentType.Application.Json)
                setBody("""{"refreshToken":"$refreshToken2"}""")
            }
            assertEquals(HttpStatusCode.OK, logoutRes.status)

            val afterLogoutRefresh = client.post("/api/v1/auth/refresh") {
                contentType(ContentType.Application.Json)
                setBody("""{"refreshToken":"$refreshToken2"}""")
            }
            assertEquals(HttpStatusCode.Unauthorized, afterLogoutRefresh.status)

            // 6. Login works and rejects bad password
            val badLogin = client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"login":"alice_vrn","password":"wrongpassword"}""")
            }
            assertEquals(HttpStatusCode.Unauthorized, badLogin.status)

            val goodLogin = client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"login":"alice_vrn","password":"password123"}""")
            }
            assertEquals(HttpStatusCode.OK, goodLogin.status)
        }
    }

    @Test
    fun `legacy test-token and unsigned base64 tokens are rejected with 401`() {
        val userId = TestSupport.seedUser("bob_vrn")
        val legacyBase64 = Base64.getEncoder().encodeToString(
            """{"user_id":"$userId","exp":${Instant.now().epochSecond + 3600}}""".toByteArray()
        )
        val expiredJwt = Security.generateAccessToken(
            userId = userId,
            role = UserRoles.USER,
            now = Instant.now().minusSeconds(3600),
            ttlSeconds = 60
        )

        TestSupport.withTestApp(uploadDir) {
            val testTokenRes = client.get("/api/v1/profile") {
                header(HttpHeaders.Authorization, "Bearer test-token-$userId")
            }
            assertEquals(HttpStatusCode.Unauthorized, testTokenRes.status)

            val base64Res = client.get("/api/v1/profile") {
                header(HttpHeaders.Authorization, "Bearer $legacyBase64")
            }
            assertEquals(HttpStatusCode.Unauthorized, base64Res.status)

            val expiredRes = client.get("/api/v1/stats") {
                header(HttpHeaders.Authorization, "Bearer $expiredJwt")
            }
            assertEquals(HttpStatusCode.Unauthorized, expiredRes.status)
        }
    }

    @Test
    fun `admin routes enforce 401 unauthenticated 403 for USER and 200 for ADMIN`() {
        val regularUserId = TestSupport.seedUser("regular_user", role = UserRoles.USER)
        val adminUserId = TestSupport.seedUser("admin_user", role = UserRoles.ADMIN)

        val userToken = Security.generateAccessToken(regularUserId, UserRoles.USER)
        val adminToken = Security.generateAccessToken(adminUserId, UserRoles.ADMIN)

        TestSupport.withTestApp(uploadDir) {
            val noAuth = client.get("/api/v1/admin/health")
            assertEquals(HttpStatusCode.Unauthorized, noAuth.status)

            val asUser = client.get("/api/v1/admin/health") {
                header(HttpHeaders.Authorization, "Bearer $userToken")
            }
            assertEquals(HttpStatusCode.Forbidden, asUser.status)
            assertTrue(asUser.bodyAsText().contains("\"success\": false"))

            val asAdmin = client.get("/api/v1/admin/health") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, asAdmin.status)
            assertTrue(asAdmin.bodyAsText().contains("\"scope\": \"admin\""))
        }
    }

    @Test
    fun `status pages return structured json for 404 and malformed payloads`() {
        TestSupport.withTestApp(uploadDir) {
            val notFound = client.get("/api/v1/non-existent-route")
            assertEquals(HttpStatusCode.NotFound, notFound.status)
            val body = gson.fromJson(notFound.bodyAsText(), JsonObject::class.java)
            assertFalse(body["success"].asBoolean)

            val malformed = client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("{not-valid-json")
            }
            assertEquals(HttpStatusCode.BadRequest, malformed.status)
            val badBody = gson.fromJson(malformed.bodyAsText(), JsonObject::class.java)
            assertFalse(badBody["success"].asBoolean)
        }
    }
}
