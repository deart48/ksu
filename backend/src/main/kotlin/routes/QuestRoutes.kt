package routes

import config.Security
import config.Validation
import config.authenticatedUserId
import config.requireUserId
import dto.ApiResponse
import dto.SetQuestEnabledRequest
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import repository.QuestRepository

fun Route.questRoutes() {
    route("/quests") {
        // Public catalog with optional JWT user progress
        authenticate(Security.JWT_AUTH_NAME, optional = true) {
            get {
                val userId = call.authenticatedUserId()
                val quests = QuestRepository.getAllQuests(userId)
                call.respond(quests)
            }
        }

        authenticate(Security.JWT_AUTH_NAME) {
            get("/selected") {
                val userId = call.requireUserId()
                val quests = QuestRepository.getSelectedQuests(userId)
                call.respond(quests)
            }

            post("/{questId}/toggle") {
                val userId = call.requireUserId()
                val questId = Validation.requireCollectionId(call.parameters["questId"], "questId")
                val success = QuestRepository.toggleQuest(userId, questId)
                call.respond(ApiResponse<Unit>(success = success))
            }

            patch("/{questId}/enabled") {
                val userId = call.requireUserId()
                val questId = Validation.requireCollectionId(call.parameters["questId"], "questId")
                val request = call.receive<SetQuestEnabledRequest>()
                val success = QuestRepository.setQuestEnabled(userId, questId, request.enabled)
                call.respond(ApiResponse<Unit>(success = success))
            }
        }
    }
}
