package routes

import config.Security
import config.Validation
import config.authenticatedUserId
import config.requireUserId
import dto.ApiResponse
import io.ktor.server.auth.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import repository.PointRepository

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
        }

        authenticate(Security.JWT_AUTH_NAME) {
            get("/visible") {
                val userId = call.requireUserId()
                val points = PointRepository.getVisiblePoints(userId)
                call.respond(points)
            }

            post("/{pointId}/visited/toggle") {
                val userId = call.requireUserId()
                val pointId = Validation.requirePointId(call.parameters["pointId"], "pointId")
                val visited = PointRepository.togglePointVisited(userId, pointId)
                call.respond(ApiResponse(success = true, data = mapOf("visited" to visited)))
            }
        }
    }
}
