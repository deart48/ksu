import config.AppConfig
import config.DataBase
import config.configureSecurity
import config.configureStatusPages
import io.ktor.http.*
import io.ktor.serialization.gson.*
import io.ktor.server.application.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.forwardedheaders.*

fun main(args: Array<String>) {
    EngineMain.main(args)
}

fun Application.module() {
    configureApplication(initDatabase = true)
}

fun Application.configureApplication(initDatabase: Boolean = true) {
    AppConfig.init(this)

    install(ForwardedHeaders)
    install(XForwardedHeaders)
    install(CallLogging)

    install(CORS) {
        allowMethod(HttpMethod.Options)
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Patch)
        allowMethod(HttpMethod.Delete)
        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Accept)
        val allowedOrigins = AppConfig.corsAllowedOrigins
        if (allowedOrigins.isEmpty()) {
            anyHost()
        } else {
            allowedOrigins.forEach { origin ->
                val uri = runCatching { java.net.URI(origin) }.getOrNull()
                val host = uri?.host
                if (!host.isNullOrBlank()) {
                    val hostWithPort = if (uri.port > 0) "$host:${uri.port}" else host
                    val scheme = uri.scheme?.lowercase() ?: "https"
                    allowHost(hostWithPort, schemes = listOf(scheme))
                }
            }
        }
    }

    install(ContentNegotiation) {
        gson {
            setPrettyPrinting()
            serializeNulls()
        }
    }

    configureStatusPages()
    configureSecurity()

    if (initDatabase) {
        DataBase.init(this)
    }

    configureRouting()
}
