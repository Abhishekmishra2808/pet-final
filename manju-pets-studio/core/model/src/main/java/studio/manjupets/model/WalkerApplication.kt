package studio.manjupets.model

enum class WalkerApplicationStatus {
    PENDING,
    APPROVED,
    REJECTED,
    PAID,
}

data class WalkerApplication(
    val uid: String,
    val email: String,
    val fullName: String,
    val dateOfBirth: String,
    val mobileNumber: String,
    val address: String,
    val aadhaarPhotoUrl: String,
    val status: WalkerApplicationStatus,
    val reviewNote: String = "",
    val depositAmountMinorUnits: Long = WalkerDeposit.AMOUNT_MINOR_UNITS,
    val depositCurrencyCode: String = WalkerDeposit.CURRENCY,
    val razorpayOrderId: String = "",
    val razorpayPaymentId: String = "",
)

object WalkerDeposit {
    const val AMOUNT_MINOR_UNITS = 200_000L
    const val CURRENCY = "INR"
    const val DISPLAY_AMOUNT = "₹2,000"
}

fun WalkerApplicationStatus.displayLabel(): String = when (this) {
    WalkerApplicationStatus.PENDING -> "Waiting for review"
    WalkerApplicationStatus.APPROVED -> "Approved. Pay the refundable deposit"
    WalkerApplicationStatus.REJECTED -> "Application rejected"
    WalkerApplicationStatus.PAID -> "Deposit received"
}
