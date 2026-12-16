package routes

import config.*
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import repository.PhotoRepository
import storage.ObjectStorageProvider

private val ALLOWED_UPLOAD_CATEGORIES = setOf("photos", "avatars", "points", "quests", "achievements")

/**
 * Authenticated media endpoint replacing insecure `staticFiles("/uploads", ...)`.
 * Enforces:
 *  - JWT authentication (caller must already be inside `authenticate(Security.JWT_AUTH_NAME)`)
 *  - Strict canonical path containment (prevents `../`, encoded `%2e%2e`, backslash & symlink escapes)
 *  - Category allowlist (`photos`, `avatars`, `points`, `quests`, `achievements`)
 *  - Owner / `is_public` / `ADMIN` access control on `photos/...`
 *  - Streams objects from the configured [storage.ObjectStorage] backend (`local` or `minio`)
 */
fun Route.uploadRoutes() {
    get("/uploads/{path...}") {
        val callerUserId = call.requireUserId()
        val callerRole = call.authenticatedUserRole()

        // Guard against encoded traversal in the raw URI before Ktor decodes segments
        val rawUri = call.request.uri.substringBefore('?')
        if (rawUri.contains("..") ||
            rawUri.contains("%2e", ignoreCase = true) ||
            rawUri.contains("%2f..", ignoreCase = true) ||
            rawUri.contains("%5c", ignoreCase = true) ||
            rawUri.contains('\\')
        ) {
            throw ForbiddenException("Path traversal is not allowed")
        }

        val segments = call.parameters.getAll("path")
            ?.filter { it.isNotEmpty() }
            ?: throw ValidationException("File path is required")

        if (segments.size < 2 || segments.any { it == "." || it == ".." || it.contains('/') || it.contains('\\') }) {
            throw ForbiddenException("Invalid file path")
        }

        val category = segments.first().lowercase()
        if (category !in ALLOWED_UPLOAD_CATEGORIES) {
            throw ForbiddenException("Access to media category '$category' is forbidden")
        }

        val relativePath = segments.joinToString("/")

        if (category == "photos") {
            val accessRecord = PhotoRepository.findPhotoAccessByUrl(relativePath)
                ?: throw ResourceNotFoundException("Photo not found")

            val isAdmin = callerRole == UserRoles.ADMIN
            val isOwner = accessRecord.ownerUserId == callerUserId
            if (!isAdmin && !isOwner && !accessRecord.isPublic) {
                throw ForbiddenException("You do not have permission to view this private photo")
            }
        }

        val storedObject = ObjectStorageProvider.get().getObjectStream(relativePath)
            ?: throw ResourceNotFoundException("File not found")

        try {
            val contentType = storedObject.contentType
                ?.let { runCatching { ContentType.parse(it) }.getOrNull() }
                ?: ContentType.defaultForFilePath(relativePath)
            val cacheControl = if (category == "avatars") {
                "private, max-age=300"
            } else {
                "private, max-age=86400"
            }
            call.response.header(HttpHeaders.CacheControl, cacheControl)
            storedObject.sizeBytes?.let { size ->
                call.response.header(HttpHeaders.ContentLength, size.toString())
            }
            call.respondOutputStream(contentType = contentType, status = HttpStatusCode.OK) {
                storedObject.inputStream.use { input ->
                    input.copyTo(this)
                }
            }
        } catch (ex: Throwable) {
            runCatching { storedObject.close() }
            throw ex
        }
    }
}
