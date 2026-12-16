package repository

import algorithm.GeoUtils
import config.AppConfig
import config.ConflictException
import config.ResourceNotFoundException
import config.Validation
import config.ValidationException
import dto.*
import io.ktor.http.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.javatime.JavaLocalDateTimeColumnType
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.transaction
import storage.ObjectStorageProvider
import java.io.InputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.roundToInt

object AdminRepository {

    private val HEX_COLOR_REGEX = Regex("^#[0-9a-fA-F]{6}$")
    private val ALLOWED_DIFFICULTIES = setOf("easy", "medium", "hard")
    private val ALLOWED_MEDIA_CATEGORIES = setOf("points", "quests", "achievements")
    private val DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE
    private val DATETIME_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE_TIME

    // ---- POI CRUD ----

    fun listPois(
        search: String? = null,
        collectionId: String? = null,
        tagId: String? = null,
        includeInactive: Boolean = true,
        limit: Int = 100,
        offset: Int = 0
    ): AdminPoiListResponse {
        if (!collectionId.isNullOrBlank()) {
            Validation.requireCollectionId(collectionId, "collectionId")
        }
        if (!tagId.isNullOrBlank()) {
            Validation.requireTagId(tagId, "tagId")
        }
        val clampedLimit = limit.coerceIn(1, 500)
        val safeOffset = offset.coerceAtLeast(0)
        val cleanSearch = search?.trim()?.takeIf { it.isNotEmpty() }?.lowercase()

        return transaction {
            val allPois = Pois
                .selectAll()
                .orderBy(Pois.createdAt to SortOrder.DESC, Pois.title to SortOrder.ASC)
                .toList()

            val tagsByPoi = mutableMapOf<String, MutableList<String>>()
            PoiTags.selectAll().orderBy(PoiTags.tagId to SortOrder.ASC).forEach { row ->
                tagsByPoi.getOrPut(row[PoiTags.poiId]) { mutableListOf() }.add(row[PoiTags.tagId])
            }

            val collectionsByPoi = mutableMapOf<String, MutableList<AdminPoiCollectionRefDto>>()
            CollectionPois
                .innerJoin(Collections, { CollectionPois.collectionId }, { Collections.id })
                .select(CollectionPois.poiId, CollectionPois.collectionId, Collections.title, CollectionPois.orderIndex)
                .orderBy(Collections.orderIndex to SortOrder.ASC, CollectionPois.orderIndex to SortOrder.ASC)
                .forEach { row ->
                    collectionsByPoi.getOrPut(row[CollectionPois.poiId]) { mutableListOf() }.add(
                        AdminPoiCollectionRefDto(
                            collectionId = row[CollectionPois.collectionId],
                            collectionTitle = row[Collections.title],
                            orderIndex = row[CollectionPois.orderIndex]
                        )
                    )
                }

            val filtered = allPois.filter { row ->
                val pid = row[Pois.id]
                if (!includeInactive && !row[Pois.isActive]) return@filter false
                if (!collectionId.isNullOrBlank() && collectionsByPoi[pid]?.none { it.collectionId == collectionId } != false) {
                    return@filter false
                }
                if (!tagId.isNullOrBlank() && tagId !in tagsByPoi[pid].orEmpty()) {
                    return@filter false
                }
                if (cleanSearch != null) {
                    val matchesTitle = row[Pois.title].lowercase().contains(cleanSearch)
                    val matchesAddress = row[Pois.address]?.lowercase()?.contains(cleanSearch) == true
                    val matchesShort = row[Pois.shortDescription]?.lowercase()?.contains(cleanSearch) == true
                    val matchesId = pid.lowercase().contains(cleanSearch)
                    if (!matchesTitle && !matchesAddress && !matchesShort && !matchesId) return@filter false
                }
                true
            }

            val total = filtered.size
            val paged = filtered.drop(safeOffset).take(clampedLimit)
            val pagedIds = paged.map { it[Pois.id] }

            val viewsByPoi = countViewsByPoiInTx(pagedIds)
            val checkInsByPoi = countCheckInsByPoiInTx(pagedIds)
            val ratingsByPoi = fetchRatingsByPoiInTx(pagedIds)

            val items = paged.map { row ->
                val pid = row[Pois.id]
                row.toAdminPoiDto(
                    tagIds = tagsByPoi[pid].orEmpty(),
                    collections = collectionsByPoi[pid].orEmpty(),
                    viewsCount = viewsByPoi[pid] ?: 0,
                    checkInsCount = checkInsByPoi[pid] ?: 0,
                    ratingStats = ratingsByPoi[pid]
                )
            }
            AdminPoiListResponse(items = items, total = total)
        }
    }

    fun getPoi(poiId: String): AdminPoiDto {
        Validation.requirePointId(poiId, "id")
        return transaction {
            fetchAdminPoiInTx(poiId)
                ?: throw ResourceNotFoundException("POI '$poiId' not found")
        }
    }

    fun createPoi(request: AdminUpsertPoiRequest): AdminPoiDto {
        val poiId = request.id?.trim()?.takeIf { it.isNotEmpty() }?.let {
            Validation.requirePointId(it, "id")
        } ?: UUID.randomUUID().toString()

        val validated = validatePoiPayload(request)
        val cleanCollectionId = request.collectionId?.trim()?.takeIf { it.isNotEmpty() }?.let {
            Validation.requireCollectionId(it, "collectionId")
        }
        val now = LocalDateTime.now()

        transaction {
            val duplicate = Pois.select(Pois.id).where { Pois.id eq poiId }.any()
            if (duplicate) {
                throw ConflictException("POI '$poiId' already exists")
            }

            if (validated.tagIds != null) {
                verifyTagsExistInTx(validated.tagIds)
            }
            if (cleanCollectionId != null) {
                val colExists = Collections.select(Collections.id).where { Collections.id eq cleanCollectionId }.any()
                if (!colExists) {
                    throw ResourceNotFoundException("Collection '$cleanCollectionId' not found")
                }
            }

            val latBd = BigDecimal.valueOf(validated.latitude).setScale(8, RoundingMode.HALF_UP)
            val lonBd = BigDecimal.valueOf(validated.longitude).setScale(8, RoundingMode.HALF_UP)

            if (isPostgresInTx()) {
                val sql = """
                    INSERT INTO poi (
                        id, title, description, short_description,
                        latitude, longitude, location,
                        address, image_url, audio_url,
                        visit_duration_min, points_reward, is_active,
                        created_at, updated_at
                    ) VALUES (
                        ?, ?, ?, ?,
                        ?, ?, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography,
                        ?, ?, ?,
                        ?, ?, ?,
                        ?, ?
                    )
                """.trimIndent()
                val conn = TransactionManager.current().connection
                val stmt = conn.prepareStatement(sql, false)
                try {
                    stmt.fillParameters(
                        listOf(
                            Pois.id.columnType to poiId,
                            Pois.title.columnType to validated.title,
                            Pois.description.columnType to validated.description,
                            Pois.shortDescription.columnType to validated.shortDescription,
                            Pois.latitude.columnType to latBd,
                            Pois.longitude.columnType to lonBd,
                            DoubleColumnType() to validated.longitude,
                            DoubleColumnType() to validated.latitude,
                            Pois.address.columnType to validated.address,
                            Pois.imageUrl.columnType to validated.imageUrl,
                            Pois.audioUrl.columnType to validated.audioUrl,
                            Pois.visitDurationMin.columnType to validated.visitDurationMin,
                            Pois.pointsReward.columnType to validated.pointsReward,
                            Pois.isActive.columnType to validated.isActive,
                            JavaLocalDateTimeColumnType() to now,
                            JavaLocalDateTimeColumnType() to now
                        )
                    )
                    stmt.executeUpdate()
                } finally {
                    stmt.closeIfPossible()
                }
            } else {
                Pois.insert {
                    it[id] = poiId
                    it[title] = validated.title
                    it[description] = validated.description
                    it[shortDescription] = validated.shortDescription
                    it[latitude] = latBd
                    it[longitude] = lonBd
                    it[address] = validated.address
                    it[imageUrl] = validated.imageUrl
                    it[audioUrl] = validated.audioUrl
                    it[visitDurationMin] = validated.visitDurationMin
                    it[pointsReward] = validated.pointsReward
                    it[isActive] = validated.isActive
                    it[createdAt] = now
                    it[updatedAt] = now
                }
            }

            if (validated.tagIds != null) {
                replacePoiTagsInTx(poiId, validated.tagIds)
            }
            if (cleanCollectionId != null) {
                CollectionPois.upsert(keys = arrayOf(CollectionPois.collectionId, CollectionPois.poiId)) {
                    it[collectionId] = cleanCollectionId
                    it[CollectionPois.poiId] = poiId
                    it[orderIndex] = request.orderIndex.coerceAtLeast(0)
                }
            }
        }

        return getPoi(poiId)
    }

    fun updatePoi(poiId: String, request: AdminUpsertPoiRequest): AdminPoiDto {
        Validation.requirePointId(poiId, "id")
        val validated = validatePoiPayload(request)
        val now = LocalDateTime.now()

        transaction {
            val existing = Pois.select(Pois.id).where { Pois.id eq poiId }.singleOrNull()
                ?: throw ResourceNotFoundException("POI '$poiId' not found")
            existing[Pois.id]

            if (validated.tagIds != null) {
                verifyTagsExistInTx(validated.tagIds)
            }

            val latBd = BigDecimal.valueOf(validated.latitude).setScale(8, RoundingMode.HALF_UP)
            val lonBd = BigDecimal.valueOf(validated.longitude).setScale(8, RoundingMode.HALF_UP)

            if (isPostgresInTx()) {
                val sql = """
                    UPDATE poi
                    SET title = ?,
                        description = ?,
                        short_description = ?,
                        latitude = ?,
                        longitude = ?,
                        location = ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography,
                        address = ?,
                        image_url = ?,
                        audio_url = ?,
                        visit_duration_min = ?,
                        points_reward = ?,
                        is_active = ?,
                        updated_at = ?
                    WHERE id = ?
                """.trimIndent()
                val conn = TransactionManager.current().connection
                val stmt = conn.prepareStatement(sql, false)
                try {
                    stmt.fillParameters(
                        listOf(
                            Pois.title.columnType to validated.title,
                            Pois.description.columnType to validated.description,
                            Pois.shortDescription.columnType to validated.shortDescription,
                            Pois.latitude.columnType to latBd,
                            Pois.longitude.columnType to lonBd,
                            DoubleColumnType() to validated.longitude,
                            DoubleColumnType() to validated.latitude,
                            Pois.address.columnType to validated.address,
                            Pois.imageUrl.columnType to validated.imageUrl,
                            Pois.audioUrl.columnType to validated.audioUrl,
                            Pois.visitDurationMin.columnType to validated.visitDurationMin,
                            Pois.pointsReward.columnType to validated.pointsReward,
                            Pois.isActive.columnType to validated.isActive,
                            JavaLocalDateTimeColumnType() to now,
                            Pois.id.columnType to poiId
                        )
                    )
                    stmt.executeUpdate()
                } finally {
                    stmt.closeIfPossible()
                }
            } else {
                Pois.update({ Pois.id eq poiId }) {
                    it[title] = validated.title
                    it[description] = validated.description
                    it[shortDescription] = validated.shortDescription
                    it[latitude] = latBd
                    it[longitude] = lonBd
                    it[address] = validated.address
                    it[imageUrl] = validated.imageUrl
                    it[audioUrl] = validated.audioUrl
                    it[visitDurationMin] = validated.visitDurationMin
                    it[pointsReward] = validated.pointsReward
                    it[isActive] = validated.isActive
                    it[updatedAt] = now
                }
            }

            if (validated.tagIds != null) {
                replacePoiTagsInTx(poiId, validated.tagIds)
            }
        }

        return getPoi(poiId)
    }

    fun deletePoi(poiId: String, soft: Boolean = false): Boolean {
        Validation.requirePointId(poiId, "id")
        val oldImageUrl = transaction {
            val row = Pois
                .select(Pois.id, Pois.imageUrl)
                .where { Pois.id eq poiId }
                .singleOrNull()
                ?: throw ResourceNotFoundException("POI '$poiId' not found")

            val prevImage = row[Pois.imageUrl]
            if (soft) {
                Pois.update({ Pois.id eq poiId }) {
                    it[isActive] = false
                    it[updatedAt] = LocalDateTime.now()
                }
                null
            } else {
                Pois.deleteWhere { Pois.id eq poiId }
                if (prevImage != null && Pois.select(Pois.id).where { Pois.imageUrl eq prevImage }.none()) {
                    prevImage
                } else {
                    null
                }
            }
        }

        if (oldImageUrl != null && !oldImageUrl.startsWith("http", ignoreCase = true)) {
            runCatching { ObjectStorageProvider.get().deleteObject(oldImageUrl) }
        }
        return true
    }

    // ---- Collections CRUD & collection_poi ordering ----

    fun listCollections(includeInactive: Boolean = true): List<AdminCollectionDto> = transaction {
        val rows = if (includeInactive) {
            Collections.selectAll()
        } else {
            Collections.selectAll().where { Collections.isActive eq true }
        }.orderBy(Collections.orderIndex to SortOrder.ASC, Collections.id to SortOrder.ASC).toList()

        val allCounts = countAllPoisByCollectionInTx()
        val activeCounts = QuestRepository.countActivePoisByCollection()

        rows.map { row ->
            val cid = row[Collections.id]
            row.toAdminCollectionDto(
                totalPois = allCounts[cid] ?: 0,
                activePois = activeCounts[cid] ?: 0
            )
        }
    }

    fun getCollectionDetail(collectionId: String): AdminCollectionDetailDto {
        Validation.requireCollectionId(collectionId, "id")
        return transaction {
            fetchCollectionDetailInTx(collectionId)
                ?: throw ResourceNotFoundException("Collection '$collectionId' not found")
        }
    }

    fun createCollection(request: AdminCreateCollectionRequest): AdminCollectionDetailDto {
        val colId = request.id?.trim()?.takeIf { it.isNotEmpty() }?.let {
            Validation.requireCollectionId(it, "id")
        } ?: "col_${UUID.randomUUID().toString().substring(0, 8)}"

        val validated = validateCollectionFields(
            title = request.title,
            description = request.description,
            imageUrl = request.imageUrl,
            iconUrl = request.iconUrl,
            color = request.color,
            difficulty = request.difficulty,
            estimatedTimeMinutes = request.estimatedTimeMinutes,
            orderIndex = request.orderIndex,
            isQuest = request.isQuest,
            isActive = request.isActive
        )
        val cleanPoiIds = request.poiIds?.map { Validation.requirePointId(it.trim(), "poiIds") }?.distinct()
        val now = LocalDateTime.now()

        transaction {
            val duplicate = Collections.select(Collections.id).where { Collections.id eq colId }.any()
            if (duplicate) {
                throw ConflictException("Collection '$colId' already exists")
            }

            if (!cleanPoiIds.isNullOrEmpty()) {
                verifyPoisExistInTx(cleanPoiIds)
            }

            Collections.insert {
                it[id] = colId
                it[title] = validated.title
                it[description] = validated.description
                it[imageUrl] = validated.imageUrl
                it[iconUrl] = validated.iconUrl
                it[color] = validated.color
                it[difficulty] = validated.difficulty
                it[estimatedTimeMinutes] = validated.estimatedTimeMinutes
                it[orderIndex] = validated.orderIndex
                it[isQuest] = validated.isQuest
                it[isActive] = validated.isActive
                it[createdAt] = now
            }

            if (!cleanPoiIds.isNullOrEmpty()) {
                cleanPoiIds.forEachIndexed { idx, pid ->
                    CollectionPois.insert {
                        it[collectionId] = colId
                        it[poiId] = pid
                        it[orderIndex] = idx
                    }
                }
            }
        }

        return getCollectionDetail(colId)
    }

    fun updateCollection(collectionId: String, request: AdminUpdateCollectionRequest): AdminCollectionDetailDto {
        Validation.requireCollectionId(collectionId, "id")
        val validated = validateCollectionFields(
            title = request.title,
            description = request.description,
            imageUrl = request.imageUrl,
            iconUrl = request.iconUrl,
            color = request.color,
            difficulty = request.difficulty,
            estimatedTimeMinutes = request.estimatedTimeMinutes,
            orderIndex = request.orderIndex,
            isQuest = request.isQuest,
            isActive = request.isActive
        )

        transaction {
            val updated = Collections.update({ Collections.id eq collectionId }) {
                it[title] = validated.title
                it[description] = validated.description
                it[imageUrl] = validated.imageUrl
                it[iconUrl] = validated.iconUrl
                it[color] = validated.color
                it[difficulty] = validated.difficulty
                it[estimatedTimeMinutes] = validated.estimatedTimeMinutes
                it[orderIndex] = validated.orderIndex
                it[isQuest] = validated.isQuest
                it[isActive] = validated.isActive
            }
            if (updated == 0) {
                throw ResourceNotFoundException("Collection '$collectionId' not found")
            }
        }

        return getCollectionDetail(collectionId)
    }

    fun deleteCollection(collectionId: String, soft: Boolean = false): Boolean {
        Validation.requireCollectionId(collectionId, "id")
        val oldAssets = transaction {
            val row = Collections
                .select(Collections.id, Collections.imageUrl, Collections.iconUrl)
                .where { Collections.id eq collectionId }
                .singleOrNull()
                ?: throw ResourceNotFoundException("Collection '$collectionId' not found")

            val prevImage = row[Collections.imageUrl]
            val prevIcon = row[Collections.iconUrl]
            if (soft) {
                Collections.update({ Collections.id eq collectionId }) {
                    it[isActive] = false
                }
                emptyList()
            } else {
                Collections.deleteWhere { Collections.id eq collectionId }
                listOfNotNull(prevImage, prevIcon)
            }
        }

        val storage = ObjectStorageProvider.get()
        oldAssets.filter { !it.startsWith("http", ignoreCase = true) }.forEach { path ->
            runCatching { storage.deleteObject(path) }
        }
        return true
    }

    fun replaceCollectionPois(
        collectionId: String,
        request: UpdateCollectionPoisRequest
    ): AdminCollectionDetailDto {
        Validation.requireCollectionId(collectionId, "id")
        val normalizedItems: List<CollectionPoiOrderItem> = when {
            request.items != null -> {
                val seen = mutableSetOf<String>()
                request.items.map { item ->
                    val pid = Validation.requirePointId(item.poiId.trim(), "poiId")
                    if (!seen.add(pid)) {
                        throw ValidationException("Duplicate poiId '$pid' in items")
                    }
                    if (item.orderIndex < 0) {
                        throw ValidationException("orderIndex must be non-negative")
                    }
                    CollectionPoiOrderItem(poiId = pid, orderIndex = item.orderIndex)
                }
            }
            request.poiIds != null -> {
                request.poiIds.mapIndexed { idx, rawId ->
                    CollectionPoiOrderItem(
                        poiId = Validation.requirePointId(rawId.trim(), "poiIds"),
                        orderIndex = idx
                    )
                }.distinctBy { it.poiId }
            }
            else -> throw ValidationException("Either 'items' or 'poiIds' must be provided")
        }

        transaction {
            val colExists = Collections.select(Collections.id).where { Collections.id eq collectionId }.any()
            if (!colExists) {
                throw ResourceNotFoundException("Collection '$collectionId' not found")
            }

            if (normalizedItems.isNotEmpty()) {
                verifyPoisExistInTx(normalizedItems.map { it.poiId })
            }

            CollectionPois.deleteWhere { CollectionPois.collectionId eq collectionId }
            for (item in normalizedItems) {
                CollectionPois.insert {
                    it[CollectionPois.collectionId] = collectionId
                    it[poiId] = item.poiId
                    it[orderIndex] = item.orderIndex
                }
            }
        }

        return getCollectionDetail(collectionId)
    }

    fun upsertCollectionPoi(
        collectionId: String,
        request: AddCollectionPoiRequest
    ): AdminCollectionDetailDto {
        Validation.requireCollectionId(collectionId, "id")
        val poiId = Validation.requirePointId(request.poiId.trim(), "poiId")
        if (request.orderIndex < 0) {
            throw ValidationException("orderIndex must be non-negative")
        }

        transaction {
            val colExists = Collections.select(Collections.id).where { Collections.id eq collectionId }.any()
            if (!colExists) {
                throw ResourceNotFoundException("Collection '$collectionId' not found")
            }
            verifyPoisExistInTx(listOf(poiId))

            CollectionPois.upsert(keys = arrayOf(CollectionPois.collectionId, CollectionPois.poiId)) {
                it[CollectionPois.collectionId] = collectionId
                it[CollectionPois.poiId] = poiId
                it[orderIndex] = request.orderIndex
            }
        }

        return getCollectionDetail(collectionId)
    }

    fun removeCollectionPoi(collectionId: String, poiId: String): AdminCollectionDetailDto {
        Validation.requireCollectionId(collectionId, "id")
        Validation.requirePointId(poiId, "poiId")

        transaction {
            val colExists = Collections.select(Collections.id).where { Collections.id eq collectionId }.any()
            if (!colExists) {
                throw ResourceNotFoundException("Collection '$collectionId' not found")
            }
            val deleted = CollectionPois.deleteWhere {
                (CollectionPois.collectionId eq collectionId) and (CollectionPois.poiId eq poiId)
            }
            if (deleted == 0) {
                throw ResourceNotFoundException("POI '$poiId' is not in collection '$collectionId'")
            }
        }

        return getCollectionDetail(collectionId)
    }

    // ---- Tags CRUD ----

    fun listTags(): List<TagDto> = RecommenderRepository.getTags()

    fun createTag(request: AdminTagUpsertRequest): TagDto {
        val cleanName = request.name.trim()
        if (cleanName.isEmpty() || cleanName.length > 100) {
            throw ValidationException("Tag name must be between 1 and 100 characters")
        }
        val tagId = request.id?.trim()?.takeIf { it.isNotEmpty() }?.let {
            Validation.requireTagId(it, "id")
        } ?: "tag_${UUID.randomUUID().toString().substring(0, 8)}"

        val cleanSlug = request.slug?.trim()?.takeIf { it.isNotEmpty() }?.let {
            Validation.requireTagId(it, "slug")
        } ?: tagId.replace('_', '-')

        val cleanCategory = request.category?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanCategory != null && cleanCategory.length > 50) {
            throw ValidationException("Tag category must not exceed 50 characters")
        }

        transaction {
            val dup = Tags.select(Tags.id).where {
                (Tags.id eq tagId) or (Tags.name eq cleanName) or (Tags.slug eq cleanSlug)
            }.any()
            if (dup) {
                throw ConflictException("Tag with same id, name, or slug already exists")
            }

            Tags.insert {
                it[id] = tagId
                it[name] = cleanName
                it[slug] = cleanSlug
                it[category] = cleanCategory
                it[createdAt] = LocalDateTime.now()
            }
        }

        return TagDto(
            id = tagId,
            name = cleanName,
            slug = cleanSlug,
            category = cleanCategory,
            poiCount = 0
        )
    }

    fun updateTag(tagId: String, request: AdminTagUpsertRequest): TagDto {
        Validation.requireTagId(tagId, "id")
        val cleanName = request.name.trim()
        if (cleanName.isEmpty() || cleanName.length > 100) {
            throw ValidationException("Tag name must be between 1 and 100 characters")
        }
        val cleanSlug = request.slug?.trim()?.takeIf { it.isNotEmpty() }?.let {
            Validation.requireTagId(it, "slug")
        }
        val cleanCategory = request.category?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanCategory != null && cleanCategory.length > 50) {
            throw ValidationException("Tag category must not exceed 50 characters")
        }

        return transaction {
            val existing = Tags.selectAll().where { Tags.id eq tagId }.singleOrNull()
                ?: throw ResourceNotFoundException("Tag '$tagId' not found")

            val effectiveSlug = cleanSlug ?: existing[Tags.slug]
            val conflict = Tags.select(Tags.id).where {
                (Tags.id neq tagId) and ((Tags.name eq cleanName) or (Tags.slug eq effectiveSlug))
            }.any()
            if (conflict) {
                throw ConflictException("Another tag with same name or slug already exists")
            }

            Tags.update({ Tags.id eq tagId }) {
                it[name] = cleanName
                it[slug] = effectiveSlug
                it[category] = cleanCategory
            }

            val count = PoiTags
                .innerJoin(Pois, { PoiTags.poiId }, { Pois.id })
                .select(PoiTags.poiId)
                .where { (PoiTags.tagId eq tagId) and (Pois.isActive eq true) }
                .count()
                .toInt()

            TagDto(
                id = tagId,
                name = cleanName,
                slug = effectiveSlug,
                category = cleanCategory,
                poiCount = count
            )
        }
    }

    fun deleteTag(tagId: String): Boolean {
        Validation.requireTagId(tagId, "id")
        val deleted = transaction {
            Tags.deleteWhere { Tags.id eq tagId }
        }
        if (deleted == 0) {
            throw ResourceNotFoundException("Tag '$tagId' not found")
        }
        return true
    }

    // ---- Achievements & Media Uploads via ObjectStorage ----

    fun listAchievements(): List<AdminAchievementDto> = transaction {
        Achievements
            .selectAll()
            .orderBy(Achievements.id to SortOrder.ASC)
            .map { row ->
                val icon = row[Achievements.iconUrl]
                AdminAchievementDto(
                    id = row[Achievements.id],
                    title = row[Achievements.title],
                    description = row[Achievements.description],
                    iconUrl = icon,
                    iconFullUrl = AppConfig.buildUploadUrl(icon),
                    pointsRequired = row[Achievements.pointsRequired],
                    questsRequired = row[Achievements.questsRequired],
                    pointsReward = row[Achievements.pointsReward]
                )
            }
    }

    fun uploadPoiImage(
        poiId: String,
        fileName: String,
        contentType: ContentType?,
        inputStream: InputStream
    ): AdminMediaUploadResponse {
        Validation.requirePointId(poiId, "id")
        val oldPath = transaction {
            Pois.select(Pois.id, Pois.imageUrl)
                .where { Pois.id eq poiId }
                .singleOrNull()
                ?.get(Pois.imageUrl)
                ?: run {
                    val exists = Pois.select(Pois.id).where { Pois.id eq poiId }.any()
                    if (!exists) throw ResourceNotFoundException("POI '$poiId' not found")
                    null
                }
        }

        val uploaded = storeAdminImage(
            category = "points",
            objectPrefix = "${poiId}_${UUID.randomUUID().toString().substring(0, 8)}",
            fileName = fileName,
            contentType = contentType,
            inputStream = inputStream
        )

        try {
            transaction {
                Pois.update({ Pois.id eq poiId }) {
                    it[imageUrl] = uploaded.relativePath
                    it[updatedAt] = LocalDateTime.now()
                }
            }
        } catch (ex: Throwable) {
            runCatching { ObjectStorageProvider.get().deleteObject(uploaded.relativePath) }
            throw ex
        }

        if (oldPath != null && oldPath != uploaded.relativePath && !oldPath.startsWith("http", ignoreCase = true)) {
            val stillUsed = transaction {
                Pois.select(Pois.id).where { Pois.imageUrl eq oldPath }.any()
            }
            if (!stillUsed) {
                runCatching { ObjectStorageProvider.get().deleteObject(oldPath) }
            }
        }

        return uploaded
    }

    fun uploadCollectionImage(
        collectionId: String,
        kind: String = "image",
        fileName: String,
        contentType: ContentType?,
        inputStream: InputStream
    ): AdminMediaUploadResponse {
        Validation.requireCollectionId(collectionId, "id")
        val normalizedKind = kind.trim().lowercase()
        if (normalizedKind != "image" && normalizedKind != "icon") {
            throw ValidationException("kind must be 'image' or 'icon'")
        }

        val oldPath = transaction {
            val row = Collections
                .select(Collections.id, Collections.imageUrl, Collections.iconUrl)
                .where { Collections.id eq collectionId }
                .singleOrNull()
                ?: throw ResourceNotFoundException("Collection '$collectionId' not found")
            if (normalizedKind == "icon") row[Collections.iconUrl] else row[Collections.imageUrl]
        }

        val prefix = if (normalizedKind == "icon") {
            "icons/${collectionId}_${UUID.randomUUID().toString().substring(0, 8)}"
        } else {
            "${collectionId}_${UUID.randomUUID().toString().substring(0, 8)}"
        }

        val uploaded = storeAdminImage(
            category = "quests",
            objectPrefix = prefix,
            fileName = fileName,
            contentType = contentType,
            inputStream = inputStream
        )

        try {
            transaction {
                Collections.update({ Collections.id eq collectionId }) {
                    if (normalizedKind == "icon") {
                        it[iconUrl] = uploaded.relativePath
                    } else {
                        it[imageUrl] = uploaded.relativePath
                    }
                }
            }
        } catch (ex: Throwable) {
            runCatching { ObjectStorageProvider.get().deleteObject(uploaded.relativePath) }
            throw ex
        }

        if (oldPath != null && oldPath != uploaded.relativePath && !oldPath.startsWith("http", ignoreCase = true)) {
            val stillUsed = transaction {
                Collections.select(Collections.id).where {
                    (Collections.imageUrl eq oldPath) or (Collections.iconUrl eq oldPath)
                }.any()
            }
            if (!stillUsed) {
                runCatching { ObjectStorageProvider.get().deleteObject(oldPath) }
            }
        }

        return uploaded
    }

    fun uploadAchievementImage(
        achievementId: String,
        fileName: String,
        contentType: ContentType?,
        inputStream: InputStream
    ): AdminMediaUploadResponse {
        Validation.requireCollectionId(achievementId, "id")
        val oldPath = transaction {
            val row = Achievements
                .select(Achievements.id, Achievements.iconUrl)
                .where { Achievements.id eq achievementId }
                .singleOrNull()
                ?: throw ResourceNotFoundException("Achievement '$achievementId' not found")
            row[Achievements.iconUrl]
        }

        val uploaded = storeAdminImage(
            category = "achievements",
            objectPrefix = "${achievementId}_${UUID.randomUUID().toString().substring(0, 8)}",
            fileName = fileName,
            contentType = contentType,
            inputStream = inputStream
        )

        try {
            transaction {
                Achievements.update({ Achievements.id eq achievementId }) {
                    it[iconUrl] = uploaded.relativePath
                }
            }
        } catch (ex: Throwable) {
            runCatching { ObjectStorageProvider.get().deleteObject(uploaded.relativePath) }
            throw ex
        }

        if (oldPath != null && oldPath != uploaded.relativePath && !oldPath.startsWith("http", ignoreCase = true)) {
            val stillUsed = transaction {
                Achievements.select(Achievements.id).where { Achievements.iconUrl eq oldPath }.any()
            }
            if (!stillUsed) {
                runCatching { ObjectStorageProvider.get().deleteObject(oldPath) }
            }
        }

        return uploaded
    }

    fun uploadGenericMedia(
        category: String,
        fileName: String,
        contentType: ContentType?,
        inputStream: InputStream
    ): AdminMediaUploadResponse {
        val cleanCategory = category.trim().lowercase()
        if (cleanCategory !in ALLOWED_MEDIA_CATEGORIES) {
            throw ValidationException(
                "Unsupported media category '$category'. Allowed: ${ALLOWED_MEDIA_CATEGORIES.joinToString(", ")}"
            )
        }
        return storeAdminImage(
            category = cleanCategory,
            objectPrefix = UUID.randomUUID().toString(),
            fileName = fileName,
            contentType = contentType,
            inputStream = inputStream
        )
    }

    private fun storeAdminImage(
        category: String,
        objectPrefix: String,
        fileName: String,
        contentType: ContentType?,
        inputStream: InputStream
    ): AdminMediaUploadResponse {
        val extension = Validation.validateImageExtension(fileName)
        Validation.validateImageContentType(contentType)
        val mimeType = Validation.resolveImageMimeType(extension, contentType)

        val relativePath = "$category/$objectPrefix.$extension"
        val stagedFile = Validation.streamImageToTempFile(
            inputStream = inputStream,
            maxBytes = AppConfig.maxPhotoSizeBytes
        )
        val sizeBytes = stagedFile.length()
        try {
            stagedFile.inputStream().use { stream ->
                ObjectStorageProvider.get().putObject(
                    key = relativePath,
                    inputStream = stream,
                    sizeBytes = sizeBytes,
                    contentType = mimeType
                )
            }
        } finally {
            stagedFile.delete()
        }

        return AdminMediaUploadResponse(
            relativePath = relativePath,
            fullUrl = AppConfig.buildUploadUrl(relativePath) ?: relativePath,
            contentType = mimeType,
            sizeBytes = sizeBytes
        )
    }

    // ---- Analytics (poi_views, conversion, top POIs/collections, geo_anomalies) ----

    fun getAnalyticsOverview(
        days: Int = 30,
        topLimit: Int = 10
    ): AdminAnalyticsOverviewDto {
        val clampedDays = days.coerceIn(1, 365)
        val clampedTop = topLimit.coerceIn(1, 100)
        val today = LocalDate.now()
        val startDate = today.minusDays(clampedDays.toLong() - 1L)
        val windowStart = startDate.atStartOfDay()

        return transaction {
            val pois = Pois.selectAll().toList()
            val collections = Collections.selectAll().orderBy(Collections.orderIndex to SortOrder.ASC).toList()

            val totalUsers = Users.select(Users.id).where { Users.isActive eq true }.count().toInt()
            val totalViews = PoiViews.select(PoiViews.id).count().toInt()
            val totalCheckIns = UserPointProgress
                .select(UserPointProgress.pointId)
                .where { UserPointProgress.visited eq true }
                .count()
                .toInt()
            val geoVerifiedCheckIns = UserPointProgress
                .select(UserPointProgress.pointId)
                .where { (UserPointProgress.visited eq true) and (UserPointProgress.geoVerified eq true) }
                .count()
                .toInt()
            val totalGeoAnomalies = GeoAnomalies.select(GeoAnomalies.id).count().toInt()

            val windowViewRows = PoiViews
                .select(PoiViews.poiId, PoiViews.userId, PoiViews.viewedAt)
                .where { PoiViews.viewedAt greaterEq windowStart }
                .toList()

            val windowVisitRows = UserPointProgress
                .select(UserPointProgress.pointId, UserPointProgress.visitedAt)
                .where {
                    (UserPointProgress.visited eq true) and
                        UserPointProgress.visitedAt.isNotNull() and
                        (UserPointProgress.visitedAt greaterEq windowStart)
                }
                .toList()

            val dailyViews = buildDailyStats(
                startDate = startDate,
                endDate = today,
                viewRows = windowViewRows,
                visitRows = windowVisitRows
            )

            // Per-POI aggregates (all-time views + check-ins + ratings)
            val allViewCountExpr = PoiViews.id.count()
            val allViewsByPoi = PoiViews
                .select(PoiViews.poiId, allViewCountExpr)
                .groupBy(PoiViews.poiId)
                .associate { it[PoiViews.poiId] to it[allViewCountExpr].toInt() }

            val uniqueViewersByPoi = mutableMapOf<String, MutableSet<String>>()
            PoiViews
                .select(PoiViews.poiId, PoiViews.userId)
                .where { PoiViews.userId.isNotNull() }
                .forEach { row ->
                    val uid = row[PoiViews.userId] ?: return@forEach
                    uniqueViewersByPoi.getOrPut(row[PoiViews.poiId]) { mutableSetOf() }.add(uid)
                }

            val allCheckInsByPoi = countCheckInsByPoiInTx(null)
            val ratingsByPoi = fetchRatingsByPoiInTx(null)

            val topPois = pois.map { row ->
                val pid = row[Pois.id]
                val views = allViewsByPoi[pid] ?: 0
                val checkIns = allCheckInsByPoi[pid] ?: 0
                val r = ratingsByPoi[pid]
                PoiAnalyticsDto(
                    poiId = pid,
                    title = row[Pois.title],
                    isActive = row[Pois.isActive],
                    viewsCount = views,
                    uniqueViewersCount = uniqueViewersByPoi[pid]?.size ?: 0,
                    checkInsCount = checkIns,
                    conversionRate = computeConversionRate(checkIns, views),
                    averageRating = r?.first,
                    ratingsCount = r?.second ?: 0
                )
            }.sortedWith(
                compareByDescending<PoiAnalyticsDto> { it.viewsCount }
                    .thenByDescending { it.checkInsCount }
                    .thenBy { it.title }
            ).take(clampedTop)

            val poisByCollection = mutableMapOf<String, MutableSet<String>>()
            CollectionPois.selectAll().forEach { row ->
                poisByCollection.getOrPut(row[CollectionPois.collectionId]) { mutableSetOf() }
                    .add(row[CollectionPois.poiId])
            }

            val topCollections = collections.map { row ->
                val cid = row[Collections.id]
                val memberIds = poisByCollection[cid].orEmpty()
                val views = memberIds.sumOf { allViewsByPoi[it] ?: 0 }
                val checkIns = memberIds.sumOf { allCheckInsByPoi[it] ?: 0 }
                CollectionAnalyticsDto(
                    collectionId = cid,
                    title = row[Collections.title],
                    color = row[Collections.color],
                    totalPois = memberIds.size,
                    viewsCount = views,
                    checkInsCount = checkIns,
                    conversionRate = computeConversionRate(checkIns, views)
                )
            }.sortedWith(
                compareByDescending<CollectionAnalyticsDto> { it.viewsCount }
                    .thenByDescending { it.checkInsCount }
                    .thenBy { it.title }
            ).take(clampedTop)

            val recentAnomalies = fetchAdminAnomaliesInTx(anomalyType = null, limit = 20, offset = 0).items

            AdminAnalyticsOverviewDto(
                days = clampedDays,
                summary = AdminAnalyticsSummaryDto(
                    totalPois = pois.size,
                    activePois = pois.count { it[Pois.isActive] },
                    totalCollections = collections.size,
                    activeCollections = collections.count { it[Collections.isActive] },
                    totalUsers = totalUsers,
                    totalViews = totalViews,
                    windowViews = windowViewRows.size,
                    totalCheckIns = totalCheckIns,
                    geoVerifiedCheckIns = geoVerifiedCheckIns,
                    overallConversionRate = computeConversionRate(totalCheckIns, totalViews),
                    totalGeoAnomalies = totalGeoAnomalies
                ),
                dailyViews = dailyViews,
                topPois = topPois,
                topCollections = topCollections,
                recentAnomalies = recentAnomalies
            )
        }
    }

    fun getGeoAnomalies(
        anomalyType: String? = null,
        limit: Int = 50,
        offset: Int = 0
    ): AdminAnomaliesResponse {
        val cleanType = anomalyType?.trim()?.takeIf { it.isNotEmpty() }?.uppercase()
        if (cleanType != null && cleanType !in setOf("OUT_OF_RADIUS", "TELEPORT_SUSPECTED")) {
            throw ValidationException("anomalyType must be OUT_OF_RADIUS or TELEPORT_SUSPECTED")
        }
        return transaction {
            fetchAdminAnomaliesInTx(
                anomalyType = cleanType,
                limit = limit.coerceIn(1, 200),
                offset = offset.coerceAtLeast(0)
            )
        }
    }

    // ---- Internal Helpers ----

    private fun fetchAdminPoiInTx(poiId: String): AdminPoiDto? {
        val row = Pois.selectAll().where { Pois.id eq poiId }.singleOrNull() ?: return null
        val tagIds = PoiTags
            .select(PoiTags.tagId)
            .where { PoiTags.poiId eq poiId }
            .orderBy(PoiTags.tagId to SortOrder.ASC)
            .map { it[PoiTags.tagId] }

        val collections = CollectionPois
            .innerJoin(Collections, { CollectionPois.collectionId }, { Collections.id })
            .select(CollectionPois.collectionId, Collections.title, CollectionPois.orderIndex)
            .where { CollectionPois.poiId eq poiId }
            .orderBy(Collections.orderIndex to SortOrder.ASC, CollectionPois.orderIndex to SortOrder.ASC)
            .map {
                AdminPoiCollectionRefDto(
                    collectionId = it[CollectionPois.collectionId],
                    collectionTitle = it[Collections.title],
                    orderIndex = it[CollectionPois.orderIndex]
                )
            }

        val views = PoiViews.select(PoiViews.id).where { PoiViews.poiId eq poiId }.count().toInt()
        val checkIns = UserPointProgress
            .select(UserPointProgress.pointId)
            .where { (UserPointProgress.pointId eq poiId) and (UserPointProgress.visited eq true) }
            .count()
            .toInt()
        val ratings = fetchRatingsByPoiInTx(listOf(poiId))[poiId]

        return row.toAdminPoiDto(
            tagIds = tagIds,
            collections = collections,
            viewsCount = views,
            checkInsCount = checkIns,
            ratingStats = ratings
        )
    }

    private fun fetchCollectionDetailInTx(collectionId: String): AdminCollectionDetailDto? {
        val row = Collections.selectAll().where { Collections.id eq collectionId }.singleOrNull() ?: return null
        val memberRows = CollectionPois
            .innerJoin(Pois, { CollectionPois.poiId }, { Pois.id })
            .selectAll()
            .where { CollectionPois.collectionId eq collectionId }
            .orderBy(CollectionPois.orderIndex to SortOrder.ASC, Pois.title to SortOrder.ASC)
            .toList()

        val pois = memberRows.map { r ->
            val rawImg = r[Pois.imageUrl]
            val normalizedImg = rawImg?.let { AppConfig.normalizeUploadRelativePath(it) }
            AdminCollectionPoiItemDto(
                poiId = r[Pois.id],
                title = r[Pois.title],
                shortDescription = r[Pois.shortDescription],
                latitude = r[Pois.latitude].toDouble(),
                longitude = r[Pois.longitude].toDouble(),
                imageUrl = normalizedImg,
                imageFullUrl = AppConfig.buildUploadUrl(rawImg),
                visitDurationMin = r[Pois.visitDurationMin],
                pointsReward = r[Pois.pointsReward],
                isActive = r[Pois.isActive],
                orderIndex = r[CollectionPois.orderIndex]
            )
        }

        val dto = row.toAdminCollectionDto(
            totalPois = pois.size,
            activePois = pois.count { it.isActive }
        )
        return AdminCollectionDetailDto(collection = dto, pois = pois)
    }

    private fun fetchAdminAnomaliesInTx(
        anomalyType: String?,
        limit: Int,
        offset: Int
    ): AdminAnomaliesResponse {
        val joined = GeoAnomalies
            .innerJoin(Users, { GeoAnomalies.userId }, { Users.id })
            .innerJoin(Pois, { GeoAnomalies.pointId }, { Pois.id })

        val totalQuery = if (anomalyType != null) {
            GeoAnomalies.select(GeoAnomalies.id).where { GeoAnomalies.anomalyType eq anomalyType }
        } else {
            GeoAnomalies.select(GeoAnomalies.id)
        }
        val total = totalQuery.count().toInt()

        val rowsQuery = if (anomalyType != null) {
            joined.selectAll().where { GeoAnomalies.anomalyType eq anomalyType }
        } else {
            joined.selectAll()
        }

        val items = rowsQuery
            .orderBy(GeoAnomalies.createdAt to SortOrder.DESC)
            .limit(limit, offset = offset.toLong())
            .map { row ->
                AdminGeoAnomalyDto(
                    id = row[GeoAnomalies.id],
                    userId = row[GeoAnomalies.userId],
                    userLogin = row[Users.login],
                    userName = row[Users.name],
                    pointId = row[GeoAnomalies.pointId],
                    pointTitle = row[Pois.title],
                    anomalyType = row[GeoAnomalies.anomalyType],
                    distanceToPointMeters = round2(row[GeoAnomalies.distanceToPointMeters]),
                    distanceFromPreviousMeters = row[GeoAnomalies.distanceFromPrevMeters]?.let(::round2),
                    elapsedSeconds = row[GeoAnomalies.elapsedSeconds],
                    speedMps = row[GeoAnomalies.speedMps]?.let(::round2),
                    details = row[GeoAnomalies.details],
                    createdAt = row[GeoAnomalies.createdAt].format(DATETIME_FORMATTER)
                )
            }
        return AdminAnomaliesResponse(items = items, total = total)
    }

    private fun buildDailyStats(
        startDate: LocalDate,
        endDate: LocalDate,
        viewRows: List<ResultRow>,
        visitRows: List<ResultRow>
    ): List<DailyViewStatDto> {
        val viewsByDate = mutableMapOf<LocalDate, Int>()
        val usersByDate = mutableMapOf<LocalDate, MutableSet<String>>()
        for (row in viewRows) {
            val d = row[PoiViews.viewedAt].toLocalDate()
            viewsByDate[d] = (viewsByDate[d] ?: 0) + 1
            row[PoiViews.userId]?.let { uid ->
                usersByDate.getOrPut(d) { mutableSetOf() }.add(uid)
            }
        }

        val checkInsByDate = mutableMapOf<LocalDate, Int>()
        for (row in visitRows) {
            val visitedAt = row[UserPointProgress.visitedAt] ?: continue
            val d = visitedAt.toLocalDate()
            checkInsByDate[d] = (checkInsByDate[d] ?: 0) + 1
        }

        val result = mutableListOf<DailyViewStatDto>()
        var cursor = startDate
        while (!cursor.isAfter(endDate)) {
            result.add(
                DailyViewStatDto(
                    date = cursor.format(DATE_FORMATTER),
                    views = viewsByDate[cursor] ?: 0,
                    uniqueUsers = usersByDate[cursor]?.size ?: 0,
                    checkIns = checkInsByDate[cursor] ?: 0
                )
            )
            cursor = cursor.plusDays(1)
        }
        return result
    }

    private fun countAllPoisByCollectionInTx(): Map<String, Int> {
        val countExpr = CollectionPois.poiId.count()
        return CollectionPois
            .select(CollectionPois.collectionId, countExpr)
            .groupBy(CollectionPois.collectionId)
            .associate { it[CollectionPois.collectionId] to it[countExpr].toInt() }
    }

    private fun countViewsByPoiInTx(poiIds: List<String>?): Map<String, Int> {
        if (poiIds != null && poiIds.isEmpty()) return emptyMap()
        val countExpr = PoiViews.id.count()
        val query = if (poiIds != null) {
            PoiViews.select(PoiViews.poiId, countExpr).where { PoiViews.poiId inList poiIds }
        } else {
            PoiViews.select(PoiViews.poiId, countExpr)
        }
        return query.groupBy(PoiViews.poiId).associate { it[PoiViews.poiId] to it[countExpr].toInt() }
    }

    private fun countCheckInsByPoiInTx(poiIds: List<String>?): Map<String, Int> {
        if (poiIds != null && poiIds.isEmpty()) return emptyMap()
        val countExpr = UserPointProgress.userId.count()
        val query = if (poiIds != null) {
            UserPointProgress.select(UserPointProgress.pointId, countExpr)
                .where { (UserPointProgress.visited eq true) and (UserPointProgress.pointId inList poiIds) }
        } else {
            UserPointProgress.select(UserPointProgress.pointId, countExpr)
                .where { UserPointProgress.visited eq true }
        }
        return query.groupBy(UserPointProgress.pointId).associate { it[UserPointProgress.pointId] to it[countExpr].toInt() }
    }

    private fun fetchRatingsByPoiInTx(poiIds: List<String>?): Map<String, Pair<Double, Int>> {
        if (poiIds != null && poiIds.isEmpty()) return emptyMap()
        val avgExpr = UserPointProgress.rating.avg()
        val cntExpr = UserPointProgress.rating.count()
        val query = if (poiIds != null) {
            UserPointProgress.select(UserPointProgress.pointId, avgExpr, cntExpr)
                .where { UserPointProgress.rating.isNotNull() and (UserPointProgress.pointId inList poiIds) }
        } else {
            UserPointProgress.select(UserPointProgress.pointId, avgExpr, cntExpr)
                .where { UserPointProgress.rating.isNotNull() }
        }
        val result = mutableMapOf<String, Pair<Double, Int>>()
        query.groupBy(UserPointProgress.pointId).forEach { row ->
            val cnt = row[cntExpr].toInt()
            val avg = row[avgExpr]?.toDouble()
            if (avg != null && cnt > 0) {
                result[row[UserPointProgress.pointId]] = round2(avg) to cnt
            }
        }
        return result
    }

    private fun verifyTagsExistInTx(tagIds: List<String>) {
        if (tagIds.isEmpty()) return
        val existing = Tags.select(Tags.id).where { Tags.id inList tagIds }.map { it[Tags.id] }.toSet()
        val missing = tagIds.firstOrNull { it !in existing }
        if (missing != null) {
            throw ValidationException("Unknown tagId '$missing'")
        }
    }

    private fun verifyPoisExistInTx(poiIds: List<String>) {
        if (poiIds.isEmpty()) return
        val existing = Pois.select(Pois.id).where { Pois.id inList poiIds }.map { it[Pois.id] }.toSet()
        val missing = poiIds.firstOrNull { it !in existing }
        if (missing != null) {
            throw ResourceNotFoundException("POI '$missing' not found")
        }
    }

    private fun replacePoiTagsInTx(poiId: String, tagIds: List<String>) {
        PoiTags.deleteWhere { PoiTags.poiId eq poiId }
        for (tid in tagIds) {
            PoiTags.insert {
                it[PoiTags.poiId] = poiId
                it[PoiTags.tagId] = tid
            }
        }
    }

    private fun isPostgresInTx(): Boolean =
        TransactionManager.current().db.vendor.equals("PostgreSQL", ignoreCase = true)

    private fun normalizeMediaField(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (trimmed.length > 255) {
            throw ValidationException("Media URL/path must not exceed 255 characters")
        }
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        return AppConfig.normalizeUploadRelativePath(trimmed)
    }

    private data class ValidatedPoiPayload(
        val title: String,
        val description: String,
        val shortDescription: String?,
        val latitude: Double,
        val longitude: Double,
        val address: String?,
        val imageUrl: String?,
        val audioUrl: String?,
        val visitDurationMin: Int,
        val pointsReward: Int,
        val isActive: Boolean,
        val tagIds: List<String>?
    )

    private fun validatePoiPayload(request: AdminUpsertPoiRequest): ValidatedPoiPayload {
        val title = request.title.trim()
        if (title.isEmpty() || title.length > 150) {
            throw ValidationException("title must be between 1 and 150 characters")
        }
        val description = request.description.trim()
        if (description.isEmpty()) {
            throw ValidationException("description must not be blank")
        }
        val shortDescription = request.shortDescription?.trim()?.takeIf { it.isNotEmpty() }
        if (shortDescription != null && shortDescription.length > 255) {
            throw ValidationException("shortDescription must not exceed 255 characters")
        }
        if (!GeoUtils.isValidCoordinate(request.latitude, request.longitude)) {
            throw ValidationException("Invalid latitude/longitude coordinates")
        }
        val address = request.address?.trim()?.takeIf { it.isNotEmpty() }
        if (address != null && address.length > 255) {
            throw ValidationException("address must not exceed 255 characters")
        }
        if (request.visitDurationMin < 0) {
            throw ValidationException("visitDurationMin must be non-negative")
        }
        if (request.pointsReward < 0) {
            throw ValidationException("pointsReward must be non-negative")
        }

        val cleanTags = request.tagIds?.map { Validation.requireTagId(it.trim(), "tagIds") }?.distinct()

        return ValidatedPoiPayload(
            title = title,
            description = description,
            shortDescription = shortDescription,
            latitude = request.latitude,
            longitude = request.longitude,
            address = address,
            imageUrl = normalizeMediaField(request.imageUrl),
            audioUrl = normalizeMediaField(request.audioUrl),
            visitDurationMin = request.visitDurationMin,
            pointsReward = request.pointsReward,
            isActive = request.isActive,
            tagIds = cleanTags
        )
    }

    private data class ValidatedCollectionPayload(
        val title: String,
        val description: String?,
        val imageUrl: String?,
        val iconUrl: String?,
        val color: String,
        val difficulty: String,
        val estimatedTimeMinutes: Int,
        val orderIndex: Int,
        val isQuest: Boolean,
        val isActive: Boolean
    )

    private fun validateCollectionFields(
        title: String,
        description: String?,
        imageUrl: String?,
        iconUrl: String?,
        color: String,
        difficulty: String,
        estimatedTimeMinutes: Int,
        orderIndex: Int,
        isQuest: Boolean,
        isActive: Boolean
    ): ValidatedCollectionPayload {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || cleanTitle.length > 100) {
            throw ValidationException("title must be between 1 and 100 characters")
        }
        val cleanColor = color.trim()
        if (!HEX_COLOR_REGEX.matches(cleanColor)) {
            throw ValidationException("color must be a hex color like #FFD54F")
        }
        val cleanDifficulty = difficulty.trim().lowercase()
        if (cleanDifficulty !in ALLOWED_DIFFICULTIES) {
            throw ValidationException("difficulty must be one of: easy, medium, hard")
        }
        if (estimatedTimeMinutes < 0) {
            throw ValidationException("estimatedTimeMinutes must be non-negative")
        }
        if (orderIndex < 0) {
            throw ValidationException("orderIndex must be non-negative")
        }

        return ValidatedCollectionPayload(
            title = cleanTitle,
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            imageUrl = normalizeMediaField(imageUrl),
            iconUrl = normalizeMediaField(iconUrl),
            color = cleanColor,
            difficulty = cleanDifficulty,
            estimatedTimeMinutes = estimatedTimeMinutes,
            orderIndex = orderIndex,
            isQuest = isQuest,
            isActive = isActive
        )
    }

    private fun ResultRow.toAdminPoiDto(
        tagIds: List<String>,
        collections: List<AdminPoiCollectionRefDto>,
        viewsCount: Int,
        checkInsCount: Int,
        ratingStats: Pair<Double, Int>?
    ): AdminPoiDto {
        val rawImage = this[Pois.imageUrl]
        val normalizedImage = rawImage?.let { AppConfig.normalizeUploadRelativePath(it) }
        return AdminPoiDto(
            id = this[Pois.id],
            title = this[Pois.title],
            description = this[Pois.description],
            shortDescription = this[Pois.shortDescription],
            latitude = this[Pois.latitude].toDouble(),
            longitude = this[Pois.longitude].toDouble(),
            address = this[Pois.address],
            imageUrl = normalizedImage,
            imageFullUrl = AppConfig.buildUploadUrl(rawImage),
            audioUrl = this[Pois.audioUrl],
            visitDurationMin = this[Pois.visitDurationMin],
            pointsReward = this[Pois.pointsReward],
            isActive = this[Pois.isActive],
            tagIds = tagIds,
            collections = collections,
            viewsCount = viewsCount,
            checkInsCount = checkInsCount,
            averageRating = ratingStats?.first,
            ratingsCount = ratingStats?.second ?: 0,
            createdAt = this[Pois.createdAt].format(DATETIME_FORMATTER),
            updatedAt = this[Pois.updatedAt].format(DATETIME_FORMATTER)
        )
    }

    private fun ResultRow.toAdminCollectionDto(
        totalPois: Int,
        activePois: Int
    ): AdminCollectionDto {
        val rawImage = this[Collections.imageUrl]
        val rawIcon = this[Collections.iconUrl]
        return AdminCollectionDto(
            id = this[Collections.id],
            title = this[Collections.title],
            description = this[Collections.description],
            imageUrl = rawImage?.let { AppConfig.normalizeUploadRelativePath(it) },
            imageFullUrl = AppConfig.buildUploadUrl(rawImage),
            iconUrl = rawIcon?.let { AppConfig.normalizeUploadRelativePath(it) },
            iconFullUrl = AppConfig.buildUploadUrl(rawIcon),
            color = this[Collections.color],
            difficulty = this[Collections.difficulty],
            estimatedTimeMinutes = this[Collections.estimatedTimeMinutes],
            orderIndex = this[Collections.orderIndex],
            isQuest = this[Collections.isQuest],
            isActive = this[Collections.isActive],
            totalPois = totalPois,
            activePois = activePois,
            createdAt = this[Collections.createdAt].format(DATETIME_FORMATTER)
        )
    }

    private fun computeConversionRate(checkIns: Int, views: Int): Double {
        if (views <= 0) return 0.0
        return ((checkIns.toDouble() / views.toDouble()) * 10000.0).roundToInt() / 10000.0
    }

    private fun round2(value: Double): Double =
        (value * 100.0).roundToInt() / 100.0
}
