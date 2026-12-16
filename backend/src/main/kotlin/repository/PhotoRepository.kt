package repository

import config.AppConfig
import config.ResourceNotFoundException
import config.Validation
import dto.*
import io.ktor.http.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.javatime.CurrentDateTime
import org.jetbrains.exposed.sql.javatime.datetime
import org.jetbrains.exposed.sql.transactions.transaction
import storage.ObjectStorageProvider
import java.awt.Image
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.imageio.ImageIO

object UserPhotos : Table("user_photos") {
    val id = varchar("id", 36)
    val userId = varchar("user_id", 36)
    val pointId = varchar("point_id", 36)
    val photoUrl = varchar("photo_url", 255)
    val thumbnailUrl = varchar("thumbnail_url", 255).nullable()
    val description = text("description").nullable()
    val isPublic = bool("is_public").default(false)
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(id)
}

object PhotoLikes : Table("photo_likes") {
    val photoId = varchar("photo_id", 36)
    val userId = varchar("user_id", 36)
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(photoId, userId)
}

data class PhotoAccessRecord(
    val id: String,
    val ownerUserId: String,
    val isPublic: Boolean
)

object PhotoRepository {

    private const val RELATIVE_PHOTO_DIR = "photos"
    private const val RELATIVE_THUMB_DIR = "photos/thumbs"
    private const val THUMB_MAX_DIMENSION = 320

    fun uploadPhoto(
        userId: String,
        pointId: String,
        description: String?,
        fileName: String,
        contentType: ContentType? = null,
        inputStream: InputStream,
        isPublic: Boolean = false
    ): PhotoUploadResponse {
        Validation.requireUuid(userId, "userId")
        Validation.requirePointId(pointId, "pointId")
        val extension = Validation.validateImageExtension(fileName)
        Validation.validateImageContentType(contentType)
        val mimeType = Validation.resolveImageMimeType(extension, contentType)

        val poiExists = transaction {
            Pois.select(Pois.id).where { Pois.id eq pointId }.any()
        }
        if (!poiExists) {
            throw ResourceNotFoundException("Point '$pointId' not found")
        }

        val storage = ObjectStorageProvider.get()
        val photoId = UUID.randomUUID().toString()
        val relativePath = "$RELATIVE_PHOTO_DIR/$userId/$photoId.$extension"
        val thumbExt = if (extension == "png") "png" else "jpg"
        val thumbMimeType = if (thumbExt == "png") "image/png" else "image/jpeg"
        val relativeThumbPath = "$RELATIVE_THUMB_DIR/$userId/$photoId.$thumbExt"

        val stagedFile = Validation.streamImageToTempFile(
            inputStream = inputStream,
            maxBytes = AppConfig.maxPhotoSizeBytes
        )

        var storedThumbPath: String? = null
        try {
            stagedFile.inputStream().use { fileStream ->
                storage.putObject(
                    key = relativePath,
                    inputStream = fileStream,
                    sizeBytes = stagedFile.length(),
                    contentType = mimeType
                )
            }

            val thumbBytes = generateThumbnailBytesSafely(stagedFile, thumbExt)
            if (thumbBytes != null) {
                storage.putObject(
                    key = relativeThumbPath,
                    inputStream = ByteArrayInputStream(thumbBytes),
                    sizeBytes = thumbBytes.size.toLong(),
                    contentType = thumbMimeType
                )
                storedThumbPath = relativeThumbPath
            }
        } catch (ex: Throwable) {
            runCatching { storage.deleteObject(relativePath) }
            runCatching { storage.deleteObject(relativeThumbPath) }
            throw ex
        } finally {
            stagedFile.delete()
        }

        try {
            transaction {
                val now = LocalDateTime.now()
                UserPhotos.insert {
                    it[id] = photoId
                    it[UserPhotos.userId] = userId
                    it[UserPhotos.pointId] = pointId
                    it[photoUrl] = relativePath
                    it[thumbnailUrl] = storedThumbPath
                    it[UserPhotos.description] = description
                    it[UserPhotos.isPublic] = isPublic
                    it[createdAt] = now
                }
                AchievementRepository.evaluateAndGetInTx(userId, now)
            }
        } catch (ex: Throwable) {
            runCatching { storage.deleteObject(relativePath) }
            if (storedThumbPath != null) {
                runCatching { storage.deleteObject(storedThumbPath) }
            }
            throw ex
        }

        return PhotoUploadResponse(
            id = photoId,
            photoUrl = relativePath,
            fullUrl = AppConfig.buildUploadUrl(relativePath) ?: relativePath,
            description = description,
            pointId = pointId,
            isPublic = isPublic,
            thumbnailUrl = storedThumbPath,
            thumbnailFullUrl = AppConfig.buildUploadUrl(storedThumbPath)
        )
    }

    fun getPointPhotos(userId: String, pointId: String): List<PhotoDto> {
        Validation.requireUuid(userId, "userId")
        Validation.requirePointId(pointId, "pointId")

        return transaction {
            val rows = UserPhotos
                .selectAll()
                .where {
                    (UserPhotos.pointId eq pointId) and (UserPhotos.userId eq userId)
                }
                .orderBy(UserPhotos.createdAt to SortOrder.DESC)
                .toList()

            val photoIds = rows.map { it[UserPhotos.id] }
            val likeCounts = fetchLikeCountsInTx(photoIds)
            val likedByMe = fetchLikedPhotoIdsInTx(userId, photoIds)

            rows.map { row ->
                val pid = row[UserPhotos.id]
                val photoUrl = row[UserPhotos.photoUrl]
                val thumbUrl = row[UserPhotos.thumbnailUrl]
                PhotoDto(
                    id = pid,
                    photoUrl = photoUrl,
                    fullUrl = AppConfig.buildUploadUrl(photoUrl) ?: photoUrl,
                    description = row[UserPhotos.description],
                    createdAt = row[UserPhotos.createdAt].format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                    isPublic = row[UserPhotos.isPublic],
                    thumbnailUrl = thumbUrl,
                    thumbnailFullUrl = AppConfig.buildUploadUrl(thumbUrl),
                    likesCount = likeCounts[pid] ?: 0,
                    likedByMe = pid in likedByMe
                )
            }
        }
    }

    fun getMyPhotos(userId: String): MyPhotosResponse {
        Validation.requireUuid(userId, "userId")

        return transaction {
            val rawRows = UserPhotos
                .innerJoin(Pois, { UserPhotos.pointId }, { Pois.id })
                .leftJoin(CollectionPois, { Pois.id }, { CollectionPois.poiId })
                .leftJoin(Collections, { CollectionPois.collectionId }, { Collections.id })
                .selectAll()
                .where { UserPhotos.userId eq userId }
                .orderBy(UserPhotos.createdAt to SortOrder.DESC)
                .toList()

            // Deduplicate if a POI belongs to multiple collections (keep first collection title)
            val uniquePhotos = linkedMapOf<String, PhotoWithLocation>()
            for (row in rawRows) {
                val id = row[UserPhotos.id]
                if (!uniquePhotos.containsKey(id)) {
                    uniquePhotos[id] = PhotoWithLocation(
                        id = id,
                        photoUrl = row[UserPhotos.photoUrl],
                        thumbnailUrl = row[UserPhotos.thumbnailUrl],
                        description = row[UserPhotos.description],
                        createdAt = row[UserPhotos.createdAt],
                        isPublic = row[UserPhotos.isPublic],
                        pointId = row[Pois.id],
                        locationName = row[Pois.title],
                        questName = row.getOrNull(Collections.title) ?: ""
                    )
                }
            }

            val photos = uniquePhotos.values.toList()
            val photoIds = photos.map { it.id }
            val likeCounts = fetchLikeCountsInTx(photoIds)
            val likedByMe = fetchLikedPhotoIdsInTx(userId, photoIds)
            val grouped = photos.groupBy { it.pointId }
            val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

            val locationPhotos = grouped.map { (pointId, pointPhotos) ->
                val first = pointPhotos.first()
                LocationPhotosDto(
                    pointId = pointId,
                    locationName = first.locationName,
                    questName = first.questName,
                    date = first.createdAt.format(dateFormatter),
                    photos = pointPhotos.map { photo ->
                        PhotoDto(
                            id = photo.id,
                            photoUrl = photo.photoUrl,
                            fullUrl = AppConfig.buildUploadUrl(photo.photoUrl) ?: photo.photoUrl,
                            description = photo.description,
                            createdAt = photo.createdAt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                            isPublic = photo.isPublic,
                            thumbnailUrl = photo.thumbnailUrl,
                            thumbnailFullUrl = AppConfig.buildUploadUrl(photo.thumbnailUrl),
                            likesCount = likeCounts[photo.id] ?: 0,
                            likedByMe = photo.id in likedByMe
                        )
                    }
                )
            }

            MyPhotosResponse(
                data = locationPhotos,
                total = photos.size
            )
        }
    }

    fun getPublicPhotos(
        viewerUserId: String?,
        pointId: String? = null,
        limit: Int = 30,
        offset: Int = 0
    ): PublicPhotoFeedResponse {
        if (viewerUserId != null) {
            Validation.requireUuid(viewerUserId, "userId")
        }
        if (pointId != null) {
            Validation.requirePointId(pointId, "pointId")
        }
        val clampedLimit = limit.coerceIn(1, 100)
        val safeOffset = offset.coerceAtLeast(0).toLong()

        return transaction {
            val baseCond = if (pointId != null) {
                (UserPhotos.isPublic eq true) and (UserPhotos.pointId eq pointId) and (Users.isActive eq true)
            } else {
                (UserPhotos.isPublic eq true) and (Users.isActive eq true)
            }

            val total = UserPhotos
                .innerJoin(Users, { UserPhotos.userId }, { Users.id })
                .select(UserPhotos.id)
                .where { baseCond }
                .count()
                .toInt()

            val rows = UserPhotos
                .innerJoin(Users, { UserPhotos.userId }, { Users.id })
                .innerJoin(Pois, { UserPhotos.pointId }, { Pois.id })
                .selectAll()
                .where { baseCond }
                .orderBy(UserPhotos.createdAt to SortOrder.DESC)
                .limit(clampedLimit, offset = safeOffset)
                .toList()

            val photoIds = rows.map { it[UserPhotos.id] }
            val likeCounts = fetchLikeCountsInTx(photoIds)
            val likedByMe = if (viewerUserId != null) {
                fetchLikedPhotoIdsInTx(viewerUserId, photoIds)
            } else {
                emptySet()
            }

            val items = rows.map { row ->
                val pid = row[UserPhotos.id]
                val photoUrl = row[UserPhotos.photoUrl]
                val thumbUrl = row[UserPhotos.thumbnailUrl]
                PublicPhotoDto(
                    id = pid,
                    pointId = row[UserPhotos.pointId],
                    pointTitle = row[Pois.title],
                    userId = row[Users.id],
                    userName = row[Users.name],
                    userAvatarFullUrl = AppConfig.buildUploadUrl(row[Users.avatarUrl]),
                    photoUrl = photoUrl,
                    fullUrl = AppConfig.buildUploadUrl(photoUrl) ?: photoUrl,
                    thumbnailUrl = thumbUrl,
                    thumbnailFullUrl = AppConfig.buildUploadUrl(thumbUrl),
                    description = row[UserPhotos.description],
                    likesCount = likeCounts[pid] ?: 0,
                    likedByMe = pid in likedByMe,
                    createdAt = row[UserPhotos.createdAt].format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                )
            }

            PublicPhotoFeedResponse(items = items, total = total)
        }
    }

    fun togglePhotoLike(userId: String, photoId: String): PhotoLikeResponse {
        Validation.requireUuid(userId, "userId")
        Validation.requireUuid(photoId, "photoId")

        return transaction {
            val photoRow = UserPhotos
                .select(UserPhotos.id, UserPhotos.userId, UserPhotos.isPublic)
                .where { UserPhotos.id eq photoId }
                .singleOrNull()
                ?: throw ResourceNotFoundException("Фото не найдено")

            if (!photoRow[UserPhotos.isPublic] && photoRow[UserPhotos.userId] != userId) {
                throw ResourceNotFoundException("Фото не найдено")
            }

            val alreadyLiked = PhotoLikes
                .select(PhotoLikes.photoId)
                .where { (PhotoLikes.photoId eq photoId) and (PhotoLikes.userId eq userId) }
                .any()

            val liked = if (alreadyLiked) {
                PhotoLikes.deleteWhere {
                    (PhotoLikes.photoId eq photoId) and (PhotoLikes.userId eq userId)
                }
                false
            } else {
                PhotoLikes.insert {
                    it[PhotoLikes.photoId] = photoId
                    it[PhotoLikes.userId] = userId
                    it[createdAt] = LocalDateTime.now()
                }
                true
            }

            val count = PhotoLikes
                .select(PhotoLikes.photoId)
                .where { PhotoLikes.photoId eq photoId }
                .count()
                .toInt()

            PhotoLikeResponse(
                photoId = photoId,
                liked = liked,
                likesCount = count
            )
        }
    }

    fun deletePhoto(userId: String, photoId: String): Boolean {
        Validation.requireUuid(userId, "userId")
        Validation.requireUuid(photoId, "photoId")

        val paths = transaction {
            val photo = UserPhotos
                .selectAll()
                .where { (UserPhotos.id eq photoId) and (UserPhotos.userId eq userId) }
                .singleOrNull() ?: return@transaction null

            val path = photo[UserPhotos.photoUrl]
            val thumb = photo[UserPhotos.thumbnailUrl]
            UserPhotos.deleteWhere { (UserPhotos.id eq photoId) and (UserPhotos.userId eq userId) }
            path to thumb
        } ?: return false

        val storage = ObjectStorageProvider.get()
        listOfNotNull(paths.first, paths.second).forEach { relPath ->
            runCatching { storage.deleteObject(relPath) }
        }
        return true
    }

    fun findPhotoAccessByUrl(relativePath: String): PhotoAccessRecord? {
        val normalized = AppConfig.normalizeUploadRelativePath(relativePath)
        return transaction {
            UserPhotos
                .select(UserPhotos.id, UserPhotos.userId, UserPhotos.isPublic)
                .where {
                    (UserPhotos.photoUrl eq normalized) or (UserPhotos.thumbnailUrl eq normalized)
                }
                .limit(1)
                .map {
                    PhotoAccessRecord(
                        id = it[UserPhotos.id],
                        ownerUserId = it[UserPhotos.userId],
                        isPublic = it[UserPhotos.isPublic]
                    )
                }
                .singleOrNull()
        }
    }

    private fun fetchLikeCountsInTx(photoIds: List<String>): Map<String, Int> {
        if (photoIds.isEmpty()) return emptyMap()
        val countExpr = PhotoLikes.userId.count()
        return PhotoLikes
            .select(PhotoLikes.photoId, countExpr)
            .where { PhotoLikes.photoId inList photoIds }
            .groupBy(PhotoLikes.photoId)
            .associate { it[PhotoLikes.photoId] to it[countExpr].toInt() }
    }

    private fun fetchLikedPhotoIdsInTx(userId: String, photoIds: List<String>): Set<String> {
        if (photoIds.isEmpty()) return emptySet()
        return PhotoLikes
            .select(PhotoLikes.photoId)
            .where { (PhotoLikes.userId eq userId) and (PhotoLikes.photoId inList photoIds) }
            .map { it[PhotoLikes.photoId] }
            .toSet()
    }

    private fun generateThumbnailBytesSafely(
        sourceFile: File,
        format: String
    ): ByteArray? = runCatching {
        val original = ImageIO.read(sourceFile) ?: return null
        val srcW = original.width.coerceAtLeast(1)
        val srcH = original.height.coerceAtLeast(1)
        val scale = if (srcW >= srcH) {
            minOf(1.0, THUMB_MAX_DIMENSION.toDouble() / srcW)
        } else {
            minOf(1.0, THUMB_MAX_DIMENSION.toDouble() / srcH)
        }
        val targetW = (srcW * scale).toInt().coerceAtLeast(1)
        val targetH = (srcH * scale).toInt().coerceAtLeast(1)

        val imageType = if (format == "png") BufferedImage.TYPE_INT_ARGB else BufferedImage.TYPE_INT_RGB
        val scaled = original.getScaledInstance(targetW, targetH, Image.SCALE_SMOOTH)
        val thumb = BufferedImage(targetW, targetH, imageType)
        val g2d = thumb.createGraphics()
        try {
            g2d.drawImage(scaled, 0, 0, null)
        } finally {
            g2d.dispose()
        }

        val out = ByteArrayOutputStream()
        if (!ImageIO.write(thumb, format, out)) {
            return null
        }
        out.toByteArray()
    }.getOrNull()

    private data class PhotoWithLocation(
        val id: String,
        val photoUrl: String,
        val thumbnailUrl: String?,
        val description: String?,
        val createdAt: LocalDateTime,
        val isPublic: Boolean,
        val pointId: String,
        val locationName: String,
        val questName: String
    )
}
