package studio.manjupets.staff.data

import android.net.Uri
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import studio.manjupets.common.AppResult
import studio.manjupets.firebase.CloudinaryPhotoUploader
import studio.manjupets.model.WalkerApplication
import studio.manjupets.model.WalkerApplicationStatus
import studio.manjupets.model.WalkerDeposit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WalkerOnboardingRepository @Inject constructor(
    private val cloudinary: CloudinaryPhotoUploader,
) {
    suspend fun loadApplication(uid: String): AppResult<WalkerApplication?> = runCatching {
        val snap = db().collection(COLLECTION).document(uid).get().await()
        if (!snap.exists()) null else snap.toApplication(uid)
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Failure(it.message ?: "Could not load the walker application.", it) },
    )

    suspend fun submitApplication(
        uid: String,
        fullName: String,
        dateOfBirth: String,
        mobileNumber: String,
        address: String,
        aadhaarPhotoUri: String,
    ): AppResult<WalkerApplication> = runCatching {
        val auth = FirebaseAuth.getInstance().currentUser
            ?: error("Sign in again before sending the walker request.")
        if (auth.uid != uid) error("Signed-in account does not match.")
        val name = fullName.trim()
        val phone = mobileNumber.trim()
        val home = address.trim()
        if (name.length < 2) error("Enter your full name.")
        if (!dateOfBirth.matches(Regex("""\d{4}-\d{2}-\d{2}"""))) error("Select your date of birth.")
        if (phone.filter { it.isDigit() }.length < 10) error("Enter a valid mobile number.")
        if (home.length < 8) error("Enter your full address.")
        if (aadhaarPhotoUri.isBlank()) error("Add a photo of your Aadhaar card.")
        val photoUrl = when (val uploaded = cloudinary.uploadImage(Uri.parse(aadhaarPhotoUri), "walker-applications/$uid")) {
            is AppResult.Success -> uploaded.value
            is AppResult.Failure -> error(uploaded.message)
        }
        val payload = mapOf(
            "uid" to uid,
            "email" to auth.email.orEmpty().lowercase(),
            "fullName" to name,
            "dateOfBirth" to dateOfBirth,
            "mobileNumber" to phone,
            "address" to home,
            "aadhaarPhotoUrl" to photoUrl,
            "status" to WalkerApplicationStatus.PENDING.name,
            "reviewNote" to "",
            "depositAmountMinorUnits" to WalkerDeposit.AMOUNT_MINOR_UNITS,
            "depositCurrencyCode" to WalkerDeposit.CURRENCY,
            "razorpayOrderId" to "",
            "razorpayPaymentId" to "",
            "createdAt" to Timestamp.now(),
            "updatedAt" to Timestamp.now(),
        )
        db().collection(COLLECTION).document(uid).set(payload).await()
        db().collection(COLLECTION).document(uid).get().await().toApplication(uid)
            ?: error("The walker request was saved but could not be read back.")
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Failure(it.message ?: "Could not send the walker request.", it) },
    )

    suspend fun activatePaidWalker(uid: String): AppResult<Unit> = runCatching {
        val application = db().collection(COLLECTION).document(uid).get().await().toApplication(uid)
            ?: error("Walker application was not found.")
        val canActivate = application.status == WalkerApplicationStatus.PAID ||
            (studio.manjupets.model.TestFlags.SKIP_PAYMENTS && application.status == WalkerApplicationStatus.APPROVED)
        if (!canActivate) {
            error("The refundable deposit is not marked paid yet.")
        }
        val auth = FirebaseAuth.getInstance().currentUser ?: error("Sign in again.")
        val userSnap = db().collection("users").document(uid).get().await()
        if (userSnap.getString("role") != "STAFF") {
            db().collection("users").document(uid).update(
                mapOf(
                    "role" to "STAFF",
                    "displayName" to application.fullName,
                    "updatedAt" to Timestamp.now(),
                ),
            ).await()
        }
        val staffSnap = db().collection("staff").document(uid).get().await()
        if (!staffSnap.exists()) {
            db().collection("staff").document(uid).set(
                mapOf(
                    "userId" to uid,
                    "email" to application.email.ifBlank { auth.email.orEmpty() },
                    "displayName" to application.fullName,
                    "phone" to application.mobileNumber,
                    "staffRole" to "WALKER",
                    "active" to true,
                    "createdAt" to Timestamp.now(),
                    "updatedAt" to Timestamp.now(),
                ),
            ).await()
        }
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Failure(it.message ?: "Could not activate the walker account.", it) },
    )

    private fun db() = FirebaseFirestore.getInstance()

    private fun com.google.firebase.firestore.DocumentSnapshot.toApplication(uid: String): WalkerApplication? {
        if (!exists()) return null
        val status = runCatching {
            WalkerApplicationStatus.valueOf(getString("status").orEmpty())
        }.getOrDefault(WalkerApplicationStatus.PENDING)
        return WalkerApplication(
            uid = uid,
            email = getString("email").orEmpty(),
            fullName = getString("fullName").orEmpty(),
            dateOfBirth = getString("dateOfBirth").orEmpty(),
            mobileNumber = getString("mobileNumber").orEmpty(),
            address = getString("address").orEmpty(),
            aadhaarPhotoUrl = getString("aadhaarPhotoUrl").orEmpty(),
            status = status,
            reviewNote = getString("reviewNote").orEmpty(),
            depositAmountMinorUnits = getLong("depositAmountMinorUnits") ?: WalkerDeposit.AMOUNT_MINOR_UNITS,
            depositCurrencyCode = getString("depositCurrencyCode") ?: WalkerDeposit.CURRENCY,
            razorpayOrderId = getString("razorpayOrderId").orEmpty(),
            razorpayPaymentId = getString("razorpayPaymentId").orEmpty(),
        )
    }

    private companion object {
        const val COLLECTION = "walker_applications"
    }
}
