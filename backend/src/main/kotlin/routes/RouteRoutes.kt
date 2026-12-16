package routes

import config.ResourceNotFoundException
import config.Security
import config.Validation
import config.authenticatedUserId
import config.requireUserId
import dto.ApiResponse
import dto.CreateSavedRouteRequest
import dto.OptimizeRouteRequest
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import repository.SavedRouteRepository

fun Route.routeRoutes() {
    route("/routes") {
        authenticate(Security.JWT_AUTH_NAME, optional = true) {
            post("/optimize") {
                val userId = call.authenticatedUserId()
                val request = call.receive<OptimizeRouteRequest>()
                val optimized = SavedRouteRepository.optimizeRoute(userId, request)
                call.respond(ApiResponse(success = true, data = optimized))
            }
        }

        authenticate(Security.JWT_AUTH_NAME) {
            get {
                val userId = call.requireUserId()
                val routes = SavedRouteRepository.getUserRoutes(userId)
                call.respond(ApiResponse(success = true, data = routes))
            }

            post {
                val userId = call.requireUserId()
                val request = call.receive<CreateSavedRouteRequest>()
                val saved = SavedRouteRepository.createSavedRoute(userId, request)
                call.respond(HttpStatusCode.Created, ApiResponse(success = true, data = saved))
            }

            delete("/{routeId}") {
                val userId = call.requireUserId()
                val routeId = Validation.requireUuid(call.parameters["routeId"], "routeId")
                val deleted = SavedRouteRepository.deleteSavedRoute(userId, routeId)
                if (!deleted) {
                    throw ResourceNotFoundException("Маршрут не найден")
                }
                call.respond(ApiResponse<Unit>(success = true, message = "Маршрут удалён"))
            }
        }
    }
}
