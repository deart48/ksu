package repository

import algorithm.GeoAntiCheat
import algorithm.GeoUtils
import algorithm.PreviousVisitSnapshot
import config.AppConfig
import config.ResourceNotFoundException
import config.Validation
import config.ValidationException
import dto.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.javatime.CurrentDateTime
import org.jetbrains.exposed.sql.javatime.datetime
import org.jetbrains.exposed.sql.transactions.transaction
import org.slf4j.LoggerFactory
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.roundToInt

object Pois : Table("poi") {
    val id = varchar("id", 36)
    val title = varchar("title", 150)
    val description = text("description")
    val shortDescription = varchar("short_description", 255).nullable()
    val latitude = decimal("latitude", 10, 8)
    val longitude = decimal("longitude", 11, 8)
    val address = varchar("address", 255).nullable()
    val imageUrl = varchar("image_url", 255).nullable()
    val audioUrl = varchar("audio_url", 255).nullable()
    val visitDurationMin = integer("visit_duration_min").default(30)
    val pointsReward = integer("points_reward").default(10)
    val isActive = bool("is_active").default(true)
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)
    val updatedAt = datetime("updated_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(id)
}

object CollectionPois : Table("collection_poi") {
    val collectionId = varchar("collection_id", 50)
    val poiId = varchar("poi_id", 36)
    val orderIndex = integer("order_index").default(0)

    override val primaryKey = PrimaryKey(collectionId, poiId)
}

object UserPointProgress : Table("user_point_progress") {
    val userId = varchar("user_id", 36)
    val pointId = varchar("point_id", 36)
    val visited = bool("visited").default(false)
    val visitedAt = datetime("visited_at").nullable()
    val rating = short("rating").nullable()
    val notes = text("notes").nullable()
    val checkInLatitude = decimal("check_in_latitude", 10, 8).nullable()
    val checkInLongitude = decimal("check_in_longitude", 11, 8).nullable()
    val checkInAccuracyMeters = double("check_in_accuracy_meters").nullable()
    val geoVerified = bool("geo_verified").default(false)

    override val primaryKey = PrimaryKey(userId, pointId)
}

object GeoAnomalies : Table("geo_anomalies") {
    val id = varchar("id", 36)
    val userId = varchar("user_id", 36)
    val pointId = varchar("point_id", 36)
    val prevPointId = varchar("prev_point_id", 36).nullable()
    val prevLat = double("prev_lat").nullable()
    val prevLon = double("prev_lon").nullable()
    val prevVisitedAt = datetime("prev_visited_at").nullable()
    val currLat = double("curr_lat")
    val currLon = double("curr_lon")
    val distanceToPointMeters = double("distance_to_point_meters")
    val distanceFromPrevMeters = double("distance_from_prev_meters").nullable()
    val elapsedSeconds = long("elapsed_seconds").nullable()
    val speedMps = double("speed_mps").nullable()
    val anomalyType = varchar("anomaly_type", 32)
    val details = text("details").nullable()
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(id)
}

object PointRepository {
    private val logger = LoggerFactory.getLogger("GeoAntiCheat")
    private const val MAX_FUTURE_SKEW_SECONDS = 300L
    private const val MAX_OFFLINE_AGE_DAYS = 30L

    fun parseClientRecordedAt(
        raw: String?,
        serverNow: LocalDateTime = LocalDateTime.now()
    ): LocalDateTime {
        val clean = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return serverNow
        val parsed = try {
            if (clean.matches(Regex("^-?\\d+$"))) {
                val epochMillis = clean.toLongOrNull()
                    ?: throw ValidationException("Invalid clientRecordedAt epoch milliseconds")
                if (epochMillis <= 0L) {
                    throw ValidationException("clientRecordedAt epoch milliseconds must be positive")
                }
                LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault())
            } else {
                runCatching {
                    LocalDateTime.ofInstant(
                        OffsetDateTime.parse(clean).toInstant(),
                        ZoneId.systemDefault()
                    )
                }.recoverCatching {
                    LocalDateTime.ofInstant(
                        Instant.parse(clean),
                        ZoneId.systemDefault()
                    )
                }.recoverCatching {
                    LocalDateTime.parse(clean, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                }.getOrThrow()
            }
        } catch (ex: ValidationException) {
            throw ex
        } catch (_: Exception) {
            throw ValidationException("Invalid clientRecordedAt: expected ISO-8601 timestamp or epoch milliseconds")
        }

        if (parsed.isAfter(serverNow.plusSeconds(MAX_FUTURE_SKEW_SECONDS))) {
            throw ValidationException("clientRecordedAt cannot be more than $MAX_FUTURE_SKEW_SECONDS seconds in the future")
        }
        if (parsed.isBefore(serverNow.minusDays(MAX_OFFLINE_AGE_DAYS))) {
            throw ValidationException("clientRecordedAt is too old (maximum offline sync age is $MAX_OFFLINE_AGE_DAYS days)")
        }
        return parsed
    }

    fun getPoints(questId: String?, userId: String?): List<PointDto> {
        if (questId != null) {
            Validation.requireCollectionId(questId, "questId")
        }
        if (userId != null) {
            Validation.requireUuid(userId, "userId")
        }

        return transaction {
            val visitedPoints = if (userId != null) {
                UserPointProgress
                    .select(UserPointProgress.pointId, UserPointProgress.visited)
                    .where { UserPointProgress.userId eq userId }
                    .associate { it[UserPointProgress.pointId] to it[UserPointProgress.visited] }
            } else {
                emptyMap()
            }

            val joined = CollectionPois
                .innerJoin(Pois, { CollectionPois.poiId }, { Pois.id })
                .innerJoin(Collections, { CollectionPois.collectionId }, { Collections.id })

            val query = if (questId != null) {
                joined.selectAll().where {
                    (CollectionPois.collectionId eq questId) and
                        (Pois.isActive eq true) and
                        (Collections.isActive eq true)
                }
            } else {
                joined.selectAll().where {
                    (Pois.isActive eq true) and (Collections.isActive eq true)
                }
            }

            query
                .orderBy(
                    Collections.orderIndex to SortOrder.ASC,
                    CollectionPois.collectionId to SortOrder.ASC,
                    CollectionPois.orderIndex to SortOrder.ASC
                )
                .map { row ->
                    row.toPointDto(
                        isVisited = visitedPoints[row[Pois.id]] == true,
                        includeQuestMeta = false
                    )
                }
        }
    }

    fun getVisiblePoints(userId: String): List<PointDto> {
        Validation.requireUuid(userId, "userId")
        return transaction {
            val enabledCollectionIds = UserQuestProgress
                .select(UserQuestProgress.questId)
                .where {
                    (UserQuestProgress.userId eq userId) and
                        (UserQuestProgress.isEnabled eq true)
                }
                .map { it[UserQuestProgress.questId] }

            if (enabledCollectionIds.isEmpty()) {
                return@transaction emptyList()
            }

            val visitedPoints = UserPointProgress
                .select(UserPointProgress.pointId, UserPointProgress.visited)
                .where { UserPointProgress.userId eq userId }
                .associate { it[UserPointProgress.pointId] to it[UserPointProgress.visited] }

            CollectionPois
                .innerJoin(Pois, { CollectionPois.poiId }, { Pois.id })
                .innerJoin(Collections, { CollectionPois.collectionId }, { Collections.id })
                .selectAll()
                .where {
                    (CollectionPois.collectionId inList enabledCollectionIds) and
                        (Pois.isActive eq true) and
                        (Collections.isActive eq true)
                }
                .orderBy(
                    Collections.orderIndex to SortOrder.ASC,
                    CollectionPois.orderIndex to SortOrder.ASC
                )
                .map { row ->
                    row.toPointDto(
                        isVisited = visitedPoints[row[Pois.id]] == true,
                        includeQuestMeta = true
                    )
                }
        }
    }

    /**
     * Legacy helper preserved for backwards compatibility with existing tests/callers.
     */
    fun togglePointVisited(userId: String, pointId: String): Boolean =
        togglePointVisitedWithGeo(userId = userId, pointId = pointId, request = null).visited

    /**
     * Geo-aware visit verification & toggle:
     * - If `latitude`/`longitude` are supplied when marking visited, runs server-side radius check
     *   plus plausible velocity check against the user's previous `visited_at` coordinates.
     * - Logs anomalies to `geo_anomalies` + structured log and refuses check-in (`anomalyDetected = true`).
     * - When coordinates are omitted (manual toggle), keeps legacy behavior cleanly.
     */
    fun togglePointVisitedWithGeo(
        userId: String,
        pointId: String,
        request: VisitToggleRequest? = null,
        now: LocalDateTime = LocalDateTime.now()
    ): VisitToggleResponse {
        Validation.requireUuid(userId, "userId")
        Validation.requirePointId(pointId, "pointId")

        val hasLat = request?.latitude != null
        val hasLon = request?.longitude != null
        if (hasLat != hasLon) {
            throw ValidationException("latitude and longitude must be provided together")
        }
        if (hasLat && hasLon) {
            val lat = request!!.latitude!!
            val lon = request.longitude!!
            if (!GeoUtils.isValidCoordinate(lat, lon)) {
                throw ValidationException("Invalid GPS coordinates")
            }
            val acc = request.accuracyMeters
            if (acc != null && (!acc.isFinite() || acc < 0.0)) {
                throw ValidationException("accuracyMeters must be non-negative")
            }
        }

        val effectiveTime = parseClientRecordedAt(request?.clientRecordedAt, now)

        val state = transaction {
            val poiRow = Pois
                .select(Pois.id, Pois.latitude, Pois.longitude)
                .where { (Pois.id eq pointId) and (Pois.isActive eq true) }
                .singleOrNull()
                ?: throw ResourceNotFoundException("Point '$pointId' not found")

            val currentlyVisited = UserPointProgress
                .select(UserPointProgress.visited)
                .where {
                    (UserPointProgress.userId eq userId) and
                        (UserPointProgress.pointId eq pointId)
                }
                .singleOrNull()
                ?.get(UserPointProgress.visited) ?: false

            val targetVisited = request?.visited ?: !currentlyVisited

            if (targetVisited && hasLat && hasLon) {
                val prevRow = UserPointProgress
                    .innerJoin(Pois, { UserPointProgress.pointId }, { Pois.id })
                    .select(
                        UserPointProgress.pointId,
                        UserPointProgress.visitedAt,
                        UserPointProgress.checkInLatitude,
                        UserPointProgress.checkInLongitude,
                        Pois.latitude,
                        Pois.longitude
                    )
                    .where {
                        (UserPointProgress.userId eq userId) and
                            (UserPointProgress.visited eq true) and
                            UserPointProgress.visitedAt.isNotNull() and
                            (UserPointProgress.visitedAt lessEq effectiveTime) and
                            (UserPointProgress.pointId neq pointId)
                    }
                    .orderBy(UserPointProgress.visitedAt to SortOrder.DESC)
                    .limit(1)
                    .singleOrNull()

                val nextRow = UserPointProgress
                    .innerJoin(Pois, { UserPointProgress.pointId }, { Pois.id })
                    .select(
                        UserPointProgress.pointId,
                        UserPointProgress.visitedAt,
                        UserPointProgress.checkInLatitude,
                        UserPointProgress.checkInLongitude,
                        Pois.latitude,
                        Pois.longitude
                    )
                    .where {
                        (UserPointProgress.userId eq userId) and
                            (UserPointProgress.visited eq true) and
                            UserPointProgress.visitedAt.isNotNull() and
                            (UserPointProgress.visitedAt greater effectiveTime) and
                            (UserPointProgress.pointId neq pointId)
                    }
                    .orderBy(UserPointProgress.visitedAt to SortOrder.ASC)
                    .limit(1)
                    .singleOrNull()

                fun ResultRow.toVisitSnapshot(): PreviousVisitSnapshot {
                    val vLat = (this[UserPointProgress.checkInLatitude] ?: this[Pois.latitude]).toDouble()
                    val vLon = (this[UserPointProgress.checkInLongitude] ?: this[Pois.longitude]).toDouble()
                    return PreviousVisitSnapshot(
                        pointId = this[UserPointProgress.pointId],
                        latitude = vLat,
                        longitude = vLon,
                        visitedAt = this[UserPointProgress.visitedAt]!!
                    )
                }

                val previousVisit = prevRow?.toVisitSnapshot()
                val subsequentVisit = nextRow?.toVisitSnapshot()

                val geoEval = GeoAntiCheat.evaluateCheckIn(
                    poiLatitude = poiRow[Pois.latitude].toDouble(),
                    poiLongitude = poiRow[Pois.longitude].toDouble(),
                    userLatitude = request!!.latitude!!,
                    userLongitude = request.longitude!!,
                    accuracyMeters = request.accuracyMeters,
                    previousVisit = previousVisit,
                    now = effectiveTime,
                    subsequentVisit = subsequentVisit
                )

                if (!geoEval.allowed) {
                    val anomalyId = UUID.randomUUID().toString()
                    val referenceVisit = if (geoEval.anomalyType == GeoAntiCheat.ANOMALY_TELEPORT_SUSPECTED &&
                        subsequentVisit != null &&
                        (previousVisit == null || geoEval.elapsedSeconds != null)
                    ) {
                        previousVisit ?: subsequentVisit
                    } else {
                        previousVisit
                    }
                    GeoAnomalies.insert {
                        it[id] = anomalyId
                        it[GeoAnomalies.userId] = userId
                        it[GeoAnomalies.pointId] = pointId
                        it[prevPointId] = referenceVisit?.pointId
                        it[prevLat] = referenceVisit?.latitude
                        it[prevLon] = referenceVisit?.longitude
                        it[prevVisitedAt] = referenceVisit?.visitedAt
                        it[currLat] = request.latitude
                        it[currLon] = request.longitude
                        it[distanceToPointMeters] = geoEval.distanceToPointMeters
                        it[distanceFromPrevMeters] = geoEval.distanceFromPreviousMeters
                        it[elapsedSeconds] = geoEval.elapsedSeconds
                        it[speedMps] = geoEval.speedFromPreviousMps
                        it[anomalyType] = geoEval.anomalyType ?: GeoAntiCheat.ANOMALY_OUT_OF_RADIUS
                        it[details] = geoEval.reason
                        it[createdAt] = now
                    }
                    logger.warn(
                        "Geo anomaly detected: type={} userId={} pointId={} distToPoint={}m distFromPrev={}m elapsed={}s speed={}m/s",
                        geoEval.anomalyType,
                        userId,
                        pointId,
                        geoEval.distanceToPointMeters.roundToInt(),
                        geoEval.distanceFromPreviousMeters?.roundToInt(),
                        geoEval.elapsedSeconds,
                        geoEval.speedFromPreviousMps?.let { s -> (s * 100.0).roundToInt() / 100.0 }
                    )

                    return@transaction VisitToggleResponse(
                        visited = currentlyVisited,
                        geoVerified = false,
                        distanceToPointMeters = round2(geoEval.distanceToPointMeters),
                        effectiveRadiusMeters = round2(geoEval.effectiveRadiusMeters),
                        distanceFromPreviousMeters = geoEval.distanceFromPreviousMeters?.let(::round2),
                        elapsedSeconds = geoEval.elapsedSeconds,
                        speedFromPreviousMps = geoEval.speedFromPreviousMps?.let(::round2),
                        plausibilityStatus = geoEval.plausibilityStatus,
                        anomalyDetected = true,
                        anomalyReason = geoEval.reason
                    )
                }

                // Geo-verified check-in passed
                upsertPointProgressInTx(
                    userId = userId,
                    pointId = pointId,
                    visited = true,
                    now = effectiveTime,
                    checkInLat = request.latitude,
                    checkInLon = request.longitude,
                    accuracyMeters = request.accuracyMeters,
                    geoVerified = true
                )
                syncCollectionProgressInTx(userId, pointId, effectiveTime)
                UserRepository.updateActivityStreakInTx(userId, effectiveTime.toLocalDate(), effectiveTime)
                AchievementRepository.evaluateAndGetInTx(userId, effectiveTime)

                return@transaction VisitToggleResponse(
                    visited = true,
                    geoVerified = true,
                    distanceToPointMeters = round2(geoEval.distanceToPointMeters),
                    effectiveRadiusMeters = round2(geoEval.effectiveRadiusMeters),
                    distanceFromPreviousMeters = geoEval.distanceFromPreviousMeters?.let(::round2),
                    elapsedSeconds = geoEval.elapsedSeconds,
                    speedFromPreviousMps = geoEval.speedFromPreviousMps?.let(::round2),
                    plausibilityStatus = geoEval.plausibilityStatus,
                    anomalyDetected = false,
                    anomalyReason = null,
                    recordedAt = effectiveTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                )
            }

            // Manual toggle without GPS coordinates or un-visiting
            upsertPointProgressInTx(
                userId = userId,
                pointId = pointId,
                visited = targetVisited,
                now = effectiveTime,
                checkInLat = null,
                checkInLon = null,
                accuracyMeters = null,
                geoVerified = false
            )
            syncCollectionProgressInTx(userId, pointId, effectiveTime)
            if (targetVisited) {
                UserRepository.updateActivityStreakInTx(userId, effectiveTime.toLocalDate(), effectiveTime)
                AchievementRepository.evaluateAndGetInTx(userId, effectiveTime)
            }

            VisitToggleResponse(
                visited = targetVisited,
                geoVerified = false,
                plausibilityStatus = if (targetVisited) "MANUAL" else "UNVISITED",
                anomalyDetected = false,
                recordedAt = if (targetVisited) effectiveTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) else null
            )
        }

        return state
    }

    /**
     * Idempotently sets a user's visit state for [pointId] via SQL UPSERT (`ON CONFLICT DO UPDATE`).
     */
    fun setPointVisited(userId: String, pointId: String, visited: Boolean): Boolean {
        Validation.requireUuid(userId, "userId")
        Validation.requirePointId(pointId, "pointId")

        return transaction {
            ensurePoiExists(pointId)
            val now = LocalDateTime.now()
            upsertPointProgressInTx(
                userId = userId,
                pointId = pointId,
                visited = visited,
                now = now,
                checkInLat = null,
                checkInLon = null,
                accuracyMeters = null,
                geoVerified = false
            )
            syncCollectionProgressInTx(userId, pointId, now)
            if (visited) {
                UserRepository.updateActivityStreakInTx(userId, now.toLocalDate(), now)
                AchievementRepository.evaluateAndGetInTx(userId, now)
            }
            visited
        }
    }

    fun getUserGeoAnomalies(userId: String, limit: Int = 50): List<GeoAnomalyDto> {
        Validation.requireUuid(userId, "userId")
        return transaction {
            GeoAnomalies
                .innerJoin(Pois, { GeoAnomalies.pointId }, { Pois.id })
                .selectAll()
                .where { GeoAnomalies.userId eq userId }
                .orderBy(GeoAnomalies.createdAt to SortOrder.DESC)
                .limit(limit.coerceIn(1, 200))
                .map { row ->
                    GeoAnomalyDto(
                        id = row[GeoAnomalies.id],
                        pointId = row[GeoAnomalies.pointId],
                        pointTitle = row[Pois.title],
                        prevPointId = row[GeoAnomalies.prevPointId],
                        distanceToPointMeters = round2(row[GeoAnomalies.distanceToPointMeters]),
                        distanceFromPreviousMeters = row[GeoAnomalies.distanceFromPrevMeters]?.let(::round2),
                        elapsedSeconds = row[GeoAnomalies.elapsedSeconds],
                        speedMps = row[GeoAnomalies.speedMps]?.let(::round2),
                        anomalyType = row[GeoAnomalies.anomalyType],
                        details = row[GeoAnomalies.details],
                        createdAt = row[GeoAnomalies.createdAt].format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                    )
                }
        }
    }

    fun ratePoint(
        userId: String,
        pointId: String,
        rating: Int,
        notes: String?
    ): PointReviewsResponse {
        Validation.requireUuid(userId, "userId")
        Validation.requirePointId(pointId, "pointId")
        if (rating !in 1..5) {
            throw ValidationException("Rating must be between 1 and 5")
        }
        val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanNotes != null && cleanNotes.length > 2000) {
            throw ValidationException("Review text must not exceed 2000 characters")
        }

        transaction {
            ensurePoiExists(pointId)
            UserPointProgress.upsert(
                keys = arrayOf(UserPointProgress.userId, UserPointProgress.pointId),
                onUpdateExclude = listOf(
                    UserPointProgress.visited,
                    UserPointProgress.visitedAt,
                    UserPointProgress.checkInLatitude,
                    UserPointProgress.checkInLongitude,
                    UserPointProgress.checkInAccuracyMeters,
                    UserPointProgress.geoVerified
                )
            ) {
                it[UserPointProgress.userId] = userId
                it[UserPointProgress.pointId] = pointId
                it[UserPointProgress.visited] = false
                it[UserPointProgress.visitedAt] = null
                it[UserPointProgress.rating] = rating.toShort()
                it[UserPointProgress.notes] = cleanNotes
                it[UserPointProgress.geoVerified] = false
            }
        }
        return getPointReviews(pointId)
    }

    fun getPointReviews(pointId: String): PointReviewsResponse {
        Validation.requirePointId(pointId, "pointId")
        return transaction {
            ensurePoiExists(pointId)

            val rows = UserPointProgress
                .innerJoin(Users, { UserPointProgress.userId }, { Users.id })
                .select(
                    Users.id,
                    Users.name,
                    Users.avatarUrl,
                    UserPointProgress.rating,
                    UserPointProgress.notes,
                    UserPointProgress.visitedAt
                )
                .where {
                    (UserPointProgress.pointId eq pointId) and
                        UserPointProgress.rating.isNotNull() and
                        (Users.isActive eq true)
                }
                .orderBy(UserPointProgress.visitedAt to SortOrder.DESC, Users.name to SortOrder.ASC)
                .toList()

            val reviews = rows.map { row ->
                PointReviewDto(
                    userId = row[Users.id],
                    userName = row[Users.name],
                    userAvatarFullUrl = AppConfig.buildUploadUrl(row[Users.avatarUrl]),
                    rating = row[UserPointProgress.rating]!!.toInt(),
                    notes = row[UserPointProgress.notes],
                    visitedAt = row[UserPointProgress.visitedAt]?.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                )
            }

            val avg = if (reviews.isNotEmpty()) {
                round2(reviews.map { it.rating }.average())
            } else {
                null
            }

            PointReviewsResponse(
                pointId = pointId,
                averageRating = avg,
                ratingsCount = reviews.size,
                reviews = reviews
            )
        }
    }

    private fun ensurePoiExists(pointId: String) {
        val exists = Pois
            .select(Pois.id)
            .where { (Pois.id eq pointId) and (Pois.isActive eq true) }
            .any()
        if (!exists) {
            throw ResourceNotFoundException("Point '$pointId' not found")
        }
    }

    private fun upsertPointProgressInTx(
        userId: String,
        pointId: String,
        visited: Boolean,
        now: LocalDateTime,
        checkInLat: Double?,
        checkInLon: Double?,
        accuracyMeters: Double?,
        geoVerified: Boolean
    ) {
        val visitedAtVal = if (visited) now else null
        val latBd = checkInLat?.let { BigDecimal.valueOf(it).setScale(8, RoundingMode.HALF_UP) }
        val lonBd = checkInLon?.let { BigDecimal.valueOf(it).setScale(8, RoundingMode.HALF_UP) }

        UserPointProgress.upsert(
            keys = arrayOf(UserPointProgress.userId, UserPointProgress.pointId),
            onUpdateExclude = listOf(UserPointProgress.rating, UserPointProgress.notes)
        ) {
            it[UserPointProgress.userId] = userId
            it[UserPointProgress.pointId] = pointId
            it[UserPointProgress.visited] = visited
            it[UserPointProgress.visitedAt] = visitedAtVal
            it[UserPointProgress.checkInLatitude] = latBd
            it[UserPointProgress.checkInLongitude] = lonBd
            it[UserPointProgress.checkInAccuracyMeters] = accuracyMeters
            it[UserPointProgress.geoVerified] = geoVerified
        }
    }

    private fun syncCollectionProgressInTx(userId: String, pointId: String, now: LocalDateTime) {
        val collectionIds = CollectionPois
            .select(CollectionPois.collectionId)
            .where { CollectionPois.poiId eq pointId }
            .map { it[CollectionPois.collectionId] }

        if (collectionIds.isEmpty()) return

        val totalByCollection = QuestRepository.countActivePoisByCollection(collectionIds)
        val visitedCountExpr = Pois.id.count()
        val pointsSumExpr = Pois.pointsReward.sum()

        val visitedStatsByCollection = UserPointProgress
            .innerJoin(CollectionPois, { UserPointProgress.pointId }, { CollectionPois.poiId })
            .innerJoin(Pois, { CollectionPois.poiId }, { Pois.id })
            .select(CollectionPois.collectionId, visitedCountExpr, pointsSumExpr)
            .where {
                (UserPointProgress.userId eq userId) and
                    (UserPointProgress.visited eq true) and
                    (Pois.isActive eq true) and
                    (CollectionPois.collectionId inList collectionIds)
            }
            .groupBy(CollectionPois.collectionId)
            .associate {
                it[CollectionPois.collectionId] to Pair(
                    it[visitedCountExpr].toInt(),
                    it[pointsSumExpr] ?: 0
                )
            }

        for (collectionId in collectionIds) {
            val total = totalByCollection[collectionId] ?: 0
            val (completed, earned) = visitedStatsByCollection[collectionId] ?: (0 to 0)
            val completedAtVal = if (total > 0 && completed >= total) now else null

            UserQuestProgress.upsert(
                keys = arrayOf(UserQuestProgress.userId, UserQuestProgress.questId),
                onUpdateExclude = listOf(
                    UserQuestProgress.isSelected,
                    UserQuestProgress.isEnabled,
                    UserQuestProgress.startedAt
                )
            ) {
                it[UserQuestProgress.userId] = userId
                it[UserQuestProgress.questId] = collectionId
                it[UserQuestProgress.isSelected] = false
                it[UserQuestProgress.isEnabled] = false
                it[UserQuestProgress.completedPoints] = completed
                it[UserQuestProgress.totalPointsEarned] = earned
                it[UserQuestProgress.startedAt] = now
                it[UserQuestProgress.completedAt] = completedAtVal
                it[UserQuestProgress.lastActivityAt] = now
            }
        }
    }

    internal fun ResultRow.toPointDto(isVisited: Boolean, includeQuestMeta: Boolean): PointDto {
        val rawImageUrl = this[Pois.imageUrl]
        val normalizedImageUrl = rawImageUrl?.let { AppConfig.normalizeUploadRelativePath(it) }
        return PointDto(
            id = this[Pois.id],
            questId = this[CollectionPois.collectionId],
            title = this[Pois.title],
            description = this[Pois.description],
            shortDescription = this[Pois.shortDescription],
            latitude = this[Pois.latitude].toDouble(),
            longitude = this[Pois.longitude].toDouble(),
            address = this[Pois.address],
            imageUrl = normalizedImageUrl,
            imageFullUrl = AppConfig.buildUploadUrl(rawImageUrl),
            audioUrl = this[Pois.audioUrl],
            visitDurationMin = this[Pois.visitDurationMin],
            orderIndex = this[CollectionPois.orderIndex],
            pointsReward = this[Pois.pointsReward],
            visited = if (isVisited) 1 else 0,
            questTitle = if (includeQuestMeta) this[Collections.title] else null,
            questColor = if (includeQuestMeta) this[Collections.color] else null
        )
    }

    private fun round2(value: Double): Double =
        (value * 100.0).roundToInt() / 100.0
}
