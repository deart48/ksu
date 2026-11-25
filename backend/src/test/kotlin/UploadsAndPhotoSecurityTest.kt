import config.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import repository.AvatarRepository
import repository.PhotoRepository
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.test.*

class UploadsAndPhotoSecurityTest {

    private lateinit var uploadDir: File

    @BeforeTest
    fun setUp() {
        uploadDir = TestSupport.initTestEnvironment()
        TestSupport.seedCollection("architecture", "Архитектура", orderIndex = 1)
        TestSupport.seedPoi("arch_1", "architecture", "Успенский храм")
    }

    @AfterTest
    fun tearDown() {
        uploadDir.deleteRecursively()
    }

    @Test
    fun `uploads require authentication and enforce is_public owner and admin checks`() {
        val ownerId = TestSupport.seedUser("photo_owner", role = UserRoles.USER)
        val otherUserId = TestSupport.seedUser("other_user", role = UserRoles.USER)
        val adminId = TestSupport.seedUser("photo_admin", role = UserRoles.ADMIN)

        val ownerToken = Security.generateAccessToken(ownerId, UserRoles.USER)
        val otherToken = Security.generateAccessToken(otherUserId, UserRoles.USER)
        val adminToken = Security.generateAccessToken(adminId, UserRoles.ADMIN)

        val privatePhoto = PhotoRepository.uploadPhoto(
            userId = ownerId,
            pointId = "arch_1",
            description = "Private shot",
            fileName = "private.png",
            contentType = ContentType.Image.PNG,
            inputStream = ByteArrayInputStream(TestSupport.VALID_PNG_BYTES),
            isPublic = false
        )

        val publicPhoto = PhotoRepository.uploadPhoto(
            userId = ownerId,
            pointId = "arch_1",
            description = "Public shot",
            fileName = "public.png",
            contentType = ContentType.Image.PNG,
            inputStream = ByteArrayInputStream(TestSupport.VALID_PNG_BYTES),
            isPublic = true
        )

        TestSupport.withTestApp(uploadDir) {
            // Unauthenticated access blocked
            val unauth = client.get("/uploads/${privatePhoto.photoUrl}")
            assertEquals(HttpStatusCode.Unauthorized, unauth.status)

            // Private photo: owner -> 200, other user -> 403, admin -> 200
            val ownerRes = client.get("/uploads/${privatePhoto.photoUrl}") {
                header(HttpHeaders.Authorization, "Bearer $ownerToken")
            }
            assertEquals(HttpStatusCode.OK, ownerRes.status)
            assertContentEquals(TestSupport.VALID_PNG_BYTES, ownerRes.readRawBytes())

            val otherPrivateRes = client.get("/uploads/${privatePhoto.photoUrl}") {
                header(HttpHeaders.Authorization, "Bearer $otherToken")
            }
            assertEquals(HttpStatusCode.Forbidden, otherPrivateRes.status)

            val adminPrivateRes = client.get("/api/v1/uploads/${privatePhoto.photoUrl}") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }
            assertEquals(HttpStatusCode.OK, adminPrivateRes.status)

            // Public photo: another authenticated user -> 200
            val otherPublicRes = client.get("/uploads/${publicPhoto.photoUrl}") {
                header(HttpHeaders.Authorization, "Bearer $otherToken")
            }
            assertEquals(HttpStatusCode.OK, otherPublicRes.status)
        }
    }

    @Test
    fun `path traversal attempts are blocked on uploads endpoint and resolver`() {
        val userId = TestSupport.seedUser("traversal_tester")
        val token = Security.generateAccessToken(userId, UserRoles.USER)

        // Create a secret file outside uploadDir
        val outsideSecret = File(uploadDir.parentFile, "ksu-outside-secret.txt")
        outsideSecret.writeText("TOP_SECRET")

        try {
            assertFailsWith<ForbiddenException> {
                Validation.resolveSafePath(uploadDir, "../ksu-outside-secret.txt")
            }
            assertFailsWith<ForbiddenException> {
                Validation.resolveSafePath(uploadDir, "photos/../../etc/passwd")
            }
            assertFailsWith<ForbiddenException> {
                Validation.resolveSafePath(uploadDir, "photos\\..\\secret.txt")
            }

            TestSupport.withTestApp(uploadDir) {
                val encodedTraversal = client.get("/uploads/photos/%2e%2e/%2e%2e/ksu-outside-secret.txt") {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                assertEquals(HttpStatusCode.Forbidden, encodedTraversal.status)

                val disallowedCategory = client.get("/uploads/private_dir/file.png") {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                assertEquals(HttpStatusCode.Forbidden, disallowedCategory.status)
            }
        } finally {
            outsideSecret.delete()
        }
    }

    @Test
    fun `strict uuid validation file type checks and streaming size limits are enforced`() {
        val userId = TestSupport.seedUser("upload_user")
        val token = Security.generateAccessToken(userId, UserRoles.USER)

        // Invalid UUID on userId / photoId / pointId
        assertFailsWith<ValidationException> {
            PhotoRepository.uploadPhoto(
                userId = "../evil-user",
                pointId = "arch_1",
                description = null,
                fileName = "ok.png",
                inputStream = ByteArrayInputStream(TestSupport.VALID_PNG_BYTES)
            )
        }
        assertFailsWith<ValidationException> {
            PhotoRepository.deletePhoto(userId = userId, photoId = "not-a-uuid")
        }
        assertFailsWith<ValidationException> {
            AvatarRepository.uploadAvatar(
                userId = "../../etc",
                fileName = "avatar.png",
                inputStream = ByteArrayInputStream(TestSupport.VALID_PNG_BYTES)
            )
        }

        // Disallowed file extension (.svg / .exe)
        assertFailsWith<ValidationException> {
            PhotoRepository.uploadPhoto(
                userId = userId,
                pointId = "arch_1",
                description = null,
                fileName = "malware.exe",
                inputStream = ByteArrayInputStream(TestSupport.VALID_PNG_BYTES)
            )
        }

        // Fake image extension with non-image content (fails magic-byte check)
        assertFailsWith<ValidationException> {
            PhotoRepository.uploadPhoto(
                userId = userId,
                pointId = "arch_1",
                description = null,
                fileName = "fake.jpg",
                inputStream = ByteArrayInputStream("<html>not a jpeg</html>".toByteArray())
            )
        }

        // Streaming size limit enforcement (413 Payload Too Large)
        AppConfig.maxPhotoSizeBytes = 100L
        val oversizedPng = TestSupport.VALID_PNG_BYTES + ByteArray(200) { 0x01 }
        assertFailsWith<PayloadTooLargeException> {
            PhotoRepository.uploadPhoto(
                userId = userId,
                pointId = "arch_1",
                description = null,
                fileName = "too_big.png",
                inputStream = ByteArrayInputStream(oversizedPng)
            )
        }

        // HTTP multipart upload returns 413 for oversized file and 400 for invalid photoId on DELETE
        TestSupport.withTestApp(uploadDir) {
            val oversizedRes = client.submitFormWithBinaryData(
                url = "/api/v1/photos",
                formData = formData {
                    append("point_id", "arch_1")
                    append("description", "Too big")
                    append("photo", oversizedPng, Headers.build {
                        append(HttpHeaders.ContentType, "image/png")
                        append(HttpHeaders.ContentDisposition, "filename=\"big.png\"")
                    })
                }
            ) {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            assertEquals(HttpStatusCode.PayloadTooLarge, oversizedRes.status)

            val badDeleteId = client.delete("/api/v1/photos/not-a-valid-uuid") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            assertEquals(HttpStatusCode.BadRequest, badDeleteId.status)
        }
    }

    @Test
    fun `valid multipart photo and avatar uploads succeed and serve safely`() {
        val userId = TestSupport.seedUser("happy_uploader")
        val token = Security.generateAccessToken(userId, UserRoles.USER)

        TestSupport.withTestApp(uploadDir) {
            val photoRes = client.submitFormWithBinaryData(
                url = "/api/v1/photos",
                formData = formData {
                    append("photo", TestSupport.VALID_PNG_BYTES, Headers.build {
                        append(HttpHeaders.ContentType, "image/png")
                        append(HttpHeaders.ContentDisposition, "filename=\"voronezh.png\"")
                    })
                    append("point_id", "arch_1")
                    append("description", "Nice shot")
                    append("is_public", "true")
                }
            ) {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            assertEquals(HttpStatusCode.Created, photoRes.status)
            assertTrue(photoRes.bodyAsText().contains("\"success\": true"))

            val avatarRes = client.submitFormWithBinaryData(
                url = "/api/v1/profile/avatar",
                formData = formData {
                    append("avatar", TestSupport.VALID_PNG_BYTES, Headers.build {
                        append(HttpHeaders.ContentType, "image/png")
                        append(HttpHeaders.ContentDisposition, "filename=\"me.png\"")
                    })
                }
            ) {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            assertEquals(HttpStatusCode.OK, avatarRes.status)
            assertTrue(avatarRes.bodyAsText().contains("avatars/$userId.png"))

            val fetchAvatar = client.get("/uploads/avatars/$userId.png") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            assertEquals(HttpStatusCode.OK, fetchAvatar.status)
            assertContentEquals(TestSupport.VALID_PNG_BYTES, fetchAvatar.readRawBytes())
        }
    }
}
