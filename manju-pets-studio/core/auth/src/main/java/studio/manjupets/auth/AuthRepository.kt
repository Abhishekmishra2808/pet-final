package studio.manjupets.auth

import kotlinx.coroutines.flow.Flow
import studio.manjupets.common.AppResult
import studio.manjupets.model.AppRole
import studio.manjupets.model.UserProfile

interface AuthRepository {
    val firebaseConfigured: Boolean
    fun authUid(): Flow<String?>
    suspend fun signInWithGoogle(idToken: String, expectedRole: AppRole): AppResult<Unit>
    suspend fun ensureCustomerProfile(uid: String): AppResult<Unit>
    suspend fun ensureWalkerApplicantProfile(uid: String): AppResult<Unit>
    suspend fun signIn(email: String, password: String): AppResult<Unit>
    suspend fun signUpCustomer(name: String, email: String, password: String): AppResult<Unit>
    suspend fun signOut()
    suspend fun loadProfile(uid: String, fromCache: Boolean = false): AppResult<UserProfile>
    fun observeProfile(uid: String): Flow<AppResult<UserProfile>>
    suspend fun activateInvitedStaff(email: String, password: String): AppResult<Unit>
    suspend fun claimStaffInviteIfNeeded(uid: String): AppResult<Unit>
    suspend fun inviteStaff(email: String): AppResult<Unit>
    fun expectedRoleMessage(expected: AppRole): String
}
