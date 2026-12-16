package routes

import com.google.gson.Gson
import config.Security
import config.Validation
import config.ValidationException
import config.authenticatedUserId
import config.requireUserId
import dto.ApiResponse
import dto.PointRatingRequest
import dto.VisitToggleRequest
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import repository.PointRepository
import repository.RecommenderRepository

private val pointGson = Gson()

fun Route.pointRoutes() {
    route("/points") {
        // Public catalog with optional JWT user progress
        authenticate(Security.JWT_AUTH_NAME, optional = true) {
            get {
                val questId = call.request.queryParameters["questId"]?.takeIf { it.isNotBlank() }
                val userId = call.authenticatedUserId()
                val points = PointRepository.getPoints(questId, userId)
                call.respond(points)
            }

            get("/{pointId}/reviews") {
                val pointId = Validation.requirePointId(call.parameters["pointId"], "pointId")
                val reviews = PointRepository.getPointReviews(pointId)
                call.respond(ApiResponse(success = true, data = reviews))
            }

            post("/{pointId}/view") {
                val pointId = Validation.requirePointId(call.parameters["pointId"], "pointId")
                val userId = call.authenticatedUserId()
                val (viewId, totalViews) = RecommenderRepository.recordPoiView(pointId, userId)
                call.respond(
                    HttpStatusCode.Created,
                    ApiResponse(
                        success = true,
                        data = mapOf("viewId" to viewId, "viewsCount" to totalViews)
                    )
                )
            }
        }

        authenticate(Security.JWT_AUTH_NAME) {
            get("/visible") {
                val userId = call.requireUserId()
                val points = PointRepository.getVisiblePoints(userId)
                call.respond(points)
            }

            get("/anomalies") {
                val userId = call.requireUserId()
                val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 50
                val anomalies = PointRepository.getUserGeoAnomalies(userId, limit)
                call.respond(ApiResponse(success = true, data = anomalies))
            }

            post("/{pointId}/visited/toggle") {
                val userId = call.requireUserId()
                val pointId = Validation.requirePointId(call.parameters["pointId"], "pointId")
                val rawBody = runCatching { call.receiveText() }.getOrDefault("")
                val request = if (rawBody.isBlank()) {
                    null
                } else {
                    try {
                        pointGson.fromJson(rawBody, VisitToggleRequest::class.java)
                    } catch (_: Exception) {
                        throw ValidationException("Malformed JSON payload")
                    }
                }

                val result = PointRepository.togglePointVisitedWithGeo(
                    userId = userId,
                    pointId = pointId,
                    request = request
                )
                if (result.anomalyDetected) {
                    call.respond(
                        HttpStatusCode.UnprocessableEntity,
                        ApiResponse(
                            success = false,
                            data = result,
                            message = result.anomalyReason
                        )
                    )
                } else {
                    call.respond(ApiResponse(success = true, data = result))
                }
            }

            post("/{pointId}/check-in") {
                val userId = call.requireUserId()
                val pointId = Validation.requirePointId(call.parameters["pointId"], "pointId")
                val body = call.receive<VisitToggleRequest>()
                if (body.latitude == null || body.longitude == null) {
                    throw ValidationException("latitude and longitude are required for check-in")
                }

                val result = PointRepository.togglePointVisitedWithGeo(
                    userId = userId,
                    pointId = pointId,
                    request = body.copy(visited = true)
                )
                if (result.anomalyDetected) {
                    call.respond(
                        HttpStatusCode.UnprocessableEntity,
                        ApiResponse(
                            success = false,
                            data = result,
                            message = result.anomalyReason
                        )
                    )
                } else {
                    call.respond(ApiResponse(success = true, data = result))
                }
            }

            post("/{pointId}/rating") {
                val userId = call.requireUserId()
                val pointId = Validation.requirePointId(call.parameters["pointId"], "pointId")
                val request = call.receive<PointRatingRequest>()
                val reviews = PointRepository.ratePoint(
                    userId = userId,
                    pointId = pointId,
                    rating = request.rating,
                    notes = request.notes
                )
                call.respond(ApiResponse(success = true, data = reviews))
            }
        }
    }
}
