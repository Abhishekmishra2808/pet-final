package studio.manjupets.model

/**
 * A service the business offers. Price and catalogue content come from
 * Firestore at runtime. The Android apps must not ship a priced catalogue.
 */
data class ServiceOffering(
    val id: String,
    val categoryId: String,
    val name: String,
    val durationMinutes: Int,
    val priceMinorUnits: Long,
    val currencyCode: String,
    val active: Boolean,
)
