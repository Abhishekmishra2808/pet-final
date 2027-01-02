package studio.manjupets.customer.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import studio.manjupets.common.AppResult
import studio.manjupets.firebase.FirebaseStatus
import studio.manjupets.firebase.readSnapshot
import studio.manjupets.model.CustomerMembership
import studio.manjupets.model.InAppNotification
import studio.manjupets.model.LoyaltyTransaction
import studio.manjupets.model.MembershipPlan
import studio.manjupets.model.MembershipTier
import studio.manjupets.model.PaymentRecord
import studio.manjupets.model.PaymentStatus
import studio.manjupets.model.RazorpayCheckoutOrder
import studio.manjupets.model.ReferralRecord
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class RewardsSnapshot(
    val activeMembership: CustomerMembership?,
    val plans: List<MembershipPlan>,
    val loyaltyTransactions: List<LoyaltyTransaction>,
    val referrals: List<ReferralRecord>,
)

interface CustomerPaymentGateway {
    val checkoutConfigured: Boolean
    suspend fun requestOrder(bookingId: String): AppResult<RazorpayCheckoutOrder>
    suspend fun verifyPayment(
        bookingId: String,
        razorpayOrderId: String,
        razorpayPaymentId: String,
        razorpaySignature: String,
    ): AppResult<Unit>
}

@Singleton
class VercelPaymentGateway @Inject constructor(
    private val api: PaymentApiClient,
) : CustomerPaymentGateway {
    private val baseUrl: String = studio.manjupets.customer.BuildConfig.PAYMENT_API_BASE_URL.trim().trimEnd('/')

    override val checkoutConfigured: Boolean
        get() = baseUrl.isNotBlank()

    override suspend fun requestOrder(bookingId: String): AppResult<RazorpayCheckoutOrder> {
        if (baseUrl.isBlank()) {
            return AppResult.Failure("Online payment is unavailable right now. Please try again later.")
        }
        return when (val result = api.post(baseUrl, "/api/create-order", JSONObject().put("bookingId", bookingId))) {
            is AppResult.Failure -> result
            is AppResult.Success -> {
                val order = RazorpayCheckoutOrder(
                    razorpayKeyId = result.value.optString("razorpayKeyId").ifBlank { result.value.optString("key_id") },
                    razorpayOrderId = result.value.optString("razorpayOrderId").ifBlank { result.value.optString("order_id") },
                    amountMinorUnits = result.value.optLong("amountMinorUnits").takeIf { it > 0 } ?: result.value.optLong("amount"),
                    currencyCode = result.value.optString("currencyCode").ifBlank { result.value.optString("currency") }.ifBlank { "INR" },
                    bookingId = result.value.optString("bookingId").ifBlank { bookingId },
                    prefillEmail = result.value.optString("prefillEmail").ifBlank {
                        FirebaseAuth.getInstance().currentUser?.email.orEmpty()
                    },
                    prefillPhone = FirebaseAuth.getInstance().currentUser?.phoneNumber.orEmpty(),
                )
                if (order.razorpayKeyId.isBlank() || order.razorpayOrderId.isBlank() || order.amountMinorUnits < 100) {
                    AppResult.Failure("Payment could not start. Please try again.")
                } else {
                    AppResult.Success(order)
                }
            }
        }
    }

    override suspend fun verifyPayment(
        bookingId: String,
        razorpayOrderId: String,
        razorpayPaymentId: String,
        razorpaySignature: String,
    ): AppResult<Unit> {
        val body = JSONObject()
            .put("bookingId", bookingId)
            .put("razorpay_order_id", razorpayOrderId)
            .put("razorpay_payment_id", razorpayPaymentId)
            .put("razorpay_signature", razorpaySignature)
            .put("razorpayOrderId", razorpayOrderId)
            .put("razorpayPaymentId", razorpayPaymentId)
            .put("razorpaySignature", razorpaySignature)
        return when (val result = api.post(baseUrl, "/api/verify-payment", body)) {
            is AppResult.Failure -> result
            is AppResult.Success -> {
                if (result.value.optBoolean("verified") || result.value.optBoolean("success")) {
                    AppResult.Success(Unit)
                } else {
                    AppResult.Failure("Payment could not be verified. Please try again.")
                }
            }
        }
    }
}

interface CustomerEngagementRepository {
    suspend fun loadRewards(customerId: String): AppResult<RewardsSnapshot>
    suspend fun loadPayments(customerId: String): AppResult<List<PaymentRecord>>
    suspend fun loadNotifications(customerId: String): AppResult<List<InAppNotification>>
    suspend fun submitReview(
        customerId: String,
        customerName: String,
        rating: Int,
        comment: String,
    ): AppResult<Unit>
}

@Singleton
class FirestoreCustomerEngagementRepository @Inject constructor(
    private val firebaseStatus: FirebaseStatus,
) : CustomerEngagementRepository {
    override suspend fun loadRewards(customerId: String): AppResult<RewardsSnapshot> = guarded {
        requireCustomer(customerId)
        coroutineScope {
            val plansDeferred = async {
                db().collection("membership_plans")
                    .whereEqualTo("active", true)
                    .readSnapshot()
                    .documents
                    .mapNotNull { it.toPlan() }
                    .sortedBy { it.priceMinorUnits }
            }
            val membershipsDeferred = async {
                db().collection("memberships")
                    .whereEqualTo("customerId", customerId)
                    .readSnapshot()
                    .documents
                    .mapNotNull { it.toCustomerMembership() }
            }
            val loyaltyDeferred = async {
                db().collection("loyalty_transactions")
                    .whereEqualTo("customerId", customerId)
                    .readSnapshot()
                    .documents
                    .mapNotNull { it.toLoyalty() }
                    .sortedByDescending { it.createdAtMillis }
            }
            val referralsDeferred = async {
                db().collection("referrals")
                    .whereEqualTo("referrerCustomerId", customerId)
                    .readSnapshot()
                    .documents
                    .mapNotNull { it.toReferral() }
            }
            RewardsSnapshot(
                activeMembership = membershipsDeferred.await().firstOrNull { it.active },
                plans = plansDeferred.await(),
                loyaltyTransactions = loyaltyDeferred.await(),
                referrals = referralsDeferred.await(),
            )
        }
    }

    override suspend fun loadPayments(customerId: String): AppResult<List<PaymentRecord>> = guarded {
        requireCustomer(customerId)
        db().collection("payments")
            .whereEqualTo("customerId", customerId)
            .get()
            .await()
            .documents
            .mapNotNull { it.toPayment() }
            .sortedByDescending { it.createdAtMillis }
    }

    override suspend fun loadNotifications(customerId: String): AppResult<List<InAppNotification>> = guarded {
        requireCustomer(customerId)
        db().collection("notifications")
            .whereEqualTo("userId", customerId)
            .get()
            .await()
            .documents
            .mapNotNull { it.toNotification() }
            .sortedByDescending { it.createdAtMillis }
            .take(30)
    }

    override suspend fun submitReview(
        customerId: String,
        customerName: String,
        rating: Int,
        comment: String,
    ): AppResult<Unit> = guarded {
        requireCustomer(customerId)
        if (rating !in 1..5) error("Select a rating between 1 and 5.")
        val cleaned = comment.trim()
        if (cleaned.length < 5) error("Write a short review of at least 5 characters.")
        db().collection("reviews").add(
            mapOf(
                "customerId" to customerId,
                "customerName" to customerName.trim().ifBlank { "Customer" },
                "rating" to rating,
                "comment" to cleaned,
                "published" to false,
                "createdAt" to Timestamp.now(),
            ),
        ).await()
    }

    private suspend fun <T> guarded(block: suspend () -> T): AppResult<T> {
        if (!firebaseStatus.isConfigured()) {
            return AppResult.Failure("Unable to load this right now. Please try again.")
        }
        return try {
            AppResult.Success(block())
        } catch (error: Exception) {
            AppResult.Failure(error.message ?: "Request failed.", error)
        }
    }

    private fun db(): FirebaseFirestore = FirebaseFirestore.getInstance()

    private fun requireCustomer(customerId: String) {
        val current = FirebaseAuth.getInstance().currentUser?.uid ?: error("Sign in required.")
        if (current != customerId) error("Cannot load another customer's private data.")
    }

    private fun DocumentSnapshot.toPlan(): MembershipPlan? {
        val name = getString("name")?.trim().orEmpty()
        if (!exists() || name.isEmpty()) return null
        val tier = runCatching { MembershipTier.valueOf(getString("tier").orEmpty()) }
            .getOrDefault(MembershipTier.MONTHLY)
        val benefits = (get("exclusiveBenefits") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return MembershipPlan(
            id = id,
            name = name,
            tier = tier,
            description = getString("description").orEmpty(),
            priceMinorUnits = getLong("priceMinorUnits") ?: 0L,
            currencyCode = getString("currencyCode").orEmpty().ifBlank { "INR" },
            discountPercent = (getLong("discountPercent") ?: 0L).toInt(),
            birthdayOfferNote = getString("birthdayOfferNote").orEmpty(),
            exclusiveBenefits = benefits,
            active = getBoolean("active") == true,
        )
    }

    private fun DocumentSnapshot.toCustomerMembership(): CustomerMembership? {
        if (!exists()) return null
        val tier = runCatching { MembershipTier.valueOf(getString("tier").orEmpty()) }
            .getOrDefault(MembershipTier.MONTHLY)
        return CustomerMembership(
            id = id,
            customerId = getString("customerId").orEmpty(),
            planId = getString("planId").orEmpty(),
            planName = getString("planName").orEmpty(),
            tier = tier,
            discountPercent = (getLong("discountPercent") ?: 0L).toInt(),
            active = getBoolean("active") == true,
            expiresAtDate = getString("expiresAtDate").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toLoyalty(): LoyaltyTransaction? {
        if (!exists()) return null
        return LoyaltyTransaction(
            id = id,
            customerId = getString("customerId").orEmpty(),
            pointsDelta = (getLong("pointsDelta") ?: 0L).toInt(),
            reason = getString("reason").orEmpty(),
            bookingId = getString("bookingId").orEmpty(),
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time ?: 0L,
        )
    }

    private fun DocumentSnapshot.toReferral(): ReferralRecord? {
        if (!exists()) return null
        return ReferralRecord(
            id = id,
            referrerCustomerId = getString("referrerCustomerId").orEmpty(),
            referralCode = getString("referralCode").orEmpty(),
            referredEmail = getString("referredEmail").orEmpty(),
            rewardPoints = (getLong("rewardPoints") ?: 0L).toInt(),
            status = getString("status").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toPayment(): PaymentRecord? {
        if (!exists()) return null
        val status = runCatching { PaymentStatus.valueOf(getString("status").orEmpty()) }
            .getOrDefault(PaymentStatus.CREATED)
        return PaymentRecord(
            id = id,
            bookingId = getString("bookingId").orEmpty(),
            customerId = getString("customerId").orEmpty(),
            razorpayOrderId = getString("razorpayOrderId").orEmpty(),
            razorpayPaymentId = getString("razorpayPaymentId").orEmpty(),
            amountMinorUnits = getLong("amountMinorUnits") ?: 0L,
            currencyCode = getString("currencyCode").orEmpty().ifBlank { "INR" },
            method = getString("method").orEmpty(),
            status = status,
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time ?: 0L,
        )
    }

    private fun DocumentSnapshot.toNotification(): InAppNotification? {
        if (!exists()) return null
        return InAppNotification(
            id = id,
            userId = getString("userId").orEmpty(),
            title = getString("title").orEmpty(),
            body = getString("body").orEmpty(),
            bookingId = getString("bookingId").orEmpty(),
            read = getBoolean("read") == true,
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time ?: 0L,
        )
    }
}
