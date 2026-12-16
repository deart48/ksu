package routes

import config.*
import dto.*
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.plugins.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.mindrot.jbcrypt.BCrypt
import org.slf4j.LoggerFactory
import repository.PasswordResetRepository
import repository.SessionRepository
import repository.UserRepository

private val authLogger = LoggerFactory.getLogger("AuthRoutes")

fun Route.authRoutes() {
    route("/auth") {
        post("/register") {
            val request = call.receive<RegisterRequest>()
            val login = request.login.trim()

            if (login.length < 3 || login.length > 50) {
                throw ValidationException("Логин должен быть от 3 до 50 символов")
            }
            if (request.password.length < 6) {
                throw ValidationException("Пароль должен быть не менее 6 символов")
            }

            if (UserRepository.findAuthByLogin(login) != null) {
                throw ConflictException("Логин уже занят")
            }

            val user = UserRepository.createUser(login, request.password, UserRoles.USER)
            val accessToken = Security.generateAccessToken(user.id, user.role)
            val refreshToken = SessionRepository.createSession(
                userId = user.id,
                deviceInfo = call.request.headers[HttpHeaders.UserAgent],
                ipAddress = call.request.origin.remoteAddress
            )

            call.respond(
                HttpStatusCode.Created,
                AuthResponse(
                    success = true,
                    token = accessToken,
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    expiresIn = AppConfig.jwtAccessTtlMinutes * 60,
                    userId = user.id,
                    user = user
                )
            )
        }

        post("/login") {
            val request = call.receive<LoginRequest>()
            val login = request.login.trim()

            val auth = UserRepository.findAuthByLogin(login)
                ?: throw UnauthorizedException("Неверный логин или пароль")

            if (!auth.isActive) {
                throw ForbiddenException("Аккаунт отключён")
            }

            val passwordOk = try {
                BCrypt.checkpw(request.password, auth.passwordHash)
            } catch (_: Exception) {
                false
            }

            if (!passwordOk) {
                throw UnauthorizedException("Неверный логин или пароль")
            }

            UserRepository.touchLastLogin(auth.id)
            val user = UserRepository.findById(auth.id)
                ?: throw ResourceNotFoundException("Пользователь не найден")

            val accessToken = Security.generateAccessToken(user.id, user.role)
            val refreshToken = SessionRepository.createSession(
                userId = user.id,
                deviceInfo = call.request.headers[HttpHeaders.UserAgent],
                ipAddress = call.request.origin.remoteAddress
            )

            call.respond(
                AuthResponse(
                    success = true,
                    token = accessToken,
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    expiresIn = AppConfig.jwtAccessTtlMinutes * 60,
                    userId = user.id,
                    user = user
                )
            )
        }

        post("/refresh") {
            val request = call.receive<RefreshTokenRequest>()
            if (request.refreshToken.isBlank()) {
                throw ValidationException("refreshToken is required")
            }

            val rotated = SessionRepository.rotateRefreshSession(
                rawRefreshToken = request.refreshToken,
                deviceInfo = call.request.headers[HttpHeaders.UserAgent],
                ipAddress = call.request.origin.remoteAddress
            ) ?: throw UnauthorizedException("Invalid or expired refresh token")

            val accessToken = Security.generateAccessToken(rotated.user.id, rotated.user.role)

            call.respond(
                AuthResponse(
                    success = true,
                    token = accessToken,
                    accessToken = accessToken,
                    refreshToken = rotated.refreshToken,
                    expiresIn = AppConfig.jwtAccessTtlMinutes * 60,
                    userId = rotated.user.id,
                    user = rotated.user
                )
            )
        }

        post("/forgot-password") {
            val request = call.receive<ForgotPasswordRequest>()
            val identifier = request.email?.takeIf { it.isNotBlank() }
                ?: request.login?.takeIf { it.isNotBlank() }
                ?: throw ValidationException("Email or login is required")

            val rawToken = PasswordResetRepository.createResetToken(identifier)
            if (rawToken != null) {
                authLogger.info("Password reset token generated for identifier='{}' (ttl={}m)", identifier.trim(), PasswordResetRepository.DEFAULT_TTL_MINUTES)
            }

            // Enumeration-safe response: never reveal whether the email/login exists
            call.respond(
                ApiResponse(
                    success = true,
                    data = ForgotPasswordResponse(
                        accepted = true,
                        expiresInMinutes = PasswordResetRepository.DEFAULT_TTL_MINUTES
                    ),
                    message = "Если аккаунт существует, инструкция по сбросу пароля отправлена"
                )
            )
        }

        post("/reset-password") {
            val request = call.receive<ResetPasswordRequest>()
            val resetOk = PasswordResetRepository.resetPasswordWithToken(
                rawToken = request.token,
                newPassword = request.newPassword
            )
            if (!resetOk) {
                throw ValidationException("Недействительный или истёкший токен сброса пароля")
            }
            call.respond(
                ApiResponse<Unit>(
                    success = true,
                    message = "Пароль успешно обновлён"
                )
            )
        }

        authenticate(Security.JWT_AUTH_NAME, optional = true) {
            post("/logout") {
                val userId = call.authenticatedUserId()
                val request = runCatching { call.receive<LogoutRequest>() }.getOrNull()

                if (userId == null && request?.refreshToken.isNullOrBlank()) {
                    throw UnauthorizedException("Authentication or refreshToken is required")
                }

                if (request?.allDevices == true) {
                    val uid = userId ?: throw UnauthorizedException("Authentication required to revoke all sessions")
                    SessionRepository.revokeAllForUser(uid)
                } else if (!request?.refreshToken.isNullOrBlank()) {
                    SessionRepository.revokeByRefreshToken(
                        rawRefreshToken = request!!.refreshToken!!,
                        expectedUserId = userId
                    )
                } else if (userId != null) {
                    SessionRepository.revokeAllForUser(userId)
                }

                call.respond(ApiResponse<Unit>(success = true, message = "Logged out"))
            }
        }
    }
}
