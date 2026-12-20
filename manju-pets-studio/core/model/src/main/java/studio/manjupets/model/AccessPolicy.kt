package studio.manjupets.model

/**
 * Client-side gate used only to choose the screen.
 * Firestore rules are the authority and must reject the same cases.
 */
object AccessPolicy {
    fun allows(profile: UserProfile?, expectedRole: AppRole): Boolean {
        if (profile == null || profile.disabled) return false
        return profile.role == expectedRole
    }
}
