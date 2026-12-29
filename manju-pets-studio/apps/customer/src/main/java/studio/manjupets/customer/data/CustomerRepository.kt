package studio.manjupets.customer.data

import studio.manjupets.common.AppResult
import studio.manjupets.model.AvailabilitySlot
import studio.manjupets.model.BookingDraft
import studio.manjupets.model.BusinessContact
import studio.manjupets.model.CatalogueService
import studio.manjupets.model.CustomerBooking
import studio.manjupets.model.PetProfile
import studio.manjupets.model.PublishedReview
import studio.manjupets.model.ServiceAddress
import studio.manjupets.model.ServiceAddonOffer
import studio.manjupets.model.ServiceCategory
import studio.manjupets.model.ServicePackageOffer
import studio.manjupets.model.StudioOffer

data class HomeFeed(
    val categories: List<ServiceCategory>,
    val featuredServices: List<CatalogueService>,
    val offers: List<StudioOffer>,
    val popularPackages: List<ServicePackageOffer>,
    val testimonials: List<PublishedReview>,
    val contact: BusinessContact?,
)

data class CatalogueFeed(
    val categories: List<ServiceCategory>,
    val services: List<CatalogueService>,
    val packages: List<ServicePackageOffer>,
    val addons: List<ServiceAddonOffer>,
)

interface CustomerRepository {
    val firebaseConfigured: Boolean
    suspend fun loadHome(): AppResult<HomeFeed>
    suspend fun loadCatalogue(): AppResult<CatalogueFeed>
    suspend fun loadPets(customerId: String): AppResult<List<PetProfile>>
    suspend fun savePet(pet: PetProfile): AppResult<String>
    suspend fun deletePet(petId: String): AppResult<Unit>
    suspend fun loadAddresses(customerId: String): AppResult<List<ServiceAddress>>
    suspend fun saveAddress(address: ServiceAddress): AppResult<String>
    suspend fun deleteAddress(addressId: String): AppResult<Unit>
    suspend fun loadSlots(): AppResult<List<AvailabilitySlot>>
    suspend fun submitBooking(customerId: String, draft: BookingDraft): AppResult<CustomerBooking>
    suspend fun loadBookings(customerId: String): AppResult<List<CustomerBooking>>
    suspend fun loadBooking(customerId: String, bookingId: String): AppResult<CustomerBooking>
    suspend fun cancelRequestedBooking(customerId: String, bookingId: String): AppResult<Unit>
    suspend fun loadContact(): AppResult<BusinessContact?>
    suspend fun submitPaymentReference(customerId: String, bookingId: String, reference: String): AppResult<Unit>
}
