package config

import io.ktor.http.*
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

object Validation {
    private val UUID_REGEX =
        Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

    // Seeded Voronezh POI legacy slugs from MyVoronesh.sql (e.g. arch_1..arch_12, park_1..park_8, art_1..5, mus_1..5)
    private val LEGACY_POINT_ID_REGEX = Regex("^(arch|art|mus|park)_[0-9]{1,3}$")

    // Collection/quest slug IDs (e.g. architecture, street_art)
    private val COLLECTION_ID_REGEX = Regex("^[a-zA-Z0-9_-]{1,50}$")

    private val ALLOWED_IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif")
    private val ALLOWED_IMAGE_CONTENT_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
        "image/gif"
    )

    fun isValidUuid(value: String?): Boolean {
        if (value.isNullOrBlank() || !UUID_REGEX.matches(value)) return false
        return try {
            UUID.fromString(value)
            true
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    fun requireUuid(value: String?, fieldName: String): String {
        if (!isValidUuid(value)) {
            throw ValidationException("Invalid $fieldName: must be a valid UUID")
        }
        return value!!
    }

    /**
     * Validates a POI identifier: accepts strict canonical UUIDs and the seeded legacy POI slugs
     * (`arch_1`, `art_1`, `mus_1`, `park_1`, ...), rejecting arbitrary strings or path traversal payloads.
     */
    fun requirePointId(value: String?, fieldName: String = "pointId"): String {
        if (value.isNullOrBlank()) {
            throw ValidationException("Invalid $fieldName: must not be blank")
        }
        if (isValidUuid(value) || LEGACY_POINT_ID_REGEX.matches(value)) {
            return value
        }
        throw ValidationException("Invalid $fieldName: must be a valid UUID")
    }

    fun requireCollectionId(value: String?, fieldName: String = "questId"): String {
        if (value.isNullOrBlank() || !COLLECTION_ID_REGEX.matches(value)) {
            throw ValidationException("Invalid $fieldName")
        }
        return value
    }

    fun requireTagId(value: String?, fieldName: String = "tagId"): String {
        if (value.isNullOrBlank() || !COLLECTION_ID_REGEX.matches(value)) {
            throw ValidationException("Invalid $fieldName")
        }
        return value
    }

    fun validateImageExtension(fileName: String?): String {
        val cleanName = fileName?.trim().orEmpty()
        val ext = cleanName.substringAfterLast('.', "").lowercase()
        if (ext !in ALLOWED_IMAGE_EXTENSIONS) {
            throw ValidationException(
                "Unsupported file type. Allowed image extensions: ${ALLOWED_IMAGE_EXTENSIONS.joinToString(", ")}"
            )
        }
        return ext
    }

    fun validateImageContentType(contentType: ContentType?) {
        if (contentType == null) return
        val mime = "${contentType.contentType}/${contentType.contentSubtype}".lowercase()
        if (mime == "application/octet-stream") return
        if (mime !in ALLOWED_IMAGE_CONTENT_TYPES) {
            throw ValidationException("Unsupported Content-Type '$mime'. Only image uploads are allowed")
        }
    }

    fun resolveImageMimeType(extension: String, contentType: ContentType? = null): String {
        if (contentType != null) {
            val mime = "${contentType.contentType}/${contentType.contentSubtype}".lowercase()
            if (mime in ALLOWED_IMAGE_CONTENT_TYPES) {
                return if (mime == "image/jpg") "image/jpeg" else mime
            }
        }
        return when (extension.lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            else -> "application/octet-stream"
        }
    }

    /**
     * Resolves [relativePath] under [baseDir] and verifies canonical path containment
     * to prevent directory traversal (`../`, symlinks, null bytes, backslash tricks).
     */
    fun resolveSafePath(baseDir: File, relativePath: String): File {
        if (relativePath.isBlank() ||
            relativePath.contains('\u0000') ||
            relativePath.contains('\\')
        ) {
            throw ForbiddenException("Invalid file path")
        }

        val segments = relativePath.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty() || segments.any { it == "." || it == ".." }) {
            throw ForbiddenException("Path traversal is not allowed")
        }

        val canonicalBase = baseDir.canonicalFile
        val resolved = File(canonicalBase, segments.joinToString(File.separator)).canonicalFile
        if (!resolved.toPath().startsWith(canonicalBase.toPath()) || resolved == canonicalBase) {
            throw ForbiddenException("Access denied")
        }
        return resolved
    }

    /**
     * Streams an image upload into a temporary file with a strict byte cap and magic-byte verification.
     * Caller owns deleting the returned file.
     */
    fun streamImageToTempFile(
        inputStream: InputStream,
        maxBytes: Long
    ): File {
        val tempFile = File.createTempFile("upload-stage-", ".tmp")
        var totalBytes = 0L
        val header = ByteArray(12)
        var headerRead = 0

        try {
            FileOutputStream(tempFile).use { out ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = inputStream.read(buffer)
                    if (read == -1) break

                    totalBytes += read
                    if (totalBytes > maxBytes) {
                        throw PayloadTooLargeException("File exceeds maximum allowed size of $maxBytes bytes")
                    }

                    if (headerRead < header.size) {
                        val toCopy = minOf(read, header.size - headerRead)
                        System.arraycopy(buffer, 0, header, headerRead, toCopy)
                        headerRead += toCopy
                    }

                    out.write(buffer, 0, read)
                }
            }

            if (totalBytes == 0L) {
                throw ValidationException("Uploaded file is empty")
            }

            if (!isAllowedImageMagicBytes(header, headerRead)) {
                throw ValidationException("File content does not match a valid image format (JPEG, PNG, GIF, or WebP)")
            }

            return tempFile
        } catch (ex: Throwable) {
            tempFile.delete()
            throw ex
        }
    }

    /**
     * Streams an image upload directly to disk with a strict byte cap and magic-byte verification.
     * Avoids buffering full files in memory via `readBytes()`.
     */
    fun streamImageToFile(
        inputStream: InputStream,
        baseDir: File,
        relativeTargetPath: String,
        maxBytes: Long
    ): File {
        val targetFile = resolveSafePath(baseDir, relativeTargetPath)
        val parentDir = targetFile.parentFile
        if (!parentDir.exists() && !parentDir.mkdirs()) {
            throw IllegalStateException("Failed to create upload directory")
        }

        val tempFile = streamImageToTempFile(inputStream, maxBytes)
        try {
            Files.move(
                tempFile.toPath(),
                targetFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING
            )
            return targetFile
        } catch (ex: Throwable) {
            tempFile.delete()
            throw ex
        }
    }

    fun isAllowedImageMagicBytes(header: ByteArray, length: Int): Boolean {
        if (length < 4) return false

        // JPEG: FF D8 FF
        if (header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()) {
            return true
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (length >= 8 &&
            header[0] == 0x89.toByte() &&
            header[1] == 0x50.toByte() &&
            header[2] == 0x4E.toByte() &&
            header[3] == 0x47.toByte() &&
            header[4] == 0x0D.toByte() &&
            header[5] == 0x0A.toByte() &&
            header[6] == 0x1A.toByte() &&
            header[7] == 0x0A.toByte()
        ) {
            return true
        }
        // GIF: GIF87a / GIF89a
        if (length >= 6 &&
            header[0] == 'G'.code.toByte() &&
            header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() &&
            header[3] == '8'.code.toByte() &&
            (header[4] == '7'.code.toByte() || header[4] == '9'.code.toByte()) &&
            header[5] == 'a'.code.toByte()
        ) {
            return true
        }
        // WebP: RIFF....WEBP
        if (length >= 12 &&
            header[0] == 'R'.code.toByte() &&
            header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() &&
            header[3] == 'F'.code.toByte() &&
            header[8] == 'W'.code.toByte() &&
            header[9] == 'E'.code.toByte() &&
            header[10] == 'B'.code.toByte() &&
            header[11] == 'P'.code.toByte()
        ) {
            return true
        }
        return false
    }
}
