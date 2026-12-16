package repository

import config.AppConfig
import config.ResourceNotFoundException
import config.Validation
import dto.AvatarUploadResponse
import io.ktor.http.*
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import storage.ObjectStorageProvider
import java.io.InputStream
import java.time.LocalDateTime

object AvatarRepository {

    private const val RELATIVE_AVATAR_DIR = "avatars"

    fun uploadAvatar(
        userId: String,
        fileName: String,
        contentType: ContentType? = null,
        inputStream: InputStream
    ): AvatarUploadResponse {
        Validation.requireUuid(userId, "userId")
        val extension = Validation.validateImageExtension(fileName)
        Validation.validateImageContentType(contentType)
        val mimeType = Validation.resolveImageMimeType(extension, contentType)

        val oldAvatarUrl = transaction {
            val row = Users
                .select(Users.id, Users.avatarUrl)
                .where { Users.id eq userId }
                .singleOrNull()
                ?: throw ResourceNotFoundException("User not found")
            row[Users.avatarUrl]
        }

        val storage = ObjectStorageProvider.get()
        val relativePath = "$RELATIVE_AVATAR_DIR/$userId.$extension"
        val stagedFile = Validation.streamImageToTempFile(
            inputStream = inputStream,
            maxBytes = AppConfig.maxAvatarSizeBytes
        )

        try {
            stagedFile.inputStream().use { fileStream ->
                storage.putObject(
                    key = relativePath,
                    inputStream = fileStream,
                    sizeBytes = stagedFile.length(),
                    contentType = mimeType
                )
            }
        } finally {
            stagedFile.delete()
        }

        try {
            transaction {
                Users.update({ Users.id eq userId }) {
                    it[avatarUrl] = relativePath
                    it[updatedAt] = LocalDateTime.now()
                }
            }
        } catch (ex: Throwable) {
            runCatching { storage.deleteObject(relativePath) }
            throw ex
        }

        if (oldAvatarUrl != null && oldAvatarUrl != relativePath) {
            runCatching { storage.deleteObject(oldAvatarUrl) }
        }

        return AvatarUploadResponse(
            avatarUrl = relativePath,
            fullUrl = AppConfig.buildUploadUrl(relativePath, cacheBuster = true) ?: relativePath
        )
    }

    fun deleteAvatar(userId: String): Boolean {
        Validation.requireUuid(userId, "userId")

        val oldAvatarUrl = transaction {
            val existing = Users
                .select(Users.avatarUrl)
                .where { Users.id eq userId }
                .singleOrNull()
                ?.get(Users.avatarUrl)

            Users.update({ Users.id eq userId }) {
                it[avatarUrl] = null
                it[updatedAt] = LocalDateTime.now()
            }
            existing
        }

        if (oldAvatarUrl != null) {
            runCatching { ObjectStorageProvider.get().deleteObject(oldAvatarUrl) }
        }
        return true
    }
}
