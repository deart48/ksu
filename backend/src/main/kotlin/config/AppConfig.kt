package config

import io.ktor.server.application.*
import storage.ObjectStorageProvider
import java.io.File

object AppConfig {
    private const val DEFAULT_DEV_JWT_SECRET = "dev-only-jwt-secret-change-in-production-min-32-chars"

    @Volatile
    var baseUrl: String = "http://10.0.2.2:8080"

    @Volatile
    var uploadDir: String = File(System.getProperty("user.dir"), "uploads").absolutePath

    @Volatile
    var maxPhotoSizeBytes: Long = 10L * 1024 * 1024 // 10 MiB

    @Volatile
    var maxAvatarSizeBytes: Long = 5L * 1024 * 1024 // 5 MiB

    @Volatile
    var jwtSecret: String = DEFAULT_DEV_JWT_SECRET

    @Volatile
    var jwtIssuer: String = "myvoronesh-api"

    @Volatile
    var jwtAudience: String = "myvoronesh-clients"

    @Volatile
    var jwtRealm: String = "MyVoronesh API"

    @Volatile
    var jwtAccessTtlMinutes: Long = 15L

    @Volatile
    var jwtRefreshTtlDays: Long = 30L

    @Volatile
    var storageBackend: String = "local"

    @Volatile
    var s3Endpoint: String? = null

    @Volatile
    var s3Region: String = "us-east-1"

    @Volatile
    var s3Bucket: String = "myvoronesh-media"

    @Volatile
    var s3AccessKey: String? = null

    @Volatile
    var s3SecretKey: String? = null

    @Volatile
    var s3PathStyle: Boolean = true

    @Volatile
    var corsAllowedOrigins: List<String> = emptyList()

    fun init(application: Application) {
        val cfg = application.environment.config

        baseUrl = (System.getenv("BASE_URL")
            ?: cfg.propertyOrNull("app.baseUrl")?.getString()
            ?: "http://10.0.2.2:8080").trimEnd('/')

        val rawUploadDir = System.getenv("UPLOAD_DIR")
            ?: cfg.propertyOrNull("app.uploadDir")?.getString()
            ?: File(System.getProperty("user.dir"), "uploads").absolutePath
        uploadDir = File(rawUploadDir).canonicalPath

        maxPhotoSizeBytes = System.getenv("MAX_PHOTO_SIZE_BYTES")?.toLongOrNull()
            ?: cfg.propertyOrNull("app.maxPhotoSizeBytes")?.getString()?.toLongOrNull()
            ?: (10L * 1024 * 1024)

        maxAvatarSizeBytes = System.getenv("MAX_AVATAR_SIZE_BYTES")?.toLongOrNull()
            ?: cfg.propertyOrNull("app.maxAvatarSizeBytes")?.getString()?.toLongOrNull()
            ?: (5L * 1024 * 1024)

        val envSecret = System.getenv("JWT_SECRET")?.takeIf { it.isNotBlank() }
        val confSecret = cfg.propertyOrNull("jwt.secret")?.getString()?.takeIf { it.isNotBlank() }
        jwtSecret = envSecret ?: confSecret ?: DEFAULT_DEV_JWT_SECRET

        if (jwtSecret == DEFAULT_DEV_JWT_SECRET) {
            application.environment.log.warn(
                "Using dev-only fallback JWT_SECRET. Set JWT_SECRET environment variable in production!"
            )
        } else if (jwtSecret.toByteArray(Charsets.UTF_8).size < 32) {
            application.environment.log.warn(
                "Configured JWT_SECRET is shorter than 32 bytes; use a >=256-bit random secret in production."
            )
        }

        jwtIssuer = System.getenv("JWT_ISSUER")?.takeIf { it.isNotBlank() }
            ?: cfg.propertyOrNull("jwt.issuer")?.getString()?.takeIf { it.isNotBlank() }
            ?: "myvoronesh-api"

        jwtAudience = System.getenv("JWT_AUDIENCE")?.takeIf { it.isNotBlank() }
            ?: cfg.propertyOrNull("jwt.audience")?.getString()?.takeIf { it.isNotBlank() }
            ?: "myvoronesh-clients"

        jwtRealm = cfg.propertyOrNull("jwt.realm")?.getString()?.takeIf { it.isNotBlank() }
            ?: "MyVoronesh API"

        jwtAccessTtlMinutes = System.getenv("JWT_ACCESS_TTL_MIN")?.toLongOrNull()
            ?: cfg.propertyOrNull("jwt.accessTtlMin")?.getString()?.toLongOrNull()
            ?: 15L

        jwtRefreshTtlDays = System.getenv("JWT_REFRESH_TTL_DAYS")?.toLongOrNull()
            ?: cfg.propertyOrNull("jwt.refreshTtlDays")?.getString()?.toLongOrNull()
            ?: 30L

        storageBackend = (System.getenv("STORAGE_BACKEND")
            ?: cfg.propertyOrNull("storage.backend")?.getString()
            ?: "local").trim().lowercase()

        s3Endpoint = System.getenv("S3_ENDPOINT")?.takeIf { it.isNotBlank() }
            ?: cfg.propertyOrNull("storage.s3.endpoint")?.getString()?.takeIf { it.isNotBlank() }

        s3Region = System.getenv("S3_REGION")?.takeIf { it.isNotBlank() }
            ?: cfg.propertyOrNull("storage.s3.region")?.getString()?.takeIf { it.isNotBlank() }
            ?: "us-east-1"

        s3Bucket = System.getenv("S3_BUCKET")?.takeIf { it.isNotBlank() }
            ?: cfg.propertyOrNull("storage.s3.bucket")?.getString()?.takeIf { it.isNotBlank() }
            ?: "myvoronesh-media"

        s3AccessKey = System.getenv("S3_ACCESS_KEY")?.takeIf { it.isNotBlank() }
            ?: cfg.propertyOrNull("storage.s3.accessKey")?.getString()?.takeIf { it.isNotBlank() }

        s3SecretKey = System.getenv("S3_SECRET_KEY")?.takeIf { it.isNotBlank() }
            ?: cfg.propertyOrNull("storage.s3.secretKey")?.getString()?.takeIf { it.isNotBlank() }

        s3PathStyle = (System.getenv("S3_PATH_STYLE")
            ?: cfg.propertyOrNull("storage.s3.pathStyle")?.getString()
            ?: "true").toBooleanStrictOrNull() ?: true

        val rawOrigins = System.getenv("CORS_ALLOWED_ORIGINS")?.takeIf { it.isNotBlank() }
            ?: cfg.propertyOrNull("app.corsAllowedOrigins")?.getString()?.takeIf { it.isNotBlank() }
        corsAllowedOrigins = rawOrigins
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

        ObjectStorageProvider.initFromConfig()

        application.environment.log.info(
            "AppConfig initialized: baseUrl={}, uploadDir={}, storageBackend={}, jwtIssuer={}, accessTtlMin={}, refreshTtlDays={}",
            baseUrl, uploadDir, storageBackend, jwtIssuer, jwtAccessTtlMinutes, jwtRefreshTtlDays
        )
    }

    /**
     * Normalizes a relative media path into a public URL without duplicating `/uploads/`.
     * Handles both `points/foo.jpg` and legacy `uploads/points/foo.jpg` (or `/uploads/...`).
     */
    fun buildUploadUrl(relativePath: String?, cacheBuster: Boolean = false): String? {
        if (relativePath.isNullOrBlank()) return null
        val trimmed = relativePath.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }
        val normalized = normalizeUploadRelativePath(trimmed)
        if (normalized.isEmpty()) return null
        val url = "${baseUrl.trimEnd('/')}/uploads/$normalized"
        return if (cacheBuster) "$url?t=${System.currentTimeMillis()}" else url
    }

    fun normalizeUploadRelativePath(path: String): String {
        var result = path.trim().replace('\\', '/')
        while (result.startsWith("/")) {
            result = result.removePrefix("/")
        }
        while (result.startsWith("uploads/", ignoreCase = true)) {
            result = result.substring("uploads/".length)
        }
        while (result.startsWith("/")) {
            result = result.removePrefix("/")
        }
        return result
    }
}
