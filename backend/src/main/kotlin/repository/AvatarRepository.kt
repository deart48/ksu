package repository

import config.AppConfig
import config.ResourceNotFoundException
import config.Validation
import dto.AvatarUploadResponse
import io.ktor.http.*
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.io.File
import java.io.InputStream
import java.time.LocalDateTime

object AvatarRepository {

    private const val RELATIVE_AVATAR_DIR = "avatars"
    private val uploadRoot get() = File(AppConfig.uploadDir)

    fun uploadAvatar(
        userId: String,
        fileName: String,
        contentType: ContentType? = null,
        inputStream: InputStream
    ): AvatarUploadResponse {
        Validation.requireUuid(userId, "userId")
        val extension = Validation.validateImageExtension(fileName)
        Validation.validateImageContentType(contentType)

        val oldAvatarUrl = transaction {
            val row = Users
                .select(Users.id, Users.avatarUrl)
                .where { Users.id eq userId }
                .singleOrNull()
                ?: throw ResourceNotFoundException("User not found")
            row[Users.avatarUrl]
        }

        val relativePath = "$RELATIVE_AVATAR_DIR/$userId.$extension"
        val savedFile = Validation.streamImageToFile(
            inputStream = inputStream,
            baseDir = uploadRoot,
            relativeTargetPath = relativePath,
            maxBytes = AppConfig.maxAvatarSizeBytes
        )

        try {
            transaction {
                Users.update({ Users.id eq userId }) {
                    it[avatarUrl] = relativePath
                    it[updatedAt] = LocalDateTime.now()
                }
            }
        } catch (ex: Throwable) {
            savedFile.delete()
            throw ex
        }

        if (oldAvatarUrl != null && oldAvatarUrl != relativePath) {
            runCatching {
                val oldFile = Validation.resolveSafePath(uploadRoot, oldAvatarUrl)
                if (oldFile.exists() && oldFile.isFile) {
                    oldFile.delete()
                }
            }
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
            runCatching {
                val oldFile = Validation.resolveSafePath(uploadRoot, oldAvatarUrl)
                if (oldFile.exists() && oldFile.isFile) {
                    oldFile.delete()
                }
            }
        }
        return true
    }
}
