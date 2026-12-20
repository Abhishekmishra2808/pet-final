package studio.manjupets.model

enum class MembershipTier {
    MONTHLY,
    QUARTERLY,
    YEARLY,
}

data class MembershipPlan(
    val id: String,
    val name: String,
    val tier: MembershipTier,
    val description: String,
    val priceMinorUnits: Long,
    val currencyCode: String,
    val discountPercent: Int,
    val birthdayOfferNote: String,
    val exclusiveBenefits: List<String>,
    val active: Boolean,
)

data class CustomerMembership(
    val id: String,
    val customerId: String,
    val planId: String,
    val planName: String,
    val tier: MembershipTier,
    val discountPercent: Int,
    val active: Boolean,
    val expiresAtDate: String,
)

enum class CouponDiscountType {
    PERCENT,
    FLAT_MINOR,
}

data class CouponRecord(
    val id: String,
    val code: String,
    val description: String,
    val discountType: CouponDiscountType,
    val discountValue: Long,
    val minOrderMinorUnits: Long,
    val maxUses: Int,
    val usedCount: Int,
    val expiresAtDate: String,
    val active: Boolean,
)

data class LoyaltyTransaction(
    val id: String,
    val customerId: String,
    val pointsDelta: Int,
    val reason: String,
    val bookingId: String,
    val createdAtMillis: Long,
)

data class ReferralRecord(
    val id: String,
    val referrerCustomerId: String,
    val referralCode: String,
    val referredEmail: String,
    val rewardPoints: Int,
    val status: String,
)

object RewardsCalculator {
    fun loyaltyBalance(transactions: List<LoyaltyTransaction>): Int =
        transactions.sumOf { it.pointsDelta }.coerceAtLeast(0)

    fun memberDiscountMinorUnits(subtotalMinorUnits: Long, membership: CustomerMembership?): Long {
        if (subtotalMinorUnits <= 0 || membership == null || !membership.active) return 0L
        val pct = membership.discountPercent.coerceIn(0, 100)
        return (subtotalMinorUnits * pct) / 100L
    }

    fun validateCoupon(
        coupon: CouponRecord,
        subtotalMinorUnits: Long,
        todayIsoDate: String,
    ): String? {
        if (!coupon.active) return "This coupon is no longer active."
        if (coupon.maxUses > 0 && coupon.usedCount >= coupon.maxUses) return "This coupon has reached its usage limit."
        if (coupon.expiresAtDate.isNotBlank() && todayIsoDate > coupon.expiresAtDate) return "This coupon has expired."
        if (subtotalMinorUnits < coupon.minOrderMinorUnits) return "Order total does not meet the minimum amount for this coupon."
        return null
    }

    fun couponDiscountMinorUnits(coupon: CouponRecord, subtotalMinorUnits: Long): Long {
        if (subtotalMinorUnits <= 0 || !coupon.active) return 0L
        val raw = when (coupon.discountType) {
            CouponDiscountType.PERCENT -> (subtotalMinorUnits * coupon.discountValue.coerceIn(0L, 100L)) / 100L
            CouponDiscountType.FLAT_MINOR -> coupon.discountValue.coerceAtLeast(0L)
        }
        return raw.coerceAtMost(subtotalMinorUnits)
    }

    fun finalPayableMinorUnits(
        subtotalMinorUnits: Long,
        membership: CustomerMembership?,
        coupon: CouponRecord?,
        todayIsoDate: String,
    ): Long {
        val memberOff = memberDiscountMinorUnits(subtotalMinorUnits, membership)
        val afterMember = (subtotalMinorUnits - memberOff).coerceAtLeast(0L)
        val couponOff = if (coupon != null && validateCoupon(coupon, afterMember, todayIsoDate) == null) {
            couponDiscountMinorUnits(coupon, afterMember)
        } else {
            0L
        }
        return (afterMember - couponOff).coerceAtLeast(0L)
    }
}
