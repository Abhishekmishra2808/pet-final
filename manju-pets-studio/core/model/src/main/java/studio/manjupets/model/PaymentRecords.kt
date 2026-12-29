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

enum class CheckoutMethod {
    UPI,
    CARD,
    CASH,
}

enum class BookingPaymentStatus {
    UNPAID,
    CHARGE_REQUESTED,
    SUBMITTED,
    PAID,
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
    private val pickedStatuses = setOf(
        BookingStatus.CONFIRMED,
        BookingStatus.ASSIGNED,
        BookingStatus.PAYMENT_PENDING,
        BookingStatus.IN_PROGRESS,
        BookingStatus.COMPLETED,
    )

    fun bookingPickedByAdmin(status: BookingStatus): Boolean = status in pickedStatuses

    fun canCustomerPay(status: BookingStatus): Boolean = bookingPickedByAdmin(status)

    fun canAdminCharge(booking: CustomerBooking): Boolean =
        bookingPickedByAdmin(booking.status) &&
            booking.paymentStatus != BookingPaymentStatus.PAID.name &&
            booking.amountMinorUnits > 0

    fun canCustomerSettle(booking: CustomerBooking): Boolean =
        bookingPickedByAdmin(booking.status) &&
            booking.amountMinorUnits > 0 &&
            booking.paymentStatus != BookingPaymentStatus.PAID.name &&
            booking.paymentStatus in setOf(
                BookingPaymentStatus.UNPAID.name,
                BookingPaymentStatus.CHARGE_REQUESTED.name,
                BookingPaymentStatus.SUBMITTED.name,
            )

    fun canCustomerPayOnline(booking: CustomerBooking): Boolean =
        canCustomerSettle(booking) &&
            booking.paymentMethod in setOf(CheckoutMethod.UPI.name, CheckoutMethod.CARD.name)

    fun canAdminInitiateRefund(payment: PaymentRecord): Boolean =
        payment.status == PaymentStatus.CAPTURED && payment.razorpayPaymentId.isNotBlank()
}

fun CheckoutMethod.displayLabel(): String = when (this) {
    CheckoutMethod.UPI -> "UPI"
    CheckoutMethod.CARD -> "Card"
    CheckoutMethod.CASH -> "Cash"
}

fun parseCheckoutMethod(raw: String): CheckoutMethod? =
    runCatching { CheckoutMethod.valueOf(raw.trim().uppercase()) }.getOrNull()
