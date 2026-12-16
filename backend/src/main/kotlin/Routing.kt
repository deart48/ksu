import config.Security
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.routing.*
import routes.*

fun Application.configureRouting() {
    routing {
        // Root health check (used by Docker HEALTHCHECK & CI)
        healthRoute()

        // Protected media serving at /uploads/{path...} (replaces unauthenticated staticFiles)
        authenticate(Security.JWT_AUTH_NAME) {
            uploadRoutes()
        }

        // Versioned REST API under /api/v1
        route("/api/v1") {
            healthRoute()
            authRoutes()
            questRoutes()
            pointRoutes()
            publicPhotoRoutes()
            routeRoutes()
            discoveryRoutes()

            authenticate(Security.JWT_AUTH_NAME) {
                profileRoutes()
                photoRoutes()
                statsRoutes()
                uploadRoutes()
                adminRoutes()
            }
        }
    }
}
