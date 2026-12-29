package studio.manjupets.model

enum class PetType {
    DOG,
    CAT,
    OTHER,
}

data class PetProfile(
    val id: String,
    val customerId: String,
    val name: String,
    val petType: PetType,
    val breed: String,
    val ageYears: Int,
    val vaccinationNotes: String,
)

data class ServiceAddress(
    val id: String,
    val customerId: String,
    val label: String,
    val line1: String,
    val line2: String,
    val city: String,
    val pincode: String,
    val notes: String,
) {
    fun summary(): String = listOf(label, line1, line2, city, pincode)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(", ")
}

data class ServiceCategory(
    val id: String,
    val name: String,
    val sortOrder: Int,
    val active: Boolean,
)

data class CatalogueService(
    val id: String,
    val categoryId: String,
    val name: String,
    val description: String,
    val petTypes: List<String>,
    val durationMinutes: Int,
    val priceMinorUnits: Long,
    val currencyCode: String,
    val active: Boolean,
    val featured: Boolean,
)

data class ServicePackageOffer(
    val id: String,
    val name: String,
    val description: String,
    val serviceIds: List<String>,
    val priceMinorUnits: Long,
    val currencyCode: String,
    val active: Boolean,
    val popular: Boolean,
)

data class ServiceAddonOffer(
    val id: String,
    val name: String,
    val serviceIds: List<String>,
    val priceMinorUnits: Long,
    val currencyCode: String,
    val active: Boolean,
)

data class AvailabilitySlot(
    val id: String,
    val date: String,
    val startTime: String,
    val endTime: String,
    val serviceId: String,
    val active: Boolean,
)

data class StudioOffer(
    val id: String,
    val title: String,
    val description: String,
    val active: Boolean,
)

data class PublishedReview(
    val id: String,
    val customerName: String,
    val comment: String,
    val rating: Int,
    val published: Boolean,
)

data class BusinessContact(
    val studioName: String,
    val phone: String,
    val email: String,
    val address: String,
    val supportNote: String,
    val upiId: String = "",
)

data class CustomerBooking(
    val id: String,
    val customerId: String,
    val petId: String,
    val petName: String,
    val petType: String,
    val breed: String,
    val serviceId: String,
    val serviceName: String,
    val packageId: String,
    val packageName: String,
    val addonIds: List<String>,
    val addonNames: List<String>,
    val slotId: String,
    val scheduledDate: String,
    val scheduledStart: String,
    val addressId: String,
    val addressSummary: String,
    val specialInstructions: String,
    val status: BookingStatus,
    val amountMinorUnits: Long,
    val currencyCode: String,
    val assignedStaffId: String = "",
    val assignedStaffName: String = "",
    val customerName: String = "",
    val customerEmail: String = "",
    val paymentMethod: String = "",
    val paymentStatus: String = "UNPAID",
    val paymentReference: String = "",
)
