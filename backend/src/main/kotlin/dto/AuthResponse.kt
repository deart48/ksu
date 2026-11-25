package dto

data class AuthResponse(
    val success: Boolean,
    val token: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresIn: Long? = null,
    val userId: String? = null,
    val user: UserDto? = null,
    val message: String? = null
)

data class RefreshTokenRequest(
    val refreshToken: String
)

data class LogoutRequest(
    val refreshToken: String? = null,
    val allDevices: Boolean = false
)
