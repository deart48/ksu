package repository

import algorithm.GeoCoordinate
import algorithm.GeoUtils
import algorithm.TspAlgorithm
import algorithm.TspNode
import algorithm.TspSolver
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import config.ResourceNotFoundException
import config.Validation
import config.ValidationException
import dto.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.javatime.CurrentDateTime
import org.jetbrains.exposed.sql.javatime.datetime
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.transaction
import repository.PointRepository.toPointDto
import java.sql.Timestamp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.roundToInt

object SavedRoutes : Table("saved_routes") {
    val id = varchar("id", 36)
    val userId = varchar("user_id", 36)
    val title = varchar("title", 150)
    val poiIds = text("poi_ids")
    val totalDistanceMeters = double("total_distance_meters").default(0.0)
    val algorithm = varchar("algorithm", 32).default("2-opt")
    val createdAt = datetime("created_at").defaultExpression(CurrentDateTime)

    override val primaryKey = PrimaryKey(id)
}

object SavedRouteRepository {
    private val gson = Gson()
    private val stringListType = object : TypeToken<List<String>>() {}.type

    fun optimizeRoute(
        userId: String?,
        request: OptimizeRouteRequest
    ): OptimizeRouteResponse {
        if (userId != null) {
            Validation.requireUuid(userId, "userId")
        }
        val cleanIds = request.poiIds
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (cleanIds.isEmpty()) {
            throw ValidationException("poiIds must contain at least one POI")
        }
        cleanIds.forEach { Validation.requirePointId(it, "poiIds") }

        val algorithm = TspAlgorithm.fromApiName(request.algorithm)
            ?: throw ValidationException("Unsupported TSP algorithm '${request.algorithm}'. Use nearest_neighbor, 2-opt, exact, or auto")

        if (algorithm == TspAlgorithm.EXACT && cleanIds.size > TspSolver.MAX_EXACT_NODES) {
            throw ValidationException("Exact TSP is supported for at most ${TspSolver.MAX_EXACT_NODES} points")
        }

        val startCoord = when {
            request.startLatitude == null && request.startLongitude == null -> null
            request.startLatitude != null && request.startLongitude != null -> {
                if (!GeoUtils.isValidCoordinate(request.startLatitude, request.startLongitude)) {
                    throw ValidationException("Invalid start coordinates")
                }
                GeoCoordinate(request.startLatitude, request.startLongitude)
            }
            else -> throw ValidationException("startLatitude and startLongitude must be provided together")
        }

        val pointDtosById = transaction {
            val visitedSet = if (userId != null) {
                UserPointProgress
                    .select(UserPointProgress.pointId)
                    .where {
                        (UserPointProgress.userId eq userId) and
                            (UserPointProgress.visited eq true) and
                            (UserPointProgress.pointId inList cleanIds)
                    }
                    .map { it[UserPointProgress.pointId] }
                    .toSet()
            } else {
                emptySet()
            }

            val rows = CollectionPois
                .innerJoin(Pois, { CollectionPois.poiId }, { Pois.id })
                .innerJoin(Collections, { CollectionPois.collectionId }, { Collections.id })
                .selectAll()
                .where { (Pois.id inList cleanIds) and (Pois.isActive eq true) }
                .orderBy(Collections.orderIndex to SortOrder.ASC, CollectionPois.orderIndex to SortOrder.ASC)
                .toList()

            val map = linkedMapOf<String, PointDto>()
            for (row in rows) {
                val pid = row[Pois.id]
                if (!map.containsKey(pid)) {
                    map[pid] = row.toPointDto(
                        isVisited = pid in visitedSet,
                        includeQuestMeta = true
                    )
                }
            }
            map
        }

        val missing = cleanIds.filterNot { pointDtosById.containsKey(it) }
        if (missing.isNotEmpty()) {
            throw ResourceNotFoundException("POI not found: ${missing.first()}")
        }

        val orderedInputDtos = cleanIds.map { pointDtosById.getValue(it) }
        val tspNodes = orderedInputDtos.map {
            TspNode(
                id = it.id,
                title = it.title,
                latitude = it.latitude,
                longitude = it.longitude
            )
        }

        val bundle = TspSolver.optimizeAndCompare(
            nodes = tspNodes,
            algorithm = algorithm,
            start = startCoord
        )

        val selected = bundle.selectedResult
        val orderedDtos = selected.orderedNodes.map { pointDtosById.getValue(it.id) }
        val originalRounded = round2(bundle.originalDistanceMeters)
        val selectedRounded = round2(selected.totalDistanceMeters)

        return OptimizeRouteResponse(
            algorithmUsed = selected.algorithm,
            orderedPoiIds = selected.orderedNodes.map { it.id },
            points = orderedDtos,
            totalDistanceMeters = selectedRounded,
            originalDistanceMeters = originalRounded,
            improvementPercent = TspSolver.improvementPercent(bundle.originalDistanceMeters, selected.totalDistanceMeters),
            computationTimeMs = selected.computationTimeMs,
            comparisons = bundle.comparisons.map { run ->
                TspAlgorithmComparisonDto(
                    algorithm = run.algorithm,
                    totalDistanceMeters = round2(run.totalDistanceMeters),
                    improvementVsOriginalPercent = TspSolver.improvementPercent(
                        bundle.originalDistanceMeters,
                        run.totalDistanceMeters
                    ),
                    computationTimeMs = run.computationTimeMs,
                    orderedPoiIds = run.orderedNodes.map { it.id }
                )
            }
        )
    }

    fun getUserRoutes(userId: String): List<SavedRouteDto> {
        Validation.requireUuid(userId, "userId")
        return transaction {
            SavedRoutes
                .selectAll()
                .where { SavedRoutes.userId eq userId }
                .orderBy(SavedRoutes.createdAt to SortOrder.DESC)
                .map { row ->
                    val idsJson = row[SavedRoutes.poiIds]
                    val parsedIds: List<String> = runCatching {
                        gson.fromJson<List<String>>(idsJson, stringListType)
                    }.getOrElse { emptyList() }
                    SavedRouteDto(
                        id = row[SavedRoutes.id],
                        title = row[SavedRoutes.title],
                        poiIds = parsedIds,
                        totalDistanceMeters = round2(row[SavedRoutes.totalDistanceMeters]),
                        algorithm = row[SavedRoutes.algorithm],
                        createdAt = row[SavedRoutes.createdAt].format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                    )
                }
        }
    }

    fun createSavedRoute(
        userId: String,
        request: CreateSavedRouteRequest
    ): SavedRouteDto {
        Validation.requireUuid(userId, "userId")
        val title = request.title.trim()
        if (title.isEmpty() || title.length > 150) {
            throw ValidationException("Route title must be between 1 and 150 characters")
        }
        val cleanIds = request.poiIds.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanIds.isEmpty()) {
            throw ValidationException("poiIds must not be empty")
        }
        cleanIds.forEach { Validation.requirePointId(it, "poiIds") }

        val algorithm = TspAlgorithm.fromApiName(request.algorithm)?.apiName ?: "2-opt"

        val routeId = UUID.randomUUID().toString()
        val now = LocalDateTime.now()

        val computedDistance = transaction {
            val coordById = Pois
                .select(Pois.id, Pois.latitude, Pois.longitude)
                .where { (Pois.id inList cleanIds.distinct()) and (Pois.isActive eq true) }
                .associate {
                    it[Pois.id] to TspNode(
                        id = it[Pois.id],
                        title = it[Pois.id],
                        latitude = it[Pois.latitude].toDouble(),
                        longitude = it[Pois.longitude].toDouble()
                    )
                }

            val missing = cleanIds.firstOrNull { !coordById.containsKey(it) }
            if (missing != null) {
                throw ResourceNotFoundException("POI '$missing' not found")
            }

            val distance = request.totalDistanceMeters?.takeIf { it.isFinite() && it >= 0.0 }
                ?: TspSolver.totalRouteDistanceMeters(cleanIds.map { coordById.getValue(it) })

            val poiIdsJson = gson.toJson(cleanIds)
            val isPostgres = TransactionManager.current().db.vendor.equals("PostgreSQL", ignoreCase = true)
            val jsonCast = if (isPostgres) "CAST(? AS jsonb)" else "?"
            val sql = """
                INSERT INTO saved_routes (id, user_id, title, poi_ids, total_distance_meters, algorithm, created_at)
                VALUES (?, ?, ?, $jsonCast, ?, ?, ?)
            """.trimIndent()

            val conn = TransactionManager.current().connection
            val stmt = conn.prepareStatement(sql, false)
            try {
                stmt.fillParameters(
                    listOf(
                        VarCharColumnType(36) to routeId,
                        VarCharColumnType(36) to userId,
                        VarCharColumnType(150) to title,
                        TextColumnType() to poiIdsJson,
                        DoubleColumnType() to distance,
                        VarCharColumnType(32) to algorithm,
                        org.jetbrains.exposed.sql.javatime.JavaLocalDateTimeColumnType() to now
                    )
                )
                stmt.executeUpdate()
            } finally {
                stmt.closeIfPossible()
            }

            distance
        }

        return SavedRouteDto(
            id = routeId,
            title = title,
            poiIds = cleanIds,
            totalDistanceMeters = round2(computedDistance),
            algorithm = algorithm,
            createdAt = now.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        )
    }

    fun deleteSavedRoute(userId: String, routeId: String): Boolean {
        Validation.requireUuid(userId, "userId")
        Validation.requireUuid(routeId, "routeId")
        return transaction {
            SavedRoutes.deleteWhere {
                (SavedRoutes.id eq routeId) and (SavedRoutes.userId eq userId)
            } > 0
        }
    }

    private fun round2(value: Double): Double =
        (value * 100.0).roundToInt() / 100.0
}
