package config

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import dto.ApiResponse
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID

object UserRoles {
    const val USER = "USER"
    const val ADMIN = "ADMIN"
    val ALL = setOf(USER, ADMIN)
}

object Security {
    const val JWT_AUTH_NAME = "auth-jwt"
    private val secureRandom = SecureRandom()

    private fun algorithm(): Algorithm = Algorithm.HMAC256(AppConfig.jwtSecret)

    fun buildVerifier(): JWTVerifier =
        JWT.require(algorithm())
            .withIssuer(AppConfig.jwtIssuer)
            .withAudience(AppConfig.jwtAudience)
            .build()

    fun generateAccessToken(
        userId: String,
        role: String,
        now: Instant = Instant.now(),
        ttlSeconds: Long = AppConfig.jwtAccessTtlMinutes * 60
    ): String {
        Validation.requireUuid(userId, "userId")
        val normalizedRole = role.uppercase()
        require(normalizedRole in UserRoles.ALL) { "Unsupported role: $role" }

        return JWT.create()
            .withIssuer(AppConfig.jwtIssuer)
            .withAudience(AppConfig.jwtAudience)
            .withSubject(userId)
            .withClaim("userId", userId)
            .withClaim("role", normalizedRole)
            .withJWTId(UUID.randomUUID().toString())
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(now.plusSeconds(ttlSeconds)))
            .sign(algorithm())
    }

    fun generateRefreshToken(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun hashToken(rawToken: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(rawToken.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

fun Application.configureSecurity() {
    install(Authentication) {
        jwt(Security.JWT_AUTH_NAME) {
            realm = AppConfig.jwtRealm
            verifier(Security.buildVerifier())
            validate { credential ->
                val subject = credential.payload.subject
                val role = credential.payload.getClaim("role").asString()?.uppercase()
                if (Validation.isValidUuid(subject) && role != null && role in UserRoles.ALL) {
                    JWTPrincipal(credential.payload)
                } else {
                    null
                }
            }
            challenge { _, _ ->
                call.respond(
                    HttpStatusCode.Unauthorized,
                    ApiResponse<Unit>(success = false, message = "Invalid or expired access token")
                )
            }
        }
    }
}

fun ApplicationCall.authenticatedUserId(): String? =
    principal<JWTPrincipal>()?.payload?.subject?.takeIf { Validation.isValidUuid(it) }

fun ApplicationCall.authenticatedUserRole(): String? =
    principal<JWTPrincipal>()?.payload?.getClaim("role")?.asString()?.uppercase()

fun ApplicationCall.requireUserId(): String =
    authenticatedUserId() ?: throw UnauthorizedException("Authentication required")

fun ApplicationCall.requireRole(vararg allowedRoles: String) {
    val role = authenticatedUserRole() ?: throw UnauthorizedException("Authentication required")
    val allowed = allowedRoles.map { it.uppercase() }.toSet()
    if (role !in allowed) {
        throw ForbiddenException("Insufficient permissions")
    }
}

class RoleAuthorizationConfig {
    var allowedRoles: Set<String> = emptySet()
}

private val RoleAuthorizationPlugin = createRouteScopedPlugin(
    name = "RoleAuthorization",
    createConfiguration = ::RoleAuthorizationConfig
) {
    val allowedRoles = pluginConfig.allowedRoles.map { it.uppercase() }.toSet()
    on(AuthenticationChecked) { call ->
        val role = call.authenticatedUserRole()
        if (role == null) {
            call.respond(
                HttpStatusCode.Unauthorized,
                ApiResponse<Unit>(success = false, message = "Authentication required")
            )
            return@on
        }
        if (role !in allowedRoles) {
            call.respond(
                HttpStatusCode.Forbidden,
                ApiResponse<Unit>(success = false, message = "Forbidden: insufficient permissions")
            )
            return@on
        }
    }
}

/**
 * Route guard that enforces RBAC roles after `authenticate(Security.JWT_AUTH_NAME)`.
 */
fun Route.requireRole(vararg roles: String, build: Route.() -> Unit): Route {
    val roleRoute = createChild(object : RouteSelector() {
        override suspend fun evaluate(context: RoutingResolveContext, segmentIndex: Int): RouteSelectorEvaluation =
            RouteSelectorEvaluation.Transparent

        override fun toString(): String = "(roles:${roles.joinToString(",")})"
    })
    roleRoute.install(RoleAuthorizationPlugin) {
        allowedRoles = roles.toSet()
    }
    roleRoute.build()
    return roleRoute
}
