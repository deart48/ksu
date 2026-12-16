package algorithm

import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.*

data class GeoCoordinate(
    val latitude: Double,
    val longitude: Double
)

object GeoUtils {
    const val EARTH_RADIUS_METERS = 6_371_000.0

    fun haversineDistanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2.0).pow(2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2.0).pow(2)
        val c = 2.0 * atan2(sqrt(a), sqrt(max(0.0, 1.0 - a)))
        return EARTH_RADIUS_METERS * c
    }

    fun isValidCoordinate(latitude: Double, longitude: Double): Boolean =
        latitude.isFinite() &&
            longitude.isFinite() &&
            latitude in -90.0..90.0 &&
            longitude in -180.0..180.0
}

data class PreviousVisitSnapshot(
    val pointId: String,
    val latitude: Double,
    val longitude: Double,
    val visitedAt: LocalDateTime
)

data class GeoVerificationResult(
    val allowed: Boolean,
    val geoVerified: Boolean,
    val distanceToPointMeters: Double,
    val effectiveRadiusMeters: Double,
    val distanceFromPreviousMeters: Double? = null,
    val elapsedSeconds: Long? = null,
    val speedFromPreviousMps: Double? = null,
    val plausibilityStatus: String,
    val anomalyType: String? = null,
    val reason: String? = null
)

object GeoAntiCheat {
    const val BASE_RADIUS_METERS = 250.0
    const val MAX_ACCURACY_BONUS_METERS = 150.0
    const val WALKING_SPEED_THRESHOLD_MPS = 3.0
    const val MAX_PLAUSIBLE_SPEED_MPS = 35.0
    const val MIN_TELEPORT_DISTANCE_METERS = 500.0

    const val ANOMALY_OUT_OF_RADIUS = "OUT_OF_RADIUS"
    const val ANOMALY_TELEPORT_SUSPECTED = "TELEPORT_SUSPECTED"

    fun evaluateCheckIn(
        poiLatitude: Double,
        poiLongitude: Double,
        userLatitude: Double,
        userLongitude: Double,
        accuracyMeters: Double? = null,
        previousVisit: PreviousVisitSnapshot? = null,
        now: LocalDateTime = LocalDateTime.now(),
        subsequentVisit: PreviousVisitSnapshot? = null
    ): GeoVerificationResult {
        require(GeoUtils.isValidCoordinate(userLatitude, userLongitude)) {
            "Invalid user coordinates: ($userLatitude, $userLongitude)"
        }
        if (accuracyMeters != null) {
            require(accuracyMeters.isFinite() && accuracyMeters >= 0.0) {
                "Invalid GPS accuracyMeters: $accuracyMeters"
            }
        }

        val distanceToPoint = GeoUtils.haversineDistanceMeters(
            userLatitude,
            userLongitude,
            poiLatitude,
            poiLongitude
        )
        val accuracyBonus = (accuracyMeters ?: 0.0).coerceIn(0.0, MAX_ACCURACY_BONUS_METERS)
        val effectiveRadius = BASE_RADIUS_METERS + accuracyBonus

        var distanceFromPrev: Double? = null
        var elapsedSeconds: Long? = null
        var speedMps: Double? = null

        if (previousVisit != null) {
            val dist = GeoUtils.haversineDistanceMeters(
                previousVisit.latitude,
                previousVisit.longitude,
                userLatitude,
                userLongitude
            )
            val elapsed = abs(Duration.between(previousVisit.visitedAt, now).seconds).coerceAtLeast(1L)
            distanceFromPrev = dist
            elapsedSeconds = elapsed
            speedMps = dist / elapsed.toDouble()
        }

        var distanceToNext: Double? = null
        var elapsedToNextSeconds: Long? = null
        var speedToNextMps: Double? = null
        if (subsequentVisit != null) {
            val dist = GeoUtils.haversineDistanceMeters(
                userLatitude,
                userLongitude,
                subsequentVisit.latitude,
                subsequentVisit.longitude
            )
            val elapsed = abs(Duration.between(now, subsequentVisit.visitedAt).seconds).coerceAtLeast(1L)
            distanceToNext = dist
            elapsedToNextSeconds = elapsed
            speedToNextMps = dist / elapsed.toDouble()
        }

        if (distanceToPoint > effectiveRadius) {
            val roundedDist = distanceToPoint.roundToInt()
            val roundedLimit = effectiveRadius.roundToInt()
            return GeoVerificationResult(
                allowed = false,
                geoVerified = false,
                distanceToPointMeters = distanceToPoint,
                effectiveRadiusMeters = effectiveRadius,
                distanceFromPreviousMeters = distanceFromPrev,
                elapsedSeconds = elapsedSeconds,
                speedFromPreviousMps = speedMps,
                plausibilityStatus = ANOMALY_OUT_OF_RADIUS,
                anomalyType = ANOMALY_OUT_OF_RADIUS,
                reason = "Вы находитесь в $roundedDist м от точки (допустимый радиус $roundedLimit м)"
            )
        }

        if (distanceFromPrev != null &&
            speedMps != null &&
            distanceFromPrev > MIN_TELEPORT_DISTANCE_METERS &&
            speedMps > MAX_PLAUSIBLE_SPEED_MPS
        ) {
            val kmh = (speedMps * 3.6).roundToInt()
            return GeoVerificationResult(
                allowed = false,
                geoVerified = false,
                distanceToPointMeters = distanceToPoint,
                effectiveRadiusMeters = effectiveRadius,
                distanceFromPreviousMeters = distanceFromPrev,
                elapsedSeconds = elapsedSeconds,
                speedFromPreviousMps = speedMps,
                plausibilityStatus = ANOMALY_TELEPORT_SUSPECTED,
                anomalyType = ANOMALY_TELEPORT_SUSPECTED,
                reason = "Обнаружено аномально быстрое перемещение ($kmh км/ч за ${elapsedSeconds} с)"
            )
        }

        if (distanceToNext != null &&
            speedToNextMps != null &&
            distanceToNext > MIN_TELEPORT_DISTANCE_METERS &&
            speedToNextMps > MAX_PLAUSIBLE_SPEED_MPS
        ) {
            val kmh = (speedToNextMps * 3.6).roundToInt()
            return GeoVerificationResult(
                allowed = false,
                geoVerified = false,
                distanceToPointMeters = distanceToPoint,
                effectiveRadiusMeters = effectiveRadius,
                distanceFromPreviousMeters = distanceToNext,
                elapsedSeconds = elapsedToNextSeconds,
                speedFromPreviousMps = speedToNextMps,
                plausibilityStatus = ANOMALY_TELEPORT_SUSPECTED,
                anomalyType = ANOMALY_TELEPORT_SUSPECTED,
                reason = "Обнаружено аномально быстрое перемещение к следующей точке ($kmh км/ч за ${elapsedToNextSeconds} с)"
            )
        }

        val status = when {
            speedMps == null -> "FIRST_CHECK_IN"
            speedMps <= WALKING_SPEED_THRESHOLD_MPS -> "WALKING"
            else -> "PLAUSIBLE_TRANSIT"
        }

        return GeoVerificationResult(
            allowed = true,
            geoVerified = true,
            distanceToPointMeters = distanceToPoint,
            effectiveRadiusMeters = effectiveRadius,
            distanceFromPreviousMeters = distanceFromPrev,
            elapsedSeconds = elapsedSeconds,
            speedFromPreviousMps = speedMps,
            plausibilityStatus = status,
            anomalyType = null,
            reason = null
        )
    }
}
