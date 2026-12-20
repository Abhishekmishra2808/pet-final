package studio.manjupets.model

enum class PaymentStatus {
    CREATED,
    AUTHORIZED,
    CAPTURED,
    FAILED,
    CANCELLED,
    REFUND_PENDING,
    REFUNDED,
}

data class PaymentRecord(
    val id: String,
    val bookingId: String,
    val customerId: String,
    val razorpayOrderId: String,
    val razorpayPaymentId: String,
    val amountMinorUnits: Long,
    val currencyCode: String,
    val method: String,
    val status: PaymentStatus,
    val createdAtMillis: Long,
)

data class RefundRecord(
    val id: String,
    val paymentId: String,
    val bookingId: String,
    val razorpayRefundId: String,
    val amountMinorUnits: Long,
    val currencyCode: String,
    val reason: String,
    val status: String,
    val createdAtMillis: Long,
)

data class RazorpayCheckoutOrder(
    val razorpayKeyId: String,
    val razorpayOrderId: String,
    val amountMinorUnits: Long,
    val currencyCode: String,
    val bookingId: String,
    val prefillEmail: String = "",
    val prefillPhone: String = "",
)

object PaymentEligibility {
    fun canCustomerPay(status: BookingStatus): Boolean = status in setOf(
        BookingStatus.APPROVED,
        BookingStatus.ASSIGNED,
        BookingStatus.PAYMENT_PENDING,
    )

    fun canAdminInitiateRefund(payment: PaymentRecord): Boolean =
        payment.status == PaymentStatus.CAPTURED && payment.razorpayPaymentId.isNotBlank()
}
