package storage

import config.AppConfig
import config.ForbiddenException
import config.Validation
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.S3Configuration
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.HeadObjectRequest
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.model.S3Exception
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption

data class StoredObjectStream(
    val inputStream: InputStream,
    val contentType: String?,
    val sizeBytes: Long?
) : Closeable {
    override fun close() {
        inputStream.close()
    }
}

interface ObjectStorage {
    fun backendName(): String

    fun putObject(
        key: String,
        inputStream: InputStream,
        sizeBytes: Long,
        contentType: String? = null
    )

    fun getObjectStream(key: String): StoredObjectStream?

    fun deleteObject(key: String): Boolean

    fun exists(key: String): Boolean
}

object StorageKeys {
    fun normalizeAndValidate(rawKey: String): String {
        if (rawKey.isBlank() || rawKey.contains('\u0000') || rawKey.contains('\\')) {
            throw ForbiddenException("Invalid object storage key")
        }
        val normalized = AppConfig.normalizeUploadRelativePath(rawKey)
        if (normalized.isBlank()) {
            throw ForbiddenException("Invalid object storage key")
        }
        val segments = normalized.split('/')
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) {
            throw ForbiddenException("Path traversal is not allowed in object storage key")
        }
        return segments.joinToString("/")
    }

    fun guessContentType(key: String): String {
        return when (key.substringAfterLast('.', "").lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "mp3" -> "audio/mpeg"
            "ogg" -> "audio/ogg"
            "json" -> "application/json"
            else -> "application/octet-stream"
        }
    }
}

class LocalObjectStorage(
    private val baseDirProvider: () -> File = { File(AppConfig.uploadDir) }
) : ObjectStorage {

    override fun backendName(): String = "local"

    override fun putObject(
        key: String,
        inputStream: InputStream,
        sizeBytes: Long,
        contentType: String?
    ) {
        val safeKey = StorageKeys.normalizeAndValidate(key)
        val targetFile = Validation.resolveSafePath(baseDirProvider(), safeKey)
        val parentDir = targetFile.parentFile
        if (!parentDir.exists() && !parentDir.mkdirs()) {
            throw IllegalStateException("Failed to create upload directory: ${parentDir.absolutePath}")
        }

        val tempFile = File.createTempFile("obj-", ".tmp", parentDir)
        try {
            inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                    }
                }
            }
            Files.move(
                tempFile.toPath(),
                targetFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (ex: Throwable) {
            tempFile.delete()
            throw ex
        }
    }

    override fun getObjectStream(key: String): StoredObjectStream? {
        val safeKey = StorageKeys.normalizeAndValidate(key)
        val targetFile = Validation.resolveSafePath(baseDirProvider(), safeKey)
        if (!targetFile.exists() || !targetFile.isFile) {
            return null
        }
        return StoredObjectStream(
            inputStream = targetFile.inputStream().buffered(),
            contentType = StorageKeys.guessContentType(safeKey),
            sizeBytes = targetFile.length()
        )
    }

    override fun deleteObject(key: String): Boolean {
        val safeKey = StorageKeys.normalizeAndValidate(key)
        val targetFile = Validation.resolveSafePath(baseDirProvider(), safeKey)
        return targetFile.exists() && targetFile.isFile && targetFile.delete()
    }

    override fun exists(key: String): Boolean {
        val safeKey = StorageKeys.normalizeAndValidate(key)
        val targetFile = Validation.resolveSafePath(baseDirProvider(), safeKey)
        return targetFile.exists() && targetFile.isFile
    }
}

class MinioObjectStorage(
    private val endpoint: String,
    private val region: String,
    private val bucket: String,
    accessKey: String,
    secretKey: String,
    pathStyle: Boolean = true,
    private val s3ClientOverride: S3Client? = null
) : ObjectStorage, Closeable {

    private val s3Client: S3Client by lazy {
        s3ClientOverride ?: S3Client.builder()
            .httpClient(UrlConnectionHttpClient.builder().build())
            .endpointOverride(URI.create(endpoint))
            .region(Region.of(region))
            .credentialsProvider(
                StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(accessKey, secretKey)
                )
            )
            .serviceConfiguration(
                S3Configuration.builder()
                    .pathStyleAccessEnabled(pathStyle)
                    .build()
            )
            .build()
    }

    override fun backendName(): String = "minio"

    override fun putObject(
        key: String,
        inputStream: InputStream,
        sizeBytes: Long,
        contentType: String?
    ) {
        val safeKey = StorageKeys.normalizeAndValidate(key)
        val effectiveContentType = contentType ?: StorageKeys.guessContentType(safeKey)
        val request = PutObjectRequest.builder()
            .bucket(bucket)
            .key(safeKey)
            .contentType(effectiveContentType)
            .contentLength(sizeBytes)
            .build()

        inputStream.use { input ->
            s3Client.putObject(request, RequestBody.fromInputStream(input, sizeBytes))
        }
    }

    override fun getObjectStream(key: String): StoredObjectStream? {
        val safeKey = StorageKeys.normalizeAndValidate(key)
        val request = GetObjectRequest.builder()
            .bucket(bucket)
            .key(safeKey)
            .build()

        return try {
            val responseStream = s3Client.getObject(request)
            val meta = responseStream.response()
            StoredObjectStream(
                inputStream = responseStream,
                contentType = meta.contentType() ?: StorageKeys.guessContentType(safeKey),
                sizeBytes = meta.contentLength()
            )
        } catch (_: NoSuchKeyException) {
            null
        } catch (ex: S3Exception) {
            if (ex.statusCode() == 404) null else throw ex
        }
    }

    override fun deleteObject(key: String): Boolean {
        val safeKey = StorageKeys.normalizeAndValidate(key)
        val request = DeleteObjectRequest.builder()
            .bucket(bucket)
            .key(safeKey)
            .build()
        return try {
            s3Client.deleteObject(request)
            true
        } catch (_: NoSuchKeyException) {
            false
        } catch (ex: S3Exception) {
            if (ex.statusCode() == 404) false else throw ex
        }
    }

    override fun exists(key: String): Boolean {
        val safeKey = StorageKeys.normalizeAndValidate(key)
        val request = HeadObjectRequest.builder()
            .bucket(bucket)
            .key(safeKey)
            .build()
        return try {
            s3Client.headObject(request)
            true
        } catch (_: NoSuchKeyException) {
            false
        } catch (ex: S3Exception) {
            if (ex.statusCode() == 404) false else throw ex
        }
    }

    override fun close() {
        s3Client.close()
    }
}

object ObjectStorageProvider {
    @Volatile
    private var currentStorage: ObjectStorage = LocalObjectStorage { File(AppConfig.uploadDir) }

    fun get(): ObjectStorage = currentStorage

    fun initFromConfig(): ObjectStorage {
        val previous = currentStorage
        val created = createFromAppConfig()
        currentStorage = created
        if (previous !== created && previous is Closeable) {
            runCatching { previous.close() }
        }
        return created
    }

    fun createFromAppConfig(): ObjectStorage {
        return when (AppConfig.storageBackend.lowercase()) {
            "local" -> LocalObjectStorage { File(AppConfig.uploadDir) }
            "minio" -> {
                val endpoint = AppConfig.s3Endpoint?.takeIf { it.isNotBlank() }
                    ?: error("S3_ENDPOINT is required when STORAGE_BACKEND=minio")
                val bucket = AppConfig.s3Bucket.takeIf { it.isNotBlank() }
                    ?: error("S3_BUCKET is required when STORAGE_BACKEND=minio")
                val accessKey = AppConfig.s3AccessKey?.takeIf { it.isNotBlank() }
                    ?: error("S3_ACCESS_KEY is required when STORAGE_BACKEND=minio")
                val secretKey = AppConfig.s3SecretKey?.takeIf { it.isNotBlank() }
                    ?: error("S3_SECRET_KEY is required when STORAGE_BACKEND=minio")

                MinioObjectStorage(
                    endpoint = endpoint,
                    region = AppConfig.s3Region,
                    bucket = bucket,
                    accessKey = accessKey,
                    secretKey = secretKey,
                    pathStyle = AppConfig.s3PathStyle
                )
            }
            else -> error("Unsupported STORAGE_BACKEND '${AppConfig.storageBackend}'. Expected 'local' or 'minio'.")
        }
    }

    fun setForTesting(storage: ObjectStorage) {
        currentStorage = storage
    }

    fun resetToLocal() {
        val previous = currentStorage
        currentStorage = LocalObjectStorage { File(AppConfig.uploadDir) }
        if (previous is Closeable) {
            runCatching { previous.close() }
        }
    }
}
