package dto

data class ApiResponse<T>(
    val success: Boolean,
    val data: T? = null,
    val message: String? = null
)

data class SetQuestEnabledRequest(
    val enabled: Boolean
)
