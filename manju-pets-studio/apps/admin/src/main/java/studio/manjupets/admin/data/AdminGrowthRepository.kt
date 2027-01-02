package studio.manjupets.admin.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import studio.manjupets.common.AppResult
import studio.manjupets.firebase.FirebaseStatus
import studio.manjupets.firebase.readSnapshot
import studio.manjupets.model.CouponDiscountType
import studio.manjupets.model.CouponRecord
import studio.manjupets.model.MembershipPlan
import studio.manjupets.model.MembershipTier
import studio.manjupets.model.PaymentRecord
import studio.manjupets.model.PaymentStatus
import studio.manjupets.model.RefundRecord
import javax.inject.Inject
import javax.inject.Singleton

data class AdminGrowthSnapshot(
    val payments: List<PaymentRecord>,
    val refunds: List<RefundRecord>,
    val membershipPlans: List<MembershipPlan>,
    val coupons: List<CouponRecord>,
)

interface AdminRefundGateway {
    val refundServerConfigured: Boolean
    suspend fun initiateRefund(orderId: String, reason: String): AppResult<String>
}

@Singleton
class VercelRefundGateway @Inject constructor() : AdminRefundGateway {
    override val refundServerConfigured: Boolean
        get() = studio.manjupets.admin.BuildConfig.PAYMENT_API_BASE_URL.isNotBlank()

    override suspend fun initiateRefund(orderId: String, reason: String): AppResult<String> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val token = FirebaseAuth.getInstance().currentUser?.getIdToken(true)?.await()?.token
                ?: return@withContext AppResult.Failure("Studio sign-in is required.")
            val baseUrl = studio.manjupets.admin.BuildConfig.PAYMENT_API_BASE_URL.trim().trimEnd('/')
            if (baseUrl.isBlank()) {
                return@withContext AppResult.Failure("Refunds are unavailable right now. Please try again later.")
            }
            val connection = (java.net.URL("$baseUrl/api/refund").openConnection() as java.net.HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20000
                readTimeout = 20000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                val body = org.json.JSONObject().put("orderId", orderId).put("reason", reason)
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
                val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = runCatching { org.json.JSONObject(text.ifBlank { "{}" }) }.getOrElse { org.json.JSONObject() }
                if (connection.responseCode in 200..299) {
                    AppResult.Success(json.optString("refundId").ifBlank { "refund" })
                } else {
                    AppResult.Failure(json.optString("error").ifBlank { "Refund server error (${connection.responseCode})." })
                }
            } catch (error: Exception) {
                AppResult.Failure(error.message ?: "Could not reach the payment server.")
            } finally {
                connection.disconnect()
            }
        }
}

interface AdminGrowthRepository {
    suspend fun loadGrowthSnapshot(fromCache: Boolean = false): AppResult<AdminGrowthSnapshot>
    suspend fun saveMembershipPlan(plan: MembershipPlan): AppResult<String>
    suspend fun saveCoupon(coupon: CouponRecord): AppResult<String>
}

@Singleton
class FirestoreAdminGrowthRepository @Inject constructor(
    private val firebaseStatus: FirebaseStatus,
) : AdminGrowthRepository {
    override suspend fun loadGrowthSnapshot(fromCache: Boolean): AppResult<AdminGrowthSnapshot> = guarded {
        requireAdminUid()
        coroutineScope {
            val paymentsDeferred = async {
                db().collection("payments").readSnapshot(fromCache)
                    .documents.mapNotNull { it.toPayment() }
                    .sortedByDescending { it.createdAtMillis }
            }
            val refundsDeferred = async {
                db().collection("refunds").readSnapshot(fromCache)
                    .documents.mapNotNull { it.toRefund() }
                    .sortedByDescending { it.createdAtMillis }
            }
            val plansDeferred = async {
                db().collection("membership_plans").readSnapshot(fromCache)
                    .documents.mapNotNull { it.toPlan() }
                    .sortedBy { it.priceMinorUnits }
            }
            val couponsDeferred = async {
                db().collection("coupons").readSnapshot(fromCache)
                    .documents.mapNotNull { it.toCoupon() }
                    .sortedBy { it.code }
            }
            AdminGrowthSnapshot(
                paymentsDeferred.await(),
                refundsDeferred.await(),
                plansDeferred.await(),
                couponsDeferred.await(),
            )
        }
    }

    override suspend fun saveMembershipPlan(plan: MembershipPlan): AppResult<String> = guarded {
        val adminUid = requireAdminUid()
        if (plan.name.trim().isEmpty()) error("Enter membership plan name.")
        if (plan.priceMinorUnits < 0) error("Price cannot be negative.")
        if (plan.discountPercent !in 0..100) error("Discount percent must be 0 to 100.")
        val now = Timestamp.now()
        val payload = mapOf(
            "name" to plan.name.trim(),
            "tier" to plan.tier.name,
            "description" to plan.description.trim(),
            "priceMinorUnits" to plan.priceMinorUnits,
            "currencyCode" to plan.currencyCode.trim().uppercase().ifBlank { "INR" },
            "discountPercent" to plan.discountPercent,
            "birthdayOfferNote" to plan.birthdayOfferNote.trim(),
            "exclusiveBenefits" to plan.exclusiveBenefits.map { it.trim() }.filter { it.isNotEmpty() },
            "active" to plan.active,
            "updatedAt" to now,
        )
        val id = if (plan.id.isBlank()) {
            db().collection("membership_plans").add(payload + ("createdAt" to now)).await().id
        } else {
            db().collection("membership_plans").document(plan.id).set(payload).await()
            plan.id
        }
        logAudit(adminUid, "SAVE_MEMBERSHIP_PLAN", "membership_plans", id, "Saved plan ${plan.name.trim()} (${plan.tier.name}).")
        id
    }

    override suspend fun saveCoupon(coupon: CouponRecord): AppResult<String> = guarded {
        val adminUid = requireAdminUid()
        val code = coupon.code.trim().uppercase()
        if (code.length < 3) error("Coupon code must be at least 3 characters.")
        if (coupon.discountValue <= 0) error("Discount value must be positive.")
        if (coupon.discountType == CouponDiscountType.PERCENT && coupon.discountValue > 100) {
            error("Percentage discount cannot exceed 100%.")
        }
        val now = Timestamp.now()
        val payload = mapOf(
            "code" to code,
            "description" to coupon.description.trim(),
            "discountType" to coupon.discountType.name,
            "discountValue" to coupon.discountValue,
            "minOrderMinorUnits" to coupon.minOrderMinorUnits.coerceAtLeast(0L),
            "maxUses" to coupon.maxUses.coerceAtLeast(0),
            "usedCount" to coupon.usedCount.coerceAtLeast(0),
            "expiresAtDate" to coupon.expiresAtDate.trim(),
            "active" to coupon.active,
            "updatedAt" to now,
        )
        val id = if (coupon.id.isBlank()) {
            db().collection("coupons").add(payload + ("createdAt" to now)).await().id
        } else {
            db().collection("coupons").document(coupon.id).set(payload).await()
            coupon.id
        }
        logAudit(adminUid, "SAVE_COUPON", "coupons", id, "Saved coupon $code.")
        id
    }

    private suspend fun logAudit(actorUid: String, action: String, col: String, id: String, summary: String) {
        runCatching {
            db().collection("admin_audit_logs").add(
                mapOf(
                    "actorUid" to actorUid,
                    "action" to action,
                    "targetCollection" to col,
                    "targetId" to id,
                    "summary" to summary,
                    "createdAt" to Timestamp.now(),
                ),
            ).await()
        }
    }

    private suspend fun <T> guarded(block: suspend () -> T): AppResult<T> {
        if (!firebaseStatus.isConfigured()) {
            return AppResult.Failure("Unable to load payments right now. Please try again.")
        }
        return try {
            AppResult.Success(block())
        } catch (error: Exception) {
            AppResult.Failure(error.message ?: "Unable to complete this request.", error)
        }
    }

    private fun db(): FirebaseFirestore = FirebaseFirestore.getInstance()

    private fun requireAdminUid(): String =
        FirebaseAuth.getInstance().currentUser?.uid ?: error("Studio sign-in is required.")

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

    private fun DocumentSnapshot.toRefund(): RefundRecord? {
        if (!exists()) return null
        return RefundRecord(
            id = id,
            paymentId = getString("paymentId").orEmpty(),
            bookingId = getString("bookingId").orEmpty(),
            razorpayRefundId = getString("razorpayRefundId").orEmpty(),
            amountMinorUnits = getLong("amountMinorUnits") ?: 0L,
            currencyCode = getString("currencyCode").orEmpty().ifBlank { "INR" },
            reason = getString("reason").orEmpty(),
            status = getString("status").orEmpty(),
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time ?: 0L,
        )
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

    private fun DocumentSnapshot.toCoupon(): CouponRecord? {
        val code = getString("code")?.trim().orEmpty()
        if (!exists() || code.isEmpty()) return null
        val type = runCatching { CouponDiscountType.valueOf(getString("discountType").orEmpty()) }
            .getOrDefault(CouponDiscountType.PERCENT)
        return CouponRecord(
            id = id,
            code = code,
            description = getString("description").orEmpty(),
            discountType = type,
            discountValue = getLong("discountValue") ?: 0L,
            minOrderMinorUnits = getLong("minOrderMinorUnits") ?: 0L,
            maxUses = (getLong("maxUses") ?: 0L).toInt(),
            usedCount = (getLong("usedCount") ?: 0L).toInt(),
            expiresAtDate = getString("expiresAtDate").orEmpty(),
            active = getBoolean("active") == true,
        )
    }
}
