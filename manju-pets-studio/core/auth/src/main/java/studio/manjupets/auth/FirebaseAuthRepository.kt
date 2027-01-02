package studio.manjupets.auth

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import studio.manjupets.common.AppResult
import studio.manjupets.firebase.FirebaseStatus
import studio.manjupets.firebase.readSnapshot
import studio.manjupets.model.AppRole
import studio.manjupets.model.UserProfile
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAuthRepository @Inject constructor(
    private val firebaseStatus: FirebaseStatus,
) : AuthRepository {
    override val firebaseConfigured: Boolean
        get() = firebaseStatus.isConfigured()

    override fun authUid(): Flow<String?> = callbackFlow {
        if (!firebaseConfigured) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val auth = FirebaseAuth.getInstance()
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override suspend fun signInWithGoogle(idToken: String, expectedRole: AppRole): AppResult<Unit> {
        missingConfig()?.let { return it }
        if (idToken.isBlank()) return AppResult.Failure("Google ID token was empty.")
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = FirebaseAuth.getInstance().signInWithCredential(credential).await()
            val user = result.user ?: return AppResult.Failure("Google sign-in did not complete. Please try again.")
            val uid = user.uid
            val email = user.email?.trim()?.lowercase().orEmpty()
            val displayName = user.displayName?.trim().orEmpty().ifBlank { email.substringBefore("@") }

            if (expectedRole == AppRole.CUSTOMER && email.isNotEmpty()) {
                when (val created = ensureCustomerProfile(uid)) {
                    is AppResult.Failure -> return created
                    is AppResult.Success -> Unit
                }
            }
            AppResult.Success(Unit)
        } catch (error: Exception) {
            AppResult.Failure(error.message ?: "Google sign-in failed.", error)
        }
    }

    override suspend fun signIn(email: String, password: String): AppResult<Unit> {
        missingConfig()?.let { return it }
        return try {
            FirebaseAuth.getInstance().signInWithEmailAndPassword(email.trim(), password).await()
            AppResult.Success(Unit)
        } catch (error: Exception) {
            AppResult.Failure(error.message ?: "Sign-in failed.", error)
        }
    }

    override suspend fun signUpCustomer(name: String, email: String, password: String): AppResult<Unit> {
        missingConfig()?.let { return it }
        val trimmedEmail = email.trim()
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || trimmedEmail.isEmpty() || password.length < 8) {
            return AppResult.Failure("Enter a name, email, and a password of at least 8 characters.")
        }
        return try {
            val result = FirebaseAuth.getInstance()
                .createUserWithEmailAndPassword(trimmedEmail, password)
                .await()
            val uid = result.user?.uid ?: return AppResult.Failure("Account was not created.")
            val db = FirebaseFirestore.getInstance()
            val profile = mapOf(
                "email" to trimmedEmail.lowercase(),
                "displayName" to trimmedName,
                "role" to AppRole.CUSTOMER.name,
                "disabled" to false,
                "createdAt" to Timestamp.now(),
            )
            db.collection("users").document(uid).set(profile).await()
            db.collection("customers").document(uid).set(
                mapOf(
                    "userId" to uid,
                    "displayName" to trimmedName,
                    "email" to trimmedEmail.lowercase(),
                    "createdAt" to Timestamp.now(),
                ),
            ).await()
            AppResult.Success(Unit)
        } catch (error: Exception) {
            deleteCurrentUserIfPossible()
            AppResult.Failure(error.message ?: "Sign-up failed.", error)
        }
    }

    override suspend fun signOut() {
        if (!firebaseConfigured) return
        FirebaseAuth.getInstance().signOut()
        runCatching {
            val firestore = FirebaseFirestore.getInstance()
            firestore.terminate().await()
            firestore.clearPersistence().await()
        }
    }

    override suspend fun ensureCustomerProfile(uid: String): AppResult<Unit> {
        missingConfig()?.let { return it }
        return try {
            val authUser = FirebaseAuth.getInstance().currentUser
                ?: return AppResult.Failure("Google sign-in did not complete. Please try again.")
            if (authUser.uid != uid) return AppResult.Failure("Signed-in account does not match.")
            val email = authUser.email?.trim()?.lowercase().orEmpty()
            if (email.isEmpty()) return AppResult.Failure("This Google account has no email address.")
            val displayName = authUser.displayName?.trim().orEmpty().ifBlank { email.substringBefore("@") }
            val db = FirebaseFirestore.getInstance()
            val userRef = db.collection("users").document(uid)
            val customerRef = db.collection("customers").document(uid)
            val (existing, customerSnap) = coroutineScope {
                val userDeferred = async { userRef.get().await() }
                val customerDeferred = async { customerRef.get().await() }
                userDeferred.await() to customerDeferred.await()
            }
            if (!existing.exists()) {
                val now = Timestamp.now()
                userRef.set(
                    mapOf(
                        "email" to email,
                        "displayName" to displayName,
                        "role" to AppRole.CUSTOMER.name,
                        "disabled" to false,
                        "createdAt" to now,
                    ),
                ).await()
            }
            if (!customerSnap.exists() &&
                (existing.getString("role") ?: AppRole.CUSTOMER.name) == AppRole.CUSTOMER.name
            ) {
                customerRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName,
                        "email" to email,
                        "createdAt" to Timestamp.now(),
                    ),
                ).await()
            }
            AppResult.Success(Unit)
        } catch (error: Exception) {
            AppResult.Failure(error.message ?: "Could not create the customer profile.", error)
        }
    }

    override suspend fun ensureWalkerApplicantProfile(uid: String): AppResult<Unit> {
        missingConfig()?.let { return it }
        return try {
            val authUser = FirebaseAuth.getInstance().currentUser
                ?: return AppResult.Failure("Google sign-in did not complete. Please try again.")
            if (authUser.uid != uid) return AppResult.Failure("Signed-in account does not match.")
            val email = authUser.email?.trim()?.lowercase().orEmpty()
            if (email.isEmpty()) return AppResult.Failure("This Google account has no email address.")
            val displayName = authUser.displayName?.trim().orEmpty().ifBlank { email.substringBefore("@") }
            val userRef = FirebaseFirestore.getInstance().collection("users").document(uid)
            val existing = userRef.get().await()
            if (!existing.exists()) {
                userRef.set(
                    mapOf(
                        "email" to email,
                        "displayName" to displayName,
                        "role" to AppRole.CUSTOMER.name,
                        "disabled" to false,
                        "createdAt" to Timestamp.now(),
                    ),
                ).await()
            }
            AppResult.Success(Unit)
        } catch (error: Exception) {
            AppResult.Failure(error.message ?: "Could not start walker registration.", error)
        }
    }

    override suspend fun loadProfile(uid: String, fromCache: Boolean): AppResult<UserProfile> {
        missingConfig()?.let { return AppResult.Failure(it.message) }
        return try {
            val snap = FirebaseFirestore.getInstance().collection("users").document(uid).readSnapshot(fromCache)
            if (!snap.exists()) {
                return AppResult.Failure("This account is not set up yet.")
            }
            val role = runCatching { AppRole.valueOf(snap.getString("role").orEmpty()) }.getOrNull()
                ?: return AppResult.Failure("This account has no valid role.")
            AppResult.Success(
                UserProfile(
                    uid = uid,
                    email = snap.getString("email").orEmpty(),
                    displayName = snap.getString("displayName").orEmpty(),
                    role = role,
                    disabled = snap.getBoolean("disabled") == true,
                ),
            )
        } catch (error: Exception) {
            AppResult.Failure(error.message ?: "Could not load profile.", error)
        }
    }

    override fun observeProfile(uid: String): Flow<AppResult<UserProfile>> {
        if (!firebaseConfigured) {
            return flowOf(AppResult.Failure("Firebase is not configured."))
        }
        return callbackFlow {
            val registration = FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(AppResult.Failure(error.message ?: "Could not load profile.", error))
                        return@addSnapshotListener
                    }
                    if (snapshot == null || !snapshot.exists()) {
                        trySend(AppResult.Failure("This account is not set up yet."))
                        return@addSnapshotListener
                    }
                    val role = runCatching { AppRole.valueOf(snapshot.getString("role").orEmpty()) }.getOrNull()
                    if (role == null) {
                        trySend(AppResult.Failure("This account has no valid role."))
                        return@addSnapshotListener
                    }
                    trySend(
                        AppResult.Success(
                            UserProfile(
                                uid = uid,
                                email = snapshot.getString("email").orEmpty(),
                                displayName = snapshot.getString("displayName").orEmpty(),
                                role = role,
                                disabled = snapshot.getBoolean("disabled") == true,
                            ),
                        ),
                    )
                }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun activateInvitedStaff(email: String, password: String): AppResult<Unit> {
        missingConfig()?.let { return it }
        if (password.length < 8) return AppResult.Failure("Use a password of at least 8 characters.")
        return try {
            val created = FirebaseAuth.getInstance()
                .createUserWithEmailAndPassword(email.trim(), password)
                .await()
            val uid = created.user?.uid ?: return AppResult.Failure("Staff account was not created.")
            when (val claim = claimStaffInviteIfNeeded(uid)) {
                is AppResult.Failure -> {
                    deleteCurrentUserIfPossible()
                    claim
                }
                is AppResult.Success -> claim
            }
        } catch (error: Exception) {
            AppResult.Failure(error.message ?: "Could not activate the staff account.", error)
        }
    }

    override suspend fun claimStaffInviteIfNeeded(uid: String): AppResult<Unit> {
        missingConfig()?.let { return AppResult.Failure(it.message) }
        val auth = FirebaseAuth.getInstance()
        val email = auth.currentUser?.email?.trim()?.lowercase()
            ?: return AppResult.Failure("Staff sign-in requires an email account.")
        val db = FirebaseFirestore.getInstance()
        return try {
            val existing = db.collection("users").document(uid).get().await()
            if (existing.exists()) {
                val role = existing.getString("role")
                if (role != AppRole.STAFF.name) {
                    return AppResult.Failure("This account is not an invited staff account.")
                }
                val staff = db.collection("staff").document(uid).get().await()
                if (staff.exists()) return AppResult.Success(Unit)
            }

            val inviteRef = db.collection("staff_invites").document(email)
            val invite = inviteRef.get().await()
            val claimedByThisUser = invite.getString("claimedBy") == uid
            if (!invite.exists() || (invite.getBoolean("claimed") == true && !claimedByThisUser)) {
                return AppResult.Failure("This staff account has not been invited yet.")
            }
            if (!existing.exists()) {
                db.collection("users").document(uid).set(
                    mapOf(
                        "email" to email,
                        "displayName" to email.substringBefore("@"),
                        "role" to AppRole.STAFF.name,
                        "disabled" to false,
                        "createdAt" to Timestamp.now(),
                    ),
                ).await()
            }
            db.collection("staff").document(uid).set(
                mapOf(
                    "userId" to uid,
                    "email" to email,
                    "displayName" to email.substringBefore("@"),
                    "staffRole" to (invite.getString("staffRole") ?: "GROOMER"),
                    "active" to true,
                    "createdAt" to Timestamp.now(),
                ),
            ).await()
            if (invite.getBoolean("claimed") != true) {
                inviteRef.update(
                    mapOf(
                        "claimed" to true,
                        "claimedBy" to uid,
                        "claimedAt" to Timestamp.now(),
                    ),
                ).await()
            }
            AppResult.Success(Unit)
        } catch (error: Exception) {
            AppResult.Failure(error.message ?: "Could not claim the staff invite.", error)
        }
    }

    override suspend fun inviteStaff(email: String): AppResult<Unit> {
        missingConfig()?.let { return AppResult.Failure(it.message) }
        val normalized = email.trim().lowercase()
        if (!normalized.contains("@")) return AppResult.Failure("Enter a staff email address.")
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: return AppResult.Failure("Studio sign-in is required.")
        return try {
            FirebaseFirestore.getInstance().collection("staff_invites").document(normalized).set(
                mapOf(
                    "email" to normalized,
                    "claimed" to false,
                    "invitedBy" to uid,
                    "createdAt" to Timestamp.now(),
                ),
            ).await()
            AppResult.Success(Unit)
        } catch (error: Exception) {
            AppResult.Failure(error.message ?: "Could not save the staff invite.", error)
        }
    }

    override fun expectedRoleMessage(expected: AppRole): String = when (expected) {
        AppRole.CUSTOMER -> "This app is for customer accounts."
        AppRole.STAFF -> "This app is for walkers and studio staff."
        AppRole.ADMIN -> "This app is for studio accounts."
    }

    private suspend fun deleteCurrentUserIfPossible() {
        val user = FirebaseAuth.getInstance().currentUser
        if (user != null) {
            runCatching { user.delete().await() }
        }
        FirebaseAuth.getInstance().signOut()
    }

    private fun missingConfig(): AppResult.Failure? {
        if (firebaseConfigured) return null
        return AppResult.Failure(
            "Sign-in is unavailable right now. Please try again later.",
        )
    }
}
