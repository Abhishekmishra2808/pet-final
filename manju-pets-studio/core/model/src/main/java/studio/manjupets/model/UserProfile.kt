package studio.manjupets.model

data class UserProfile(
    val uid: String,
    val email: String,
    val displayName: String,
    val role: AppRole,
    val disabled: Boolean,
)
