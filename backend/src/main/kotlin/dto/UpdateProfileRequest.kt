package dto

data class UpdateProfileRequest(
    val name: String,
    val email: String? = null,
    val birthDate: String? = null
)
