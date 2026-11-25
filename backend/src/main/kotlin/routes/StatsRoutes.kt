package routes

import config.requireUserId
import dto.ApiResponse
import io.ktor.server.response.*
import io.ktor.server.routing.*
import repository.StatsRepository

fun Route.statsRoutes() {
    route("/stats") {
        get {
            val userId = call.requireUserId()
            val stats = StatsRepository.getStats(userId)
            call.respond(ApiResponse(success = true, data = stats))
        }
    }
}
