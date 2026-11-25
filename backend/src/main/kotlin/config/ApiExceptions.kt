package config

import com.google.gson.JsonParseException
import dto.ApiResponse
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*

open class ApiException(
    val statusCode: HttpStatusCode,
    override val message: String
) : RuntimeException(message)

class ValidationException(message: String) : ApiException(HttpStatusCode.BadRequest, message)
class UnauthorizedException(message: String = "Unauthorized") : ApiException(HttpStatusCode.Unauthorized, message)
class ForbiddenException(message: String = "Forbidden") : ApiException(HttpStatusCode.Forbidden, message)
class ResourceNotFoundException(message: String = "Not found") : ApiException(HttpStatusCode.NotFound, message)
class ConflictException(message: String) : ApiException(HttpStatusCode.Conflict, message)
class PayloadTooLargeException(message: String) : ApiException(HttpStatusCode.PayloadTooLarge, message)

fun Application.configureStatusPages() {
    install(StatusPages) {
        exception<ApiException> { call, cause ->
            call.respond(
                cause.statusCode,
                ApiResponse<Unit>(success = false, message = cause.message)
            )
        }

        exception<BadRequestException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiResponse<Unit>(success = false, message = cause.message ?: "Invalid request body")
            )
        }

        exception<ContentTransformationException> { call, _ ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiResponse<Unit>(success = false, message = "Malformed request payload")
            )
        }

        exception<JsonParseException> { call, _ ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiResponse<Unit>(success = false, message = "Malformed JSON payload")
            )
        }

        exception<IllegalArgumentException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiResponse<Unit>(success = false, message = cause.message ?: "Invalid argument")
            )
        }

        exception<Throwable> { call, cause ->
            call.application.environment.log.error("Unhandled exception for ${call.request.local.uri}", cause)
            call.respond(
                HttpStatusCode.InternalServerError,
                ApiResponse<Unit>(success = false, message = "Internal server error")
            )
        }

        status(HttpStatusCode.NotFound) { call, status ->
            call.respond(
                status,
                ApiResponse<Unit>(success = false, message = "Endpoint or resource not found")
            )
        }

        status(HttpStatusCode.MethodNotAllowed) { call, status ->
            call.respond(
                status,
                ApiResponse<Unit>(success = false, message = "Method not allowed")
            )
        }
    }
}
