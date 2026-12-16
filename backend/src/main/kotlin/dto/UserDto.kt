package dto

data class UserDto(
    val id: String,
    val login: String,
    val name: String,
    val role: String = "USER",
    val email: String? = null,
    val birthDate: String? = null,
    val avatarUrl: String? = null,
    val avatarFullUrl: String? = null,
    val streakDays: Int = 1,
    val longestStreakDays: Int = 1
)
