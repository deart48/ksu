package routes

import config.Security
import config.Validation
import config.ValidationException
import config.authenticatedUserId
import config.requireUserId
import dto.ApiResponse
import dto.FavoriteToggleRequest
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import repository.AchievementRepository
import repository.RecommenderRepository

fun Route.discoveryRoutes() {
    // Tags catalog (public)
    get("/tags") {
        val tags = RecommenderRepository.getTags()
        call.respond(ApiResponse(success = true, data = tags))
    }

    // Switching hybrid personalized feed, POI views, and leaderboard (optional JWT)
    authenticate(Security.JWT_AUTH_NAME, optional = true) {
        get("/feed") {
            val userId = call.authenticatedUserId()
            val lat = call.request.queryParameters["lat"]?.toDoubleOrNull()
            val lon = call.request.queryParameters["lon"]?.toDoubleOrNull()
            val radius = call.request.queryParameters["radiusMeters"]?.toDoubleOrNull()
            val tag = call.request.queryParameters["tag"]
            val excludeVisited = call.request.queryParameters["excludeVisited"]?.toBooleanStrictOrNull() ?: false
            val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 20

            if ((call.request.queryParameters["lat"] != null && lat == null) ||
                (call.request.queryParameters["lon"] != null && lon == null)
            ) {
                throw ValidationException("Invalid lat/lon query parameter")
            }

            val feed = RecommenderRepository.getFeed(
                userId = userId,
                latitude = lat,
                longitude = lon,
                radiusMeters = radius,
                tagFilter = tag,
                excludeVisited = excludeVisited,
                limit = limit
            )
            call.respond(ApiResponse(success = true, data = feed))
        }

        post("/poi/{id}/view") {
            val pointId = Validation.requirePointId(call.parameters["id"], "id")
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

        get("/leaderboard") {
            val viewerUserId = call.authenticatedUserId()
            val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 20
            val leaderboard = AchievementRepository.getLeaderboard(viewerUserId, limit)
            call.respond(ApiResponse(success = true, data = leaderboard))
        }
    }

    // Authenticated user favorites & achievements
    authenticate(Security.JWT_AUTH_NAME) {
        route("/favorites") {
            get {
                val userId = call.requireUserId()
                val favorites = RecommenderRepository.getFavorites(userId)
                call.respond(ApiResponse(success = true, data = favorites))
            }

            post {
                val userId = call.requireUserId()
                val request = call.receive<FavoriteToggleRequest>()
                val pointId = Validation.requirePointId(request.pointId, "pointId")
                RecommenderRepository.addFavorite(userId, pointId)
                call.respond(
                    HttpStatusCode.Created,
                    ApiResponse(success = true, data = mapOf("pointId" to pointId, "favorite" to true))
                )
            }

            post("/{pointId}") {
                val userId = call.requireUserId()
                val pointId = Validation.requirePointId(call.parameters["pointId"], "pointId")
                RecommenderRepository.addFavorite(userId, pointId)
                call.respond(
                    HttpStatusCode.Created,
                    ApiResponse(success = true, data = mapOf("pointId" to pointId, "favorite" to true))
                )
            }

            delete("/{pointId}") {
                val userId = call.requireUserId()
                val pointId = Validation.requirePointId(call.parameters["pointId"], "pointId")
                RecommenderRepository.removeFavorite(userId, pointId)
                call.respond(
                    ApiResponse(success = true, data = mapOf("pointId" to pointId, "favorite" to false))
                )
            }
        }

        get("/achievements") {
            val userId = call.requireUserId()
            val achievements = AchievementRepository.evaluateAndGetAchievements(userId)
            call.respond(ApiResponse(success = true, data = achievements))
        }
    }
}
