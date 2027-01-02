package studio.manjupets.admin.data

import studio.manjupets.common.AppResult
import studio.manjupets.model.AdminAuditLog
import studio.manjupets.model.AvailabilitySlot
import studio.manjupets.model.BookingAssignment
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.BookingStatusHistoryEntry
import studio.manjupets.model.BusinessContact
import studio.manjupets.model.CatalogueService
import studio.manjupets.model.CustomerBooking
import studio.manjupets.model.CustomerSummary
import studio.manjupets.model.DashboardMetrics
import studio.manjupets.model.PetProfile
import studio.manjupets.model.PublishedReview
import studio.manjupets.model.ServiceAddress
import studio.manjupets.model.ServiceAddonOffer
import studio.manjupets.model.ServiceArea
import studio.manjupets.model.ServiceCategory
import studio.manjupets.model.ServicePackageOffer
import studio.manjupets.model.StaffInviteRecord
import studio.manjupets.model.StaffJobRole
import studio.manjupets.model.StaffProfile
import studio.manjupets.model.StudioOffer
import studio.manjupets.model.WalkerApplication

data class AdminCatalogueSnapshot(
    val categories: List<ServiceCategory>,
    val services: List<CatalogueService>,
    val packages: List<ServicePackageOffer>,
    val addons: List<ServiceAddonOffer>,
)

data class BookingDetailSnapshot(
    val booking: CustomerBooking,
    val assignment: BookingAssignment?,
    val history: List<BookingStatusHistoryEntry>,
    val activeStaff: List<StaffProfile>,
    val activeSlots: List<AvailabilitySlot>,
)

data class PeopleSnapshot(
    val customers: List<CustomerSummary>,
    val staff: List<StaffProfile>,
    val invites: List<StaffInviteRecord>,
    val walkerApplications: List<WalkerApplication> = emptyList(),
)

data class CustomerDetailSnapshot(
    val customer: CustomerSummary,
    val pets: List<PetProfile>,
    val addresses: List<ServiceAddress>,
    val bookings: List<CustomerBooking>,
)

data class AdminStudioSnapshot(
    val slots: List<AvailabilitySlot>,
    val serviceAreas: List<ServiceArea>,
    val offers: List<StudioOffer>,
    val reviews: List<PublishedReview>,
    val contact: BusinessContact?,
    val auditLogs: List<AdminAuditLog>,
)

interface AdminRepository {
    val firebaseConfigured: Boolean

    suspend fun loadDashboardMetrics(fromCache: Boolean = false): AppResult<DashboardMetrics>
    suspend fun ensureDemoLiveWalk(): AppResult<CustomerBooking?>
    suspend fun loadActiveWalkBookings(fromCache: Boolean = false): AppResult<List<CustomerBooking>>

    suspend fun loadBookings(fromCache: Boolean = false): AppResult<List<CustomerBooking>>
    suspend fun loadBookingDetail(bookingId: String, fromCache: Boolean = false): AppResult<BookingDetailSnapshot>
    suspend fun transitionBookingStatus(
        bookingId: String,
        newStatus: BookingStatus,
        reason: String,
    ): AppResult<Unit>
    suspend fun reviewBookingRequest(
        bookingId: String,
        accept: Boolean,
        reason: String,
    ): AppResult<Unit>
    suspend fun assignStaffToBooking(
        bookingId: String,
        staffId: String,
        notes: String,
    ): AppResult<Unit>
    suspend fun requestCharge(bookingId: String): AppResult<Unit>
    suspend fun markPaymentReceived(bookingId: String, reference: String): AppResult<Unit>
    suspend fun rescheduleBooking(
        bookingId: String,
        slotId: String,
        reason: String,
    ): AppResult<Unit>

    suspend fun loadCatalogue(fromCache: Boolean = false): AppResult<AdminCatalogueSnapshot>
    suspend fun saveCategory(category: ServiceCategory): AppResult<String>
    suspend fun saveService(service: CatalogueService): AppResult<String>
    suspend fun toggleServiceActive(serviceId: String, active: Boolean): AppResult<Unit>
    suspend fun savePackage(pack: ServicePackageOffer): AppResult<String>
    suspend fun saveAddon(addon: ServiceAddonOffer): AppResult<String>

    suspend fun loadPeople(fromCache: Boolean = false): AppResult<PeopleSnapshot>
    suspend fun loadCustomerDetail(customerId: String, fromCache: Boolean = false): AppResult<CustomerDetailSnapshot>
    suspend fun inviteStaff(email: String, staffRole: StaffJobRole): AppResult<Unit>
    suspend fun saveStaffProfile(staff: StaffProfile): AppResult<Unit>
    suspend fun setStaffEnabled(staffUid: String, enabled: Boolean): AppResult<Unit>
    suspend fun reviewWalkerApplication(uid: String, approve: Boolean, note: String): AppResult<Unit>
    suspend fun markWalkerDepositReceived(uid: String, reference: String): AppResult<Unit>
    suspend fun loadStaffAssignments(staffUid: String): AppResult<List<BookingAssignment>>

    suspend fun loadStudioOps(fromCache: Boolean = false): AppResult<AdminStudioSnapshot>
    suspend fun saveSlot(slot: AvailabilitySlot): AppResult<String>
    suspend fun toggleSlotActive(slotId: String, active: Boolean): AppResult<Unit>
    suspend fun saveServiceArea(area: ServiceArea): AppResult<String>
    suspend fun saveOffer(offer: StudioOffer): AppResult<String>
    suspend fun setReviewPublished(reviewId: String, published: Boolean): AppResult<Unit>
    suspend fun saveBusinessContact(contact: BusinessContact): AppResult<Unit>
}
