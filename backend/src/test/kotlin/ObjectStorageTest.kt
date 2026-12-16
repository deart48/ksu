import config.AppConfig
import config.ForbiddenException
import config.Security
import config.UserRoles
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import repository.AvatarRepository
import storage.LocalObjectStorage
import storage.MinioObjectStorage
import storage.ObjectStorage
import storage.ObjectStorageProvider
import storage.StoredObjectStream
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.test.*

class ObjectStorageTest {

    private lateinit var uploadDir: File

    @BeforeTest
    fun setUp() {
        uploadDir = TestSupport.initTestEnvironment()
    }

    @AfterTest
    fun tearDown() {
        ObjectStorageProvider.resetToLocal()
        uploadDir.deleteRecursively()
    }

    @Test
    fun `LocalObjectStorage supports put exists get delete and blocks path traversal`() {
        val storage = LocalObjectStorage { uploadDir }
        assertEquals("local", storage.backendName())

        val key = "points/uspenskiy.png"
        assertFalse(storage.exists(key))
        assertNull(storage.getObjectStream(key))

        storage.putObject(
            key = key,
            inputStream = ByteArrayInputStream(TestSupport.VALID_PNG_BYTES),
            sizeBytes = TestSupport.VALID_PNG_BYTES.size.toLong(),
            contentType = "image/png"
        )

        assertTrue(storage.exists(key))
        assertTrue(File(uploadDir, key).exists())

        // Leading slashes or redundant uploads/ prefix normalize 1:1
        val fetched = storage.getObjectStream("/uploads/$key")
        assertNotNull(fetched)
        fetched.use { stream ->
            assertEquals("image/png", stream.contentType)
            assertEquals(TestSupport.VALID_PNG_BYTES.size.toLong(), stream.sizeBytes)
            assertContentEquals(TestSupport.VALID_PNG_BYTES, stream.inputStream.readBytes())
        }

        assertTrue(storage.deleteObject(key))
        assertFalse(storage.exists(key))
        assertFalse(storage.deleteObject(key))

        assertFailsWith<ForbiddenException> { storage.exists("../secret.txt") }
        assertFailsWith<ForbiddenException> { storage.exists("points\\..\\secret.txt") }
        assertFailsWith<ForbiddenException> { storage.exists("") }
    }

    @Test
    fun `ObjectStorageProvider selects LocalObjectStorage or MinioObjectStorage from AppConfig`() {
        AppConfig.storageBackend = "local"
        val local = ObjectStorageProvider.createFromAppConfig()
        assertTrue(local is LocalObjectStorage)
        assertEquals("local", local.backendName())

        // Missing S3 config fails cleanly
        AppConfig.storageBackend = "minio"
        AppConfig.s3Endpoint = null
        assertFailsWith<IllegalStateException> {
            ObjectStorageProvider.createFromAppConfig()
        }

        // Complete S3 config builds MinioObjectStorage
        AppConfig.s3Endpoint = "http://localhost:9000"
        AppConfig.s3Region = "us-east-1"
        AppConfig.s3Bucket = "myvoronesh-media"
        AppConfig.s3AccessKey = "minioadmin"
        AppConfig.s3SecretKey = "minioadmin_dev"
        AppConfig.s3PathStyle = true
        val minio = ObjectStorageProvider.createFromAppConfig()
        assertTrue(minio is MinioObjectStorage)
        assertEquals("minio", minio.backendName())

        AppConfig.storageBackend = "unknown-backend"
        assertFailsWith<IllegalStateException> {
            ObjectStorageProvider.createFromAppConfig()
        }
    }

    @Test
    fun `UploadRoutes and repositories stream cleanly from custom ObjectStorage without touching local disk`() {
        val objects = ConcurrentHashMap<String, Pair<String?, ByteArray>>()
        val memoryStorage = object : ObjectStorage {
            override fun backendName(): String = "in-memory-s3"

            override fun putObject(
                key: String,
                inputStream: java.io.InputStream,
                sizeBytes: Long,
                contentType: String?
            ) {
                objects[key] = contentType to inputStream.readBytes()
            }

            override fun getObjectStream(key: String): StoredObjectStream? {
                val entry = objects[key] ?: return null
                return StoredObjectStream(
                    inputStream = ByteArrayInputStream(entry.second),
                    contentType = entry.first,
                    sizeBytes = entry.second.size.toLong()
                )
            }

            override fun deleteObject(key: String): Boolean = objects.remove(key) != null

            override fun exists(key: String): Boolean = objects.containsKey(key)
        }

        ObjectStorageProvider.setForTesting(memoryStorage)
        val userId = TestSupport.seedUser("memory_storage_user")
        val token = Security.generateAccessToken(userId, UserRoles.USER)

        val avatarRes = AvatarRepository.uploadAvatar(
            userId = userId,
            fileName = "avatar.png",
            contentType = ContentType.Image.PNG,
            inputStream = ByteArrayInputStream(TestSupport.VALID_PNG_BYTES)
        )
        assertTrue(memoryStorage.exists(avatarRes.avatarUrl))
        assertFalse(File(uploadDir, avatarRes.avatarUrl).exists(), "Local disk should stay untouched when using non-local ObjectStorage")

        // Use test app without resetting AppConfig.init overwriting our test storage by re-setting inside block
        io.ktor.server.testing.testApplication {
            environment {
                config = TestSupport.testAppConfig(uploadDir)
            }
            application {
                configureApplication(initDatabase = false)
                ObjectStorageProvider.setForTesting(memoryStorage)
            }

            val getRes = client.get("/uploads/${avatarRes.avatarUrl}") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            assertEquals(HttpStatusCode.OK, getRes.status)
            assertEquals(ContentType.Image.PNG, getRes.contentType()?.withoutParameters())
            assertEquals("private, max-age=300", getRes.headers[HttpHeaders.CacheControl])
            assertContentEquals(TestSupport.VALID_PNG_BYTES, getRes.readRawBytes())
        }
    }
}
