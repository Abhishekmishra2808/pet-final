package studio.manjupets.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentsAndRewardsTest {
    @Test
    fun paymentEligibilityMatchesLifecycleRules() {
        assertFalse(PaymentEligibility.canCustomerPay(BookingStatus.REQUESTED))
        assertFalse(PaymentEligibility.canCustomerPay(BookingStatus.APPROVED))
        assertTrue(PaymentEligibility.canCustomerPay(BookingStatus.ASSIGNED))
        assertTrue(PaymentEligibility.canCustomerPay(BookingStatus.PAYMENT_PENDING))
        assertTrue(PaymentEligibility.canCustomerPay(BookingStatus.CONFIRMED))
        val completedUnpaid = CustomerBooking(
            id = "b1",
            customerId = "c1",
            petId = "p1",
            petName = "Coco",
            petType = "DOG",
            breed = "Indie",
            serviceId = "s1",
            serviceName = "Dog Walking",
            packageId = "",
            packageName = "",
            addonIds = emptyList(),
            addonNames = emptyList(),
            slotId = "slot1",
            scheduledDate = "2026-12-21",
            scheduledStart = "10:00",
            addressId = "a1",
            addressSummary = "Bengaluru",
            specialInstructions = "",
            status = BookingStatus.COMPLETED,
            amountMinorUnits = 49900,
            currencyCode = "INR",
            paymentMethod = CheckoutMethod.UPI.name,
            paymentStatus = BookingPaymentStatus.UNPAID.name,
        )
        val confirmedUnpaid = completedUnpaid.copy(status = BookingStatus.CONFIRMED)
        val requestedUnpaid = completedUnpaid.copy(status = BookingStatus.REQUESTED)
        assertTrue(PaymentEligibility.canAdminCharge(completedUnpaid))
        assertTrue(PaymentEligibility.canCustomerSettle(completedUnpaid))
        assertTrue(PaymentEligibility.canCustomerSettle(confirmedUnpaid))
        assertFalse(PaymentEligibility.canCustomerSettle(requestedUnpaid))
        assertTrue(PaymentEligibility.canCustomerSettle(completedUnpaid.copy(paymentStatus = BookingPaymentStatus.CHARGE_REQUESTED.name)))
        assertTrue(PaymentEligibility.canCustomerPayOnline(confirmedUnpaid))
        assertFalse(PaymentEligibility.canCustomerPayOnline(confirmedUnpaid.copy(paymentMethod = CheckoutMethod.CASH.name)))
        assertFalse(PaymentEligibility.canAdminCharge(completedUnpaid.copy(paymentStatus = BookingPaymentStatus.PAID.name)))

        val captured = PaymentRecord("p1", "b1", "c1", "order_1", "pay_1", 100000, "INR", "upi", PaymentStatus.CAPTURED, 0L)
        val created = captured.copy(status = PaymentStatus.CREATED, razorpayPaymentId = "")
        assertTrue(PaymentEligibility.canAdminInitiateRefund(captured))
        assertFalse(PaymentEligibility.canAdminInitiateRefund(created))
    }

    @Test
    fun memberAndCouponDiscountsCalculateSafelyWithoutNegatives() {
        val membership = CustomerMembership("m1", "c1", "plan1", "Gold Yearly", MembershipTier.YEARLY, 15, true, "2027-12-31")
        val coupon = CouponRecord("cp1", "PAW200", "200 off", CouponDiscountType.FLAT_MINOR, 20000, 50000, 100, 5, "2026-12-31", true)

        assertNull(RewardsCalculator.validateCoupon(coupon, 100000, "2026-12-20"))
        // 100000 - 15% (15000) = 85000; 85000 - 20000 = 65000
        assertEquals(65000L, RewardsCalculator.finalPayableMinorUnits(100000, membership, coupon, "2026-12-20"))

        val expired = coupon.copy(expiresAtDate = "2026-12-01")
        assertEquals("This coupon has expired.", RewardsCalculator.validateCoupon(expired, 100000, "2026-12-20"))

        val points = listOf(
            LoyaltyTransaction("l1", "c1", 250, "Booking completed", "b1", 1L),
            LoyaltyTransaction("l2", "c1", -50, "Redeemed", "b2", 2L),
        )
        assertEquals(200, RewardsCalculator.loyaltyBalance(points))
    }
}
