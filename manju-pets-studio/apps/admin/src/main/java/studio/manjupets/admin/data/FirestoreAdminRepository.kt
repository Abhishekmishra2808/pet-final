package studio.manjupets.admin.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import studio.manjupets.common.AppResult
import studio.manjupets.firebase.FirebaseStatus
import studio.manjupets.firebase.readSnapshot
import studio.manjupets.model.AdminAuditLog
import studio.manjupets.model.AppRole
import studio.manjupets.model.AssignmentStatus
import studio.manjupets.model.AvailabilitySlot
import studio.manjupets.model.BookingAssignment
import studio.manjupets.model.BookingLifecycle
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.BookingStatusHistoryEntry
import studio.manjupets.model.BusinessContact
import studio.manjupets.model.CatalogueInputValidator
import studio.manjupets.model.CatalogueService
import studio.manjupets.model.CustomerBooking
import studio.manjupets.model.CustomerSummary
import studio.manjupets.model.DashboardMetrics
import studio.manjupets.model.DashboardMetricsCalculator
import studio.manjupets.model.PetProfile
import studio.manjupets.model.PetType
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
import studio.manjupets.model.WalkerApplicationStatus
import studio.manjupets.model.WalkerDeposit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirestoreAdminRepository @Inject constructor(
    private val firebaseStatus: FirebaseStatus,
) : AdminRepository {
    override val firebaseConfigured: Boolean
        get() = firebaseStatus.isConfigured()

    override suspend fun loadDashboardMetrics(fromCache: Boolean): AppResult<DashboardMetrics> = guarded {
        requireAdminUid()
        coroutineScope {
            val bookingsDeferred = async { loadAllBookingsOrThrow(fromCache) }
            val customersDeferred = async { loadAllCustomersOrThrow(fromCache) }
            val staffDeferred = async { loadAllStaffOrThrow(fromCache) }
            DashboardMetricsCalculator.compute(
                bookingsDeferred.await(),
                customersDeferred.await(),
                staffDeferred.await(),
            )
        }
    }

    override suspend fun loadBookings(fromCache: Boolean): AppResult<List<CustomerBooking>> = guarded {
        requireAdminUid()
        loadAllBookingsOrThrow(fromCache)
    }

    override suspend fun loadBookingDetail(bookingId: String, fromCache: Boolean): AppResult<BookingDetailSnapshot> = guarded {
        requireAdminUid()
        coroutineScope {
            val bookingDeferred = async {
                db().collection("bookings").document(bookingId).readSnapshot(fromCache).toBooking()
                    ?: error("Booking not found.")
            }
            val assignmentDeferred = async {
                val assignmentDoc = db().collection("booking_assignments").document(bookingId).readSnapshot(fromCache)
                if (assignmentDoc.exists()) assignmentDoc.toAssignment() else null
            }
            val historyDeferred = async {
                db().collection("booking_status_history")
                    .whereEqualTo("bookingId", bookingId)
                    .readSnapshot(fromCache)
                    .documents
                    .mapNotNull { it.toHistoryEntry() }
                    .sortedByDescending { it.timestampMillis }
            }
            val staffDeferred = async { loadAllStaffOrThrow(fromCache).filter { it.active } }
            val slotsDeferred = async {
                db().collection("availability_slots")
                    .whereEqualTo("active", true)
                    .readSnapshot(fromCache)
                    .documents
                    .mapNotNull { it.toSlot() }
                    .sortedWith(compareBy({ it.date }, { it.startTime }))
            }
            BookingDetailSnapshot(
                booking = bookingDeferred.await(),
                assignment = assignmentDeferred.await(),
                history = historyDeferred.await(),
                activeStaff = staffDeferred.await(),
                activeSlots = slotsDeferred.await(),
            )
        }
    }

    override suspend fun transitionBookingStatus(
        bookingId: String,
        newStatus: BookingStatus,
        reason: String,
    ): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        if (BookingLifecycle.isServerOnlyTarget(newStatus)) {
            error("${newStatus.name} can only be set by trusted server-side payment verification.")
        }
        val trimmedReason = reason.trim()
        if (BookingLifecycle.requiresReason(newStatus) && trimmedReason.isEmpty()) {
            error("Provide a reason for changing status to ${newStatus.name}.")
        }
        val bookingRef = db().collection("bookings").document(bookingId)
        val booking = bookingRef.get().await().toBooking() ?: error("Booking not found.")
        if (!BookingLifecycle.canTransition(booking.status, newStatus, AppRole.ADMIN)) {
            error("Cannot move booking from ${booking.status.name} to ${newStatus.name}.")
        }
        val now = Timestamp.now()
        bookingRef.update(
            mapOf(
                "status" to newStatus.name,
                "updatedAt" to now,
            ),
        ).await()

        val assignmentRef = db().collection("booking_assignments").document(bookingId)
        val assignmentSnap = assignmentRef.get().await()
        if (assignmentSnap.exists()) {
            assignmentRef.update(
                mapOf(
                    "bookingStatus" to newStatus.name,
                    "updatedAt" to now,
                ),
            ).await()
        }

        appendStatusHistory(
            bookingId = bookingId,
            customerId = booking.customerId,
            staffId = booking.assignedStaffId,
            previousStatus = booking.status.name,
            newStatus = newStatus.name,
            actorUid = adminUid,
            reason = trimmedReason.ifEmpty { "Studio updated status to ${newStatus.name}." },
        )
        writeAuditLog(
            actorUid = adminUid,
            action = "BOOKING_STATUS_${newStatus.name}",
            targetCollection = "bookings",
            targetId = bookingId,
            summary = "Changed booking $bookingId from ${booking.status.name} to ${newStatus.name}. $trimmedReason".trim(),
        )
    }

    override suspend fun reviewBookingRequest(
        bookingId: String,
        accept: Boolean,
        reason: String,
    ): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        val bookingRef = db().collection("bookings").document(bookingId)
        val booking = bookingRef.get().await().toBooking() ?: error("Booking not found.")
        if (booking.status !in setOf(BookingStatus.REQUESTED, BookingStatus.UNDER_REVIEW, BookingStatus.APPROVED)) {
            error("This booking has already been reviewed.")
        }
        val now = Timestamp.now()
        if (!accept) {
            val trimmedReason = reason.trim()
            if (trimmedReason.isEmpty()) error("Provide a reason for rejecting this request.")
            bookingRef.update(
                mapOf(
                    "status" to BookingStatus.REJECTED.name,
                    "updatedAt" to now,
                ),
            ).await()
            appendStatusHistory(
                bookingId = bookingId,
                customerId = booking.customerId,
                staffId = booking.assignedStaffId,
                previousStatus = booking.status.name,
                newStatus = BookingStatus.REJECTED.name,
                actorUid = adminUid,
                reason = trimmedReason,
            )
            db().collection("notifications").add(
                mapOf(
                    "userId" to booking.customerId,
                    "title" to "Booking rejected",
                    "body" to "Your ${booking.serviceName} request was not accepted. $trimmedReason",
                    "bookingId" to bookingId,
                    "read" to false,
                    "createdAt" to now,
                ),
            ).await()
            writeAuditLog(adminUid, "BOOKING_REJECTED", "bookings", bookingId, "Rejected booking $bookingId. $trimmedReason")
            return@guarded
        }

        val online = booking.paymentMethod == "UPI" || booking.paymentMethod == "CARD"
        val paymentStatus = if (
            !studio.manjupets.model.TestFlags.SKIP_PAYMENTS &&
            online &&
            booking.amountMinorUnits > 0 &&
            booking.paymentStatus != "PAID"
        ) {
            "CHARGE_REQUESTED"
        } else if (studio.manjupets.model.TestFlags.SKIP_PAYMENTS) {
            "PAID"
        } else {
            booking.paymentStatus.ifBlank { "UNPAID" }
        }
        bookingRef.update(
            mapOf(
                "status" to BookingStatus.CONFIRMED.name,
                "paymentStatus" to paymentStatus,
                "updatedAt" to now,
            ),
        ).await()
        appendStatusHistory(
            bookingId = bookingId,
            customerId = booking.customerId,
            staffId = booking.assignedStaffId,
            previousStatus = booking.status.name,
            newStatus = BookingStatus.CONFIRMED.name,
            actorUid = adminUid,
            reason = if (online) {
                "Accepted the request and sent payment to the customer."
            } else {
                "Accepted the cash booking and confirmed it."
            },
        )
        db().collection("notifications").add(
            mapOf(
                "userId" to booking.customerId,
                "title" to if (online) "Payment ready" else "Booking confirmed",
                "body" to if (studio.manjupets.model.TestFlags.SKIP_PAYMENTS) {
                    "Your ${booking.serviceName} booking is confirmed."
                } else if (online) {
                    "Your ${booking.serviceName} booking is accepted. Pay ${booking.amountMinorUnits / 100} ${booking.currencyCode} from Home or Bookings."
                } else {
                    "Your ${booking.serviceName} booking is confirmed. Pay cash at the visit."
                },
                "bookingId" to bookingId,
                "read" to false,
                "createdAt" to now,
            ),
        ).await()
        writeAuditLog(
            adminUid,
            "BOOKING_ACCEPTED",
            "bookings",
            bookingId,
            if (online) "Accepted booking $bookingId and requested online payment." else "Accepted cash booking $bookingId.",
        )
    }

    override suspend fun assignStaffToBooking(
        bookingId: String,
        staffId: String,
        notes: String,
    ): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        val bookingRef = db().collection("bookings").document(bookingId)
        val booking = bookingRef.get().await().toBooking() ?: error("Booking not found.")
        if (!BookingLifecycle.canAssignStaff(booking.status)) {
            error("This booking cannot be assigned in ${booking.status.name} status.")
        }
        val staffDoc = db().collection("staff").document(staffId).get().await()
        val staff = staffDoc.toStaffProfile() ?: error("Selected staff member was not found.")
        if (!staff.active) error("Disabled staff members cannot be assigned.")

        // Best-effort client conflict check; strict atomic double-booking prevention requires a server transaction runner.
        val existingAssignments = db().collection("booking_assignments")
            .whereEqualTo("staffId", staffId)
            .whereEqualTo("scheduledDate", booking.scheduledDate)
            .get()
            .await()
            .documents
            .mapNotNull { it.toAssignment() }
        val conflict = existingAssignments.firstOrNull {
            it.bookingId != bookingId &&
                it.scheduledStart == booking.scheduledStart &&
                it.assignmentStatus != AssignmentStatus.REJECTED &&
                it.bookingStatus !in setOf(
                    BookingStatus.CANCELLED,
                    BookingStatus.REJECTED,
                    BookingStatus.COMPLETED,
                    BookingStatus.REFUNDED,
                )
        }
        if (conflict != null) {
            error("${staff.displayName} is already assigned to booking ${conflict.bookingId} at ${booking.scheduledDate} ${booking.scheduledStart}.")
        }

        val customerSnap = db().collection("customers").document(booking.customerId).get().await()
        val customerName = booking.customerName.ifBlank {
            customerSnap.getString("displayName").orEmpty().ifBlank { "Customer" }
        }
        val targetStatus = if (booking.status in setOf(
                BookingStatus.REQUESTED,
                BookingStatus.UNDER_REVIEW,
                BookingStatus.APPROVED,
                BookingStatus.ASSIGNED,
            )
        ) {
            BookingStatus.CONFIRMED
        } else {
            booking.status
        }
        val now = Timestamp.now()

        db().collection("booking_assignments").document(bookingId).set(
            mapOf(
                "bookingId" to bookingId,
                "customerId" to booking.customerId,
                "customerName" to customerName,
                "staffId" to staff.uid,
                "staffName" to staff.displayName,
                "scheduledDate" to booking.scheduledDate,
                "scheduledStart" to booking.scheduledStart,
                "serviceName" to booking.serviceName,
                "petName" to booking.petName,
                "petType" to booking.petType,
                "breed" to booking.breed,
                "addressSummary" to booking.addressSummary,
                "specialInstructions" to booking.specialInstructions,
                "bookingStatus" to targetStatus.name,
                "assignmentStatus" to AssignmentStatus.PENDING.name,
                "notes" to notes.trim(),
                "assignedBy" to adminUid,
                "updatedAt" to now,
                "createdAt" to now,
            ),
        ).await()

        val paymentUpdate = mutableMapOf<String, Any>(
            "status" to targetStatus.name,
            "assignedStaffId" to staff.uid,
            "assignedStaffName" to staff.displayName,
            "customerName" to customerName,
            "updatedAt" to now,
        )
        val online = booking.paymentMethod == "UPI" || booking.paymentMethod == "CARD"
        if (online && booking.amountMinorUnits > 0 && booking.paymentStatus != "PAID") {
            paymentUpdate["paymentStatus"] = "CHARGE_REQUESTED"
        }
        bookingRef.update(paymentUpdate).await()
        if (online && booking.amountMinorUnits > 0 && booking.paymentStatus != "PAID" && booking.status != BookingStatus.CONFIRMED) {
            db().collection("notifications").add(
                mapOf(
                    "userId" to booking.customerId,
                    "title" to "Payment ready",
                    "body" to "Your ${booking.serviceName} booking is confirmed. Pay ${booking.amountMinorUnits / 100} ${booking.currencyCode} from Home or Bookings.",
                    "bookingId" to bookingId,
                    "read" to false,
                    "createdAt" to now,
                ),
            ).await()
        }

        appendStatusHistory(
            bookingId = bookingId,
            customerId = booking.customerId,
            staffId = staff.uid,
            previousStatus = booking.status.name,
            newStatus = targetStatus.name,
            actorUid = adminUid,
            reason = "Assigned ${staff.displayName} and confirmed the request. ${notes.trim()}".trim(),
        )
        writeAuditLog(
            actorUid = adminUid,
            action = "BOOKING_ASSIGN_STAFF",
            targetCollection = "bookings",
            targetId = bookingId,
            summary = "Assigned ${staff.displayName} (${staff.uid}) and confirmed booking $bookingId.",
        )
    }

    override suspend fun requestCharge(bookingId: String): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        val bookingRef = db().collection("bookings").document(bookingId)
        val booking = bookingRef.get().await().toBooking() ?: error("Booking not found.")
        if (!studio.manjupets.model.PaymentEligibility.canAdminCharge(booking)) {
            error("Payment can be requested after the booking is confirmed and before it is marked paid.")
        }
        if (booking.paymentMethod == "CASH") {
            error("Cash bookings are confirmed without an online payment request.")
        }
        bookingRef.update(
            mapOf(
                "paymentStatus" to "CHARGE_REQUESTED",
                "updatedAt" to Timestamp.now(),
            ),
        ).await()
        writeAuditLog(adminUid, "BOOKING_CHARGE_REQUESTED", "bookings", bookingId, "Requested payment for booking $bookingId.")
    }

    override suspend fun markPaymentReceived(bookingId: String, reference: String): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        val bookingRef = db().collection("bookings").document(bookingId)
        val booking = bookingRef.get().await().toBooking() ?: error("Booking not found.")
        if (!studio.manjupets.model.PaymentEligibility.bookingPickedByAdmin(booking.status)) {
            error("Payment can be confirmed only after the booking is confirmed.")
        }
        if (booking.paymentStatus == "PAID") error("This booking is already marked paid.")
        val trimmed = reference.trim().ifBlank { booking.paymentReference }
        val now = Timestamp.now()
        bookingRef.update(
            mapOf(
                "paymentStatus" to "PAID",
                "paymentReference" to trimmed,
                "updatedAt" to now,
            ),
        ).await()
        db().collection("payments").document(bookingId).set(
            mapOf(
                "bookingId" to bookingId,
                "customerId" to booking.customerId,
                "razorpayOrderId" to "",
                "razorpayPaymentId" to trimmed,
                "amountMinorUnits" to booking.amountMinorUnits,
                "currencyCode" to booking.currencyCode,
                "method" to booking.paymentMethod.ifBlank { "CASH" },
                "status" to "CAPTURED",
                "createdAt" to now,
            ),
        ).await()
        writeAuditLog(adminUid, "BOOKING_PAYMENT_RECEIVED", "bookings", bookingId, "Marked booking $bookingId paid by ${booking.paymentMethod}.")
    }

    override suspend fun rescheduleBooking(
        bookingId: String,
        slotId: String,
        reason: String,
    ): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        val bookingRef = db().collection("bookings").document(bookingId)
        val booking = bookingRef.get().await().toBooking() ?: error("Booking not found.")
        if (!BookingLifecycle.canReschedule(booking.status)) {
            error("Bookings in ${booking.status.name} status cannot be rescheduled.")
        }
        val slot = db().collection("availability_slots").document(slotId).get().await().toSlot()
            ?: error("Selected availability slot was not found.")
        if (!slot.active) error("Selected availability slot is inactive.")
        if (slot.serviceId.isNotBlank() && slot.serviceId != booking.serviceId) {
            error("Selected slot does not match this booking's service.")
        }

        val now = Timestamp.now()
        bookingRef.update(
            mapOf(
                "slotId" to slot.id,
                "scheduledDate" to slot.date,
                "scheduledStart" to slot.startTime,
                "updatedAt" to now,
            ),
        ).await()

        val assignmentRef = db().collection("booking_assignments").document(bookingId)
        if (assignmentRef.get().await().exists()) {
            assignmentRef.update(
                mapOf(
                    "scheduledDate" to slot.date,
                    "scheduledStart" to slot.startTime,
                    "updatedAt" to now,
                ),
            ).await()
        }

        val detail = "Rescheduled from ${booking.scheduledDate} ${booking.scheduledStart} to ${slot.date} ${slot.startTime}. ${reason.trim()}".trim()
        appendStatusHistory(
            bookingId = bookingId,
            customerId = booking.customerId,
            staffId = booking.assignedStaffId,
            previousStatus = booking.status.name,
            newStatus = booking.status.name,
            actorUid = adminUid,
            reason = detail,
        )
        writeAuditLog(
            actorUid = adminUid,
            action = "BOOKING_RESCHEDULE",
            targetCollection = "bookings",
            targetId = bookingId,
            summary = detail,
        )
    }

    override suspend fun loadCatalogue(fromCache: Boolean): AppResult<AdminCatalogueSnapshot> = guarded {
        requireAdminUid()
        coroutineScope {
            val categoriesDeferred = async {
                db().collection("service_categories").readSnapshot(fromCache)
                    .documents.mapNotNull { it.toCategory() }
                    .sortedWith(compareBy({ it.sortOrder }, { it.name.lowercase() }))
            }
            val servicesDeferred = async {
                db().collection("services").readSnapshot(fromCache)
                    .documents.mapNotNull { it.toService() }
                    .sortedBy { it.name.lowercase() }
            }
            val packagesDeferred = async {
                db().collection("service_packages").readSnapshot(fromCache)
                    .documents.mapNotNull { it.toPackage() }
                    .sortedBy { it.name.lowercase() }
            }
            val addonsDeferred = async {
                db().collection("service_addons").readSnapshot(fromCache)
                    .documents.mapNotNull { it.toAddon() }
                    .sortedBy { it.name.lowercase() }
            }
            AdminCatalogueSnapshot(
                categoriesDeferred.await(),
                servicesDeferred.await(),
                packagesDeferred.await(),
                addonsDeferred.await(),
            )
        }
    }

    override suspend fun saveCategory(category: ServiceCategory): AppResult<String> = guarded {
        val adminUid = requireAdminUid()
        CatalogueInputValidator.validateCategory(category.name, category.sortOrder)?.let { error(it) }
        val now = Timestamp.now()
        val payload = mapOf(
            "name" to category.name.trim(),
            "sortOrder" to category.sortOrder,
            "active" to category.active,
            "updatedAt" to now,
        )
        val id = if (category.id.isBlank()) {
            db().collection("service_categories").add(payload + ("createdAt" to now)).await().id
        } else {
            db().collection("service_categories").document(category.id).set(payload).await()
            category.id
        }
        writeAuditLog(adminUid, "SAVE_CATEGORY", "service_categories", id, "Saved category ${category.name.trim()}.")
        id
    }

    override suspend fun saveService(service: CatalogueService): AppResult<String> = guarded {
        val adminUid = requireAdminUid()
        CatalogueInputValidator.validateService(
            name = service.name,
            categoryId = service.categoryId,
            durationMinutes = service.durationMinutes,
            priceMinorUnits = service.priceMinorUnits,
            currencyCode = service.currencyCode,
        )?.let { error(it) }
        val now = Timestamp.now()
        val payload = mapOf(
            "categoryId" to service.categoryId.trim(),
            "name" to service.name.trim(),
            "description" to service.description.trim(),
            "petTypes" to service.petTypes.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct(),
            "durationMinutes" to service.durationMinutes,
            "priceMinorUnits" to service.priceMinorUnits,
            "currencyCode" to service.currencyCode.trim().uppercase(),
            "active" to service.active,
            "featured" to service.featured,
            "updatedAt" to now,
        )
        val id = if (service.id.isBlank()) {
            db().collection("services").add(payload + ("createdAt" to now)).await().id
        } else {
            db().collection("services").document(service.id).set(payload).await()
            service.id
        }
        writeAuditLog(
            adminUid,
            "SAVE_SERVICE",
            "services",
            id,
            "Saved service ${service.name.trim()} (${service.currencyCode.uppercase()} ${service.priceMinorUnits}).",
        )
        id
    }

    override suspend fun toggleServiceActive(serviceId: String, active: Boolean): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        db().collection("services").document(serviceId).update(
            mapOf("active" to active, "updatedAt" to Timestamp.now()),
        ).await()
        writeAuditLog(adminUid, "TOGGLE_SERVICE", "services", serviceId, "Set active=$active for service $serviceId.")
    }

    override suspend fun savePackage(pack: ServicePackageOffer): AppResult<String> = guarded {
        val adminUid = requireAdminUid()
        CatalogueInputValidator.validatePackage(pack.name, pack.priceMinorUnits, pack.currencyCode)?.let { error(it) }
        val now = Timestamp.now()
        val payload = mapOf(
            "name" to pack.name.trim(),
            "description" to pack.description.trim(),
            "serviceIds" to pack.serviceIds.distinct(),
            "priceMinorUnits" to pack.priceMinorUnits,
            "currencyCode" to pack.currencyCode.trim().uppercase(),
            "active" to pack.active,
            "popular" to pack.popular,
            "updatedAt" to now,
        )
        val id = if (pack.id.isBlank()) {
            db().collection("service_packages").add(payload + ("createdAt" to now)).await().id
        } else {
            db().collection("service_packages").document(pack.id).set(payload).await()
            pack.id
        }
        writeAuditLog(adminUid, "SAVE_PACKAGE", "service_packages", id, "Saved package ${pack.name.trim()}.")
        id
    }

    override suspend fun saveAddon(addon: ServiceAddonOffer): AppResult<String> = guarded {
        val adminUid = requireAdminUid()
        CatalogueInputValidator.validateAddon(addon.name, addon.priceMinorUnits, addon.currencyCode)?.let { error(it) }
        val now = Timestamp.now()
        val payload = mapOf(
            "name" to addon.name.trim(),
            "serviceIds" to addon.serviceIds.distinct(),
            "priceMinorUnits" to addon.priceMinorUnits,
            "currencyCode" to addon.currencyCode.trim().uppercase(),
            "active" to addon.active,
            "updatedAt" to now,
        )
        val id = if (addon.id.isBlank()) {
            db().collection("service_addons").add(payload + ("createdAt" to now)).await().id
        } else {
            db().collection("service_addons").document(addon.id).set(payload).await()
            addon.id
        }
        writeAuditLog(adminUid, "SAVE_ADDON", "service_addons", id, "Saved add-on ${addon.name.trim()}.")
        id
    }

    override suspend fun loadPeople(fromCache: Boolean): AppResult<PeopleSnapshot> = guarded {
        requireAdminUid()
        coroutineScope {
            val customersDeferred = async { loadAllCustomersOrThrow(fromCache) }
            val staffDeferred = async { loadAllStaffOrThrow(fromCache) }
            val invitesDeferred = async {
                db().collection("staff_invites").readSnapshot(fromCache)
                    .documents.mapNotNull { it.toStaffInvite() }
                    .sortedBy { it.email }
            }
            val applicationsDeferred = async {
                db().collection("walker_applications").readSnapshot(fromCache)
                    .documents.mapNotNull { it.toWalkerApplication() }
                    .sortedBy { it.fullName.lowercase() }
            }
            PeopleSnapshot(
                customersDeferred.await(),
                staffDeferred.await(),
                invitesDeferred.await(),
                applicationsDeferred.await(),
            )
        }
    }

    override suspend fun loadCustomerDetail(customerId: String, fromCache: Boolean): AppResult<CustomerDetailSnapshot> = guarded {
        requireAdminUid()
        coroutineScope {
            val customerDocDeferred = async { db().collection("customers").document(customerId).readSnapshot(fromCache) }
            val userDocDeferred = async { db().collection("users").document(customerId).readSnapshot(fromCache) }
            val petsDeferred = async {
                db().collection("pets").whereEqualTo("customerId", customerId).readSnapshot(fromCache)
                    .documents.mapNotNull { it.toPet() }
                    .sortedBy { it.name.lowercase() }
            }
            val addressesDeferred = async {
                db().collection("addresses").whereEqualTo("customerId", customerId).readSnapshot(fromCache)
                    .documents.mapNotNull { it.toAddress() }
                    .sortedBy { it.label.lowercase() }
            }
            val bookingsDeferred = async {
                db().collection("bookings").whereEqualTo("customerId", customerId).readSnapshot(fromCache)
                    .documents.mapNotNull { it.toBooking() }
                    .sortedWith(compareByDescending<CustomerBooking> { it.scheduledDate }.thenByDescending { it.scheduledStart })
            }
            val customerDoc = customerDocDeferred.await()
            val userDoc = userDocDeferred.await()
            val customer = CustomerSummary(
                uid = customerId,
                displayName = customerDoc.getString("displayName")
                    ?: userDoc.getString("displayName")
                    ?: "Customer",
                email = customerDoc.getString("email")
                    ?: userDoc.getString("email")
                    ?: "",
                phone = customerDoc.getString("phone").orEmpty(),
                disabled = userDoc.getBoolean("disabled") == true,
            )
            CustomerDetailSnapshot(
                customer,
                petsDeferred.await(),
                addressesDeferred.await(),
                bookingsDeferred.await(),
            )
        }
    }

    override suspend fun inviteStaff(email: String, staffRole: StaffJobRole): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        val normalized = email.trim().lowercase()
        if (!normalized.contains("@")) error("Enter a valid staff email address.")
        db().collection("staff_invites").document(normalized).set(
            mapOf(
                "email" to normalized,
                "staffRole" to staffRole.name,
                "claimed" to false,
                "invitedBy" to adminUid,
                "createdAt" to Timestamp.now(),
            ),
        ).await()
        writeAuditLog(adminUid, "INVITE_STAFF", "staff_invites", normalized, "Invited $normalized as ${staffRole.name}.")
    }

    override suspend fun saveStaffProfile(staff: StaffProfile): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        if (staff.uid.isBlank()) error("Staff UID is required.")
        if (staff.displayName.trim().isEmpty()) error("Enter staff display name.")
        val now = Timestamp.now()
        db().collection("staff").document(staff.uid).update(
            mapOf(
                "displayName" to staff.displayName.trim(),
                "staffRole" to staff.staffRole.name,
                "phone" to staff.phone.trim(),
                "specializations" to staff.specializations.map { it.trim() }.filter { it.isNotEmpty() },
                "availabilityNote" to staff.availabilityNote.trim(),
                "active" to staff.active,
                "updatedAt" to now,
            ),
        ).await()
        db().collection("users").document(staff.uid).update(
            mapOf(
                "displayName" to staff.displayName.trim(),
                "disabled" to !staff.active,
                "updatedAt" to now,
            ),
        ).await()
        writeAuditLog(
            adminUid,
            "UPDATE_STAFF",
            "staff",
            staff.uid,
            "Updated staff ${staff.displayName.trim()} (${staff.staffRole.name}, active=${staff.active}).",
        )
    }

    override suspend fun setStaffEnabled(staffUid: String, enabled: Boolean): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        val now = Timestamp.now()
        db().collection("staff").document(staffUid).update(
            mapOf("active" to enabled, "updatedAt" to now),
        ).await()
        db().collection("users").document(staffUid).update(
            mapOf("disabled" to !enabled, "updatedAt" to now),
        ).await()
        writeAuditLog(
            adminUid,
            if (enabled) "ENABLE_STAFF" else "DISABLE_STAFF",
            "staff",
            staffUid,
            "Set staff $staffUid active=$enabled.",
        )
    }

    override suspend fun reviewWalkerApplication(uid: String, approve: Boolean, note: String): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        val ref = db().collection("walker_applications").document(uid)
        val snap = ref.get().await()
        if (!snap.exists()) error("Walker application was not found.")
        val status = snap.getString("status").orEmpty()
        if (status != WalkerApplicationStatus.PENDING.name) {
            error("Only pending walker applications can be reviewed.")
        }
        ref.update(
            mapOf(
                "status" to when {
                    !approve -> WalkerApplicationStatus.REJECTED.name
                    studio.manjupets.model.TestFlags.SKIP_PAYMENTS -> WalkerApplicationStatus.PAID.name
                    else -> WalkerApplicationStatus.APPROVED.name
                },
                "reviewNote" to note.trim(),
                "reviewedBy" to adminUid,
                "reviewedAt" to Timestamp.now(),
                "updatedAt" to Timestamp.now(),
            ),
        ).await()
        writeAuditLog(
            adminUid,
            if (approve) "APPROVE_WALKER" else "REJECT_WALKER",
            "walker_applications",
            uid,
            if (approve) "Approved walker application $uid. Deposit payment is now unlocked." else "Rejected walker application $uid.",
        )
    }

    override suspend fun markWalkerDepositReceived(uid: String, reference: String): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        val ref = db().collection("walker_applications").document(uid)
        val snap = ref.get().await()
        val application = snap.toWalkerApplication() ?: error("Walker application was not found.")
        if (application.status != WalkerApplicationStatus.APPROVED && application.status != WalkerApplicationStatus.PAID) {
            error("Mark the deposit only after the walker application is approved.")
        }
        ref.update(
            mapOf(
                "status" to WalkerApplicationStatus.PAID.name,
                "razorpayPaymentId" to reference.trim().ifBlank { application.razorpayPaymentId },
                "updatedAt" to Timestamp.now(),
            ),
        ).await()
        db().collection("users").document(uid).update(
            mapOf(
                "role" to AppRole.STAFF.name,
                "displayName" to application.fullName,
                "updatedAt" to Timestamp.now(),
            ),
        ).await()
        db().collection("staff").document(uid).set(
            mapOf(
                "userId" to uid,
                "email" to application.email,
                "displayName" to application.fullName,
                "phone" to application.mobileNumber,
                "staffRole" to StaffJobRole.WALKER.name,
                "active" to true,
                "createdAt" to Timestamp.now(),
                "updatedAt" to Timestamp.now(),
            ),
        ).await()
        writeAuditLog(adminUid, "WALKER_DEPOSIT_RECEIVED", "walker_applications", uid, "Marked refundable walker deposit received for $uid.")
    }

    override suspend fun loadStaffAssignments(staffUid: String): AppResult<List<BookingAssignment>> = guarded {
        requireAdminUid()
        db().collection("booking_assignments")
            .whereEqualTo("staffId", staffUid)
            .get()
            .await()
            .documents
            .mapNotNull { it.toAssignment() }
            .sortedWith(compareByDescending<BookingAssignment> { it.scheduledDate }.thenByDescending { it.scheduledStart })
    }

    override suspend fun loadStudioOps(fromCache: Boolean): AppResult<AdminStudioSnapshot> = guarded {
        requireAdminUid()
        coroutineScope {
            val slotsDeferred = async {
                db().collection("availability_slots").readSnapshot(fromCache)
                    .documents.mapNotNull { it.toSlot() }
                    .sortedWith(compareByDescending<AvailabilitySlot> { it.date }.thenBy { it.startTime })
            }
            val areasDeferred = async {
                db().collection("service_areas").readSnapshot(fromCache)
                    .documents.mapNotNull { it.toServiceArea() }
                    .sortedBy { it.name.lowercase() }
            }
            val offersDeferred = async {
                db().collection("offers").readSnapshot(fromCache)
                    .documents.mapNotNull { it.toOffer() }
                    .sortedBy { it.title.lowercase() }
            }
            val reviewsDeferred = async {
                db().collection("reviews").readSnapshot(fromCache)
                    .documents.mapNotNull { it.toReview() }
            }
            val contactDeferred = async {
                val contactSnap = db().collection("business_profile").document("studio").readSnapshot(fromCache)
                if (contactSnap.exists()) contactSnap.toContact() else null
            }
            val auditDeferred = async {
                db().collection("admin_audit_logs")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(50)
                    .readSnapshot(fromCache)
                    .documents
                    .mapNotNull { it.toAuditLog() }
            }
            AdminStudioSnapshot(
                slotsDeferred.await(),
                areasDeferred.await(),
                offersDeferred.await(),
                reviewsDeferred.await(),
                contactDeferred.await(),
                auditDeferred.await(),
            )
        }
    }

    override suspend fun saveSlot(slot: AvailabilitySlot): AppResult<String> = guarded {
        val adminUid = requireAdminUid()
        CatalogueInputValidator.validateSlot(slot.date, slot.startTime, slot.endTime)?.let { error(it) }
        val now = Timestamp.now()
        val payload = mapOf(
            "date" to slot.date.trim(),
            "startTime" to slot.startTime.trim(),
            "endTime" to slot.endTime.trim(),
            "serviceId" to slot.serviceId.trim(),
            "active" to slot.active,
            "updatedAt" to now,
        )
        val id = if (slot.id.isBlank()) {
            db().collection("availability_slots").add(payload + ("createdAt" to now)).await().id
        } else {
            db().collection("availability_slots").document(slot.id).set(payload).await()
            slot.id
        }
        writeAuditLog(adminUid, "SAVE_SLOT", "availability_slots", id, "Saved slot ${slot.date} ${slot.startTime}.")
        id
    }

    override suspend fun toggleSlotActive(slotId: String, active: Boolean): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        db().collection("availability_slots").document(slotId).update(
            mapOf("active" to active, "updatedAt" to Timestamp.now()),
        ).await()
        writeAuditLog(adminUid, "TOGGLE_SLOT", "availability_slots", slotId, "Set slot $slotId active=$active.")
    }

    override suspend fun saveServiceArea(area: ServiceArea): AppResult<String> = guarded {
        val adminUid = requireAdminUid()
        CatalogueInputValidator.validateServiceArea(area.name, area.city, area.pincodes)?.let { error(it) }
        val now = Timestamp.now()
        val cleanedPincodes = area.pincodes.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val payload = mapOf(
            "name" to area.name.trim(),
            "city" to area.city.trim(),
            "pincodes" to cleanedPincodes,
            "active" to area.active,
            "updatedAt" to now,
        )
        val id = if (area.id.isBlank()) {
            db().collection("service_areas").add(payload + ("createdAt" to now)).await().id
        } else {
            db().collection("service_areas").document(area.id).set(payload).await()
            area.id
        }
        writeAuditLog(adminUid, "SAVE_SERVICE_AREA", "service_areas", id, "Saved service area ${area.name.trim()}.")
        id
    }

    override suspend fun saveOffer(offer: StudioOffer): AppResult<String> = guarded {
        val adminUid = requireAdminUid()
        if (offer.title.trim().isEmpty()) error("Enter an offer title.")
        val now = Timestamp.now()
        val payload = mapOf(
            "title" to offer.title.trim(),
            "description" to offer.description.trim(),
            "active" to offer.active,
            "updatedAt" to now,
        )
        val id = if (offer.id.isBlank()) {
            db().collection("offers").add(payload + ("createdAt" to now)).await().id
        } else {
            db().collection("offers").document(offer.id).set(payload).await()
            offer.id
        }
        writeAuditLog(adminUid, "SAVE_OFFER", "offers", id, "Saved offer ${offer.title.trim()}.")
        id
    }

    override suspend fun setReviewPublished(reviewId: String, published: Boolean): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        db().collection("reviews").document(reviewId).update(
            mapOf("published" to published, "updatedAt" to Timestamp.now()),
        ).await()
        writeAuditLog(adminUid, "MODERATE_REVIEW", "reviews", reviewId, "Set review $reviewId published=$published.")
    }

    override suspend fun saveBusinessContact(contact: BusinessContact): AppResult<Unit> = guarded {
        val adminUid = requireAdminUid()
        if (contact.studioName.trim().isEmpty()) error("Enter studio name.")
        db().collection("business_profile").document("studio").set(
            mapOf(
                "studioName" to contact.studioName.trim(),
                "phone" to contact.phone.trim(),
                "email" to contact.email.trim(),
                "address" to contact.address.trim(),
                "supportNote" to contact.supportNote.trim(),
                "upiId" to contact.upiId.trim(),
                "updatedAt" to Timestamp.now(),
            ),
        ).await()
        writeAuditLog(adminUid, "SAVE_STUDIO_PROFILE", "business_profile", "studio", "Updated studio contact profile.")
    }

    override suspend fun loadActiveWalkBookings(fromCache: Boolean): AppResult<List<CustomerBooking>> = guarded {
        requireAdminUid()
        db().collection("bookings")
            .whereEqualTo("status", BookingStatus.IN_PROGRESS.name)
            .readSnapshot(fromCache)
            .documents
            .mapNotNull { it.toBooking() }
            .sortedWith(compareByDescending<CustomerBooking> { it.scheduledDate }.thenByDescending { it.scheduledStart })
    }

    override suspend fun ensureDemoLiveWalk(): AppResult<CustomerBooking?> = guarded {
        requireAdminUid()
        if (!studio.manjupets.model.TestFlags.SKIP_PAYMENTS) return@guarded null
        val bookingId = studio.manjupets.model.TestFlags.DEMO_WALK_BOOKING_ID
        val existingDemo = db().collection("bookings").document(bookingId).get().await().toBooking()
        if (existingDemo != null && existingDemo.status == BookingStatus.IN_PROGRESS) {
            val session = db().collection("walk_sessions").document(bookingId).get().await()
            if (session.exists() && session.getString("status") == "ACTIVE") {
                return@guarded existingDemo
            }
        }
        if (existingDemo == null) {
            return@guarded null
        }

        val customerId = existingDemo.customerId
        val customerName = existingDemo.customerName.ifBlank { "Customer" }
        val staff = loadAllStaffOrThrow().firstOrNull { it.active }
            ?: error("Approve and activate a Pet Captain before showing a demo walk.")
        val source = existingDemo
        val now = Timestamp.now()
        val startedAtMillis = System.currentTimeMillis() - 12 * 60 * 1000L
        val bookingPayload = mapOf(
            "customerId" to customerId,
            "customerName" to customerName,
            "customerEmail" to studio.manjupets.model.TestFlags.DEMO_WALK_CUSTOMER_EMAIL,
            "petId" to (source?.petId ?: "demo-pet"),
            "petName" to (source?.petName ?: "Bruno"),
            "petType" to (source?.petType ?: "DOG"),
            "breed" to (source?.breed ?: "Indie"),
            "serviceId" to (source?.serviceId ?: "demo-walk"),
            "serviceName" to (source?.serviceName?.ifBlank { "Dog Walking" } ?: "Dog Walking"),
            "packageId" to (source?.packageId ?: ""),
            "packageName" to (source?.packageName ?: ""),
            "addonIds" to (source?.addonIds ?: emptyList<String>()),
            "addonNames" to (source?.addonNames ?: emptyList<String>()),
            "slotId" to "",
            "scheduledDate" to java.time.LocalDate.now().toString(),
            "scheduledStart" to "10:00",
            "addressId" to (source?.addressId ?: "demo-address"),
            "addressSummary" to (source?.addressSummary ?: "Demo walk route"),
            "specialInstructions" to "Demo live walk for testing.",
            "status" to BookingStatus.IN_PROGRESS.name,
            "amountMinorUnits" to (source?.amountMinorUnits ?: 29900L),
            "currencyCode" to (source?.currencyCode ?: "INR"),
            "assignedStaffId" to staff.uid,
            "assignedStaffName" to staff.displayName,
            "paymentMethod" to "UPI",
            "paymentStatus" to "PAID",
            "paymentReference" to "TEST_SKIP",
            "updatedAt" to now,
            "createdAt" to now,
        )
        db().collection("bookings").document(bookingId).set(bookingPayload).await()
        db().collection("booking_assignments").document(bookingId).set(
            mapOf(
                "bookingId" to bookingId,
                "customerId" to customerId,
                "customerName" to customerName,
                "staffId" to staff.uid,
                "staffName" to staff.displayName,
                "scheduledDate" to java.time.LocalDate.now().toString(),
                "scheduledStart" to "10:00",
                "serviceName" to (bookingPayload["serviceName"] as String),
                "petName" to (bookingPayload["petName"] as String),
                "petType" to (bookingPayload["petType"] as String),
                "breed" to (bookingPayload["breed"] as String),
                "addressSummary" to (bookingPayload["addressSummary"] as String),
                "specialInstructions" to "Demo live walk for testing.",
                "bookingStatus" to BookingStatus.IN_PROGRESS.name,
                "assignmentStatus" to "ACCEPTED",
                "beforePhotoUrl" to "https://example.com/demo-before.jpg",
                "beforePhotoNote" to "Demo before-walk photo",
                "notes" to "Demo live walk",
                "assignedBy" to requireAdminUid(),
                "updatedAt" to now,
                "createdAt" to now,
            ),
        ).await()
        val points = listOf(
            mapOf("lat" to 28.6139, "lng" to 77.2090, "at" to startedAtMillis, "acc" to 8.0),
            mapOf("lat" to 28.6146, "lng" to 77.2102, "at" to startedAtMillis + 180_000L, "acc" to 7.0),
            mapOf("lat" to 28.6154, "lng" to 77.2111, "at" to startedAtMillis + 360_000L, "acc" to 6.0),
            mapOf("lat" to 28.6161, "lng" to 77.2120, "at" to System.currentTimeMillis(), "acc" to 6.0),
        )
        db().collection("walk_sessions").document(bookingId).set(
            mapOf(
                "bookingId" to bookingId,
                "customerId" to customerId,
                "staffId" to staff.uid,
                "staffName" to staff.displayName,
                "petName" to (bookingPayload["petName"] as String),
                "status" to "ACTIVE",
                "beforePhotoUrl" to "https://example.com/demo-before.jpg",
                "startedAtMillis" to startedAtMillis,
                "endedAtMillis" to 0L,
                "lastUpdatedAtMillis" to System.currentTimeMillis(),
                "totalDistanceMeters" to 420.0,
                "points" to points,
                "updatedAt" to now,
            ),
        ).await()
        db().collection("bookings").document(bookingId).get().await().toBooking()
    }

    private suspend fun loadAllBookingsOrThrow(fromCache: Boolean = false): List<CustomerBooking> =
        db().collection("bookings").readSnapshot(fromCache)
            .documents.mapNotNull { it.toBooking() }
            .sortedWith(compareByDescending<CustomerBooking> { it.scheduledDate }.thenByDescending { it.scheduledStart })

    private suspend fun loadAllCustomersOrThrow(fromCache: Boolean = false): List<CustomerSummary> {
        val customerDocs = db().collection("customers").readSnapshot(fromCache).documents
        return customerDocs.map { doc ->
            CustomerSummary(
                uid = doc.id,
                displayName = doc.getString("displayName").orEmpty().ifBlank { "Customer" },
                email = doc.getString("email").orEmpty(),
                phone = doc.getString("phone").orEmpty(),
            )
        }.sortedBy { it.displayName.lowercase() }
    }

    private suspend fun loadAllStaffOrThrow(fromCache: Boolean = false): List<StaffProfile> =
        db().collection("staff").readSnapshot(fromCache)
            .documents.mapNotNull { it.toStaffProfile() }
            .sortedBy { it.displayName.lowercase() }

    private suspend fun appendStatusHistory(
        bookingId: String,
        customerId: String,
        staffId: String,
        previousStatus: String,
        newStatus: String,
        actorUid: String,
        reason: String,
    ) {
        db().collection("booking_status_history").add(
            mapOf(
                "bookingId" to bookingId,
                "customerId" to customerId,
                "staffId" to staffId,
                "previousStatus" to previousStatus,
                "newStatus" to newStatus,
                "changedBy" to actorUid,
                "reason" to reason,
                "createdAt" to Timestamp.now(),
            ),
        ).await()
    }

    private suspend fun writeAuditLog(
        actorUid: String,
        action: String,
        targetCollection: String,
        targetId: String,
        summary: String,
    ) {
        runCatching {
            db().collection("admin_audit_logs").add(
                mapOf(
                    "actorUid" to actorUid,
                    "action" to action,
                    "targetCollection" to targetCollection,
                    "targetId" to targetId,
                    "summary" to summary,
                    "createdAt" to Timestamp.now(),
                ),
            ).await()
        }
    }

    private suspend fun <T> guarded(block: suspend () -> T): AppResult<T> {
        if (!firebaseConfigured) {
            return AppResult.Failure(
                "Unable to load studio data right now. Please try again.",
            )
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

    private fun DocumentSnapshot.toBooking(): CustomerBooking? {
        if (!exists()) return null
        val status = runCatching { BookingStatus.valueOf(getString("status").orEmpty()) }.getOrNull() ?: return null
        val amount = number("amountMinorUnits") ?: 0L
        return CustomerBooking(
            id = id,
            customerId = getString("customerId").orEmpty(),
            petId = getString("petId").orEmpty(),
            petName = getString("petName").orEmpty(),
            petType = getString("petType").orEmpty(),
            breed = getString("breed").orEmpty(),
            serviceId = getString("serviceId").orEmpty(),
            serviceName = getString("serviceName").orEmpty(),
            packageId = getString("packageId").orEmpty(),
            packageName = getString("packageName").orEmpty(),
            addonIds = stringList("addonIds"),
            addonNames = stringList("addonNames"),
            slotId = getString("slotId").orEmpty(),
            scheduledDate = getString("scheduledDate").orEmpty(),
            scheduledStart = getString("scheduledStart").orEmpty(),
            addressId = getString("addressId").orEmpty(),
            addressSummary = getString("addressSummary").orEmpty(),
            specialInstructions = getString("specialInstructions").orEmpty(),
            status = status,
            amountMinorUnits = amount,
            currencyCode = getString("currencyCode").orEmpty(),
            assignedStaffId = getString("assignedStaffId").orEmpty(),
            assignedStaffName = getString("assignedStaffName").orEmpty(),
            customerName = getString("customerName").orEmpty(),
            customerEmail = getString("customerEmail").orEmpty(),
            paymentMethod = getString("paymentMethod").orEmpty(),
            paymentStatus = getString("paymentStatus").orEmpty().ifBlank { "UNPAID" },
            paymentReference = getString("paymentReference").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toAssignment(): BookingAssignment? {
        if (!exists()) return null
        val bookingStatus = runCatching {
            BookingStatus.valueOf(getString("bookingStatus").orEmpty())
        }.getOrDefault(BookingStatus.ASSIGNED)
        val assignStatus = runCatching {
            AssignmentStatus.valueOf(getString("assignmentStatus").orEmpty())
        }.getOrDefault(AssignmentStatus.PENDING)
        return BookingAssignment(
            bookingId = getString("bookingId").orEmpty().ifBlank { id },
            customerId = getString("customerId").orEmpty(),
            customerName = getString("customerName").orEmpty(),
            staffId = getString("staffId").orEmpty(),
            staffName = getString("staffName").orEmpty(),
            scheduledDate = getString("scheduledDate").orEmpty(),
            scheduledStart = getString("scheduledStart").orEmpty(),
            serviceName = getString("serviceName").orEmpty(),
            petName = getString("petName").orEmpty(),
            petType = getString("petType").orEmpty(),
            breed = getString("breed").orEmpty(),
            addressSummary = getString("addressSummary").orEmpty(),
            specialInstructions = getString("specialInstructions").orEmpty(),
            bookingStatus = bookingStatus,
            assignmentStatus = assignStatus,
            notes = getString("notes").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toHistoryEntry(): BookingStatusHistoryEntry? {
        if (!exists()) return null
        return BookingStatusHistoryEntry(
            id = id,
            bookingId = getString("bookingId").orEmpty(),
            customerId = getString("customerId").orEmpty(),
            staffId = getString("staffId").orEmpty(),
            previousStatus = getString("previousStatus").orEmpty(),
            newStatus = getString("newStatus").orEmpty(),
            changedBy = getString("changedBy").orEmpty(),
            reason = getString("reason").orEmpty(),
            timestampMillis = getTimestamp("createdAt")?.toDate()?.time ?: 0L,
        )
    }

    private fun DocumentSnapshot.toCategory(): ServiceCategory? {
        val name = getString("name")?.trim().orEmpty()
        if (!exists() || name.isEmpty()) return null
        return ServiceCategory(
            id = id,
            name = name,
            sortOrder = (getLong("sortOrder") ?: 0L).toInt(),
            active = getBoolean("active") == true,
        )
    }

    private fun DocumentSnapshot.toService(): CatalogueService? {
        val name = getString("name")?.trim().orEmpty()
        val price = number("priceMinorUnits") ?: return null
        if (!exists() || name.isEmpty()) return null
        return CatalogueService(
            id = id,
            categoryId = getString("categoryId").orEmpty(),
            name = name,
            description = getString("description").orEmpty(),
            petTypes = stringList("petTypes"),
            durationMinutes = (getLong("durationMinutes") ?: 0L).toInt(),
            priceMinorUnits = price,
            currencyCode = getString("currencyCode").orEmpty(),
            active = getBoolean("active") == true,
            featured = getBoolean("featured") == true,
        )
    }

    private fun DocumentSnapshot.toPackage(): ServicePackageOffer? {
        val name = getString("name")?.trim().orEmpty()
        val price = number("priceMinorUnits") ?: return null
        if (!exists() || name.isEmpty()) return null
        return ServicePackageOffer(
            id = id,
            name = name,
            description = getString("description").orEmpty(),
            serviceIds = stringList("serviceIds"),
            priceMinorUnits = price,
            currencyCode = getString("currencyCode").orEmpty(),
            active = getBoolean("active") == true,
            popular = getBoolean("popular") == true,
        )
    }

    private fun DocumentSnapshot.toAddon(): ServiceAddonOffer? {
        val name = getString("name")?.trim().orEmpty()
        val price = number("priceMinorUnits") ?: return null
        if (!exists() || name.isEmpty()) return null
        return ServiceAddonOffer(
            id = id,
            name = name,
            serviceIds = stringList("serviceIds"),
            priceMinorUnits = price,
            currencyCode = getString("currencyCode").orEmpty(),
            active = getBoolean("active") == true,
        )
    }

    private fun DocumentSnapshot.toStaffProfile(): StaffProfile? {
        if (!exists()) return null
        val email = getString("email").orEmpty()
        val role = runCatching { StaffJobRole.valueOf(getString("staffRole").orEmpty()) }
            .getOrDefault(StaffJobRole.GROOMER)
        return StaffProfile(
            uid = id,
            email = email,
            displayName = getString("displayName").orEmpty().ifBlank { email.substringBefore("@") },
            staffRole = role,
            phone = getString("phone").orEmpty(),
            specializations = stringList("specializations"),
            active = getBoolean("active") != false,
            availabilityNote = getString("availabilityNote").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toWalkerApplication(): WalkerApplication? {
        if (!exists()) return null
        val status = runCatching { WalkerApplicationStatus.valueOf(getString("status").orEmpty()) }
            .getOrDefault(WalkerApplicationStatus.PENDING)
        return WalkerApplication(
            uid = id,
            email = getString("email").orEmpty(),
            fullName = getString("fullName").orEmpty(),
            dateOfBirth = getString("dateOfBirth").orEmpty(),
            mobileNumber = getString("mobileNumber").orEmpty(),
            address = getString("address").orEmpty(),
            aadhaarPhotoUrl = getString("aadhaarPhotoUrl").orEmpty(),
            status = status,
            reviewNote = getString("reviewNote").orEmpty(),
            depositAmountMinorUnits = getLong("depositAmountMinorUnits") ?: WalkerDeposit.AMOUNT_MINOR_UNITS,
            depositCurrencyCode = getString("depositCurrencyCode") ?: WalkerDeposit.CURRENCY,
            razorpayOrderId = getString("razorpayOrderId").orEmpty(),
            razorpayPaymentId = getString("razorpayPaymentId").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toStaffInvite(): StaffInviteRecord? {
        if (!exists()) return null
        val role = runCatching { StaffJobRole.valueOf(getString("staffRole").orEmpty()) }
            .getOrDefault(StaffJobRole.GROOMER)
        return StaffInviteRecord(
            email = getString("email").orEmpty().ifBlank { id },
            staffRole = role,
            invitedBy = getString("invitedBy").orEmpty(),
            claimed = getBoolean("claimed") == true,
            claimedBy = getString("claimedBy").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toPet(): PetProfile? {
        if (!exists()) return null
        val type = runCatching { PetType.valueOf(getString("petType").orEmpty()) }.getOrDefault(PetType.DOG)
        val name = getString("name").orEmpty()
        if (name.isBlank()) return null
        return PetProfile(
            id = id,
            customerId = getString("customerId").orEmpty(),
            name = name,
            petType = type,
            breed = getString("breed").orEmpty(),
            ageYears = (getLong("ageYears") ?: 0L).toInt(),
            vaccinationNotes = getString("vaccinationNotes").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toAddress(): ServiceAddress? {
        if (!exists()) return null
        val line1 = getString("line1").orEmpty()
        if (line1.isBlank()) return null
        return ServiceAddress(
            id = id,
            customerId = getString("customerId").orEmpty(),
            label = getString("label").orEmpty(),
            line1 = line1,
            line2 = getString("line2").orEmpty(),
            city = getString("city").orEmpty(),
            pincode = getString("pincode").orEmpty(),
            notes = getString("notes").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toSlot(): AvailabilitySlot? {
        if (!exists()) return null
        val date = getString("date").orEmpty()
        val start = getString("startTime").orEmpty()
        if (date.isBlank() || start.isBlank()) return null
        return AvailabilitySlot(
            id = id,
            date = date,
            startTime = start,
            endTime = getString("endTime").orEmpty(),
            serviceId = getString("serviceId").orEmpty(),
            active = getBoolean("active") == true,
        )
    }

    private fun DocumentSnapshot.toServiceArea(): ServiceArea? {
        if (!exists()) return null
        val name = getString("name").orEmpty()
        if (name.isBlank()) return null
        return ServiceArea(
            id = id,
            name = name,
            city = getString("city").orEmpty(),
            pincodes = stringList("pincodes"),
            active = getBoolean("active") == true,
        )
    }

    private fun DocumentSnapshot.toOffer(): StudioOffer? {
        if (!exists()) return null
        val title = getString("title").orEmpty()
        if (title.isBlank()) return null
        return StudioOffer(id, title, getString("description").orEmpty(), getBoolean("active") == true)
    }

    private fun DocumentSnapshot.toReview(): PublishedReview? {
        if (!exists()) return null
        val comment = getString("comment").orEmpty()
        if (comment.isBlank()) return null
        return PublishedReview(
            id = id,
            customerName = getString("customerName").orEmpty().ifBlank { "Customer" },
            comment = comment,
            rating = (getLong("rating") ?: 0L).toInt(),
            published = getBoolean("published") == true,
        )
    }

    private fun DocumentSnapshot.toContact(): BusinessContact = BusinessContact(
        studioName = getString("studioName").orEmpty(),
        phone = getString("phone").orEmpty(),
        email = getString("email").orEmpty(),
        address = getString("address").orEmpty(),
        supportNote = getString("supportNote").orEmpty(),
        upiId = getString("upiId").orEmpty(),
    )

    private fun DocumentSnapshot.toAuditLog(): AdminAuditLog? {
        if (!exists()) return null
        return AdminAuditLog(
            id = id,
            actorUid = getString("actorUid").orEmpty(),
            action = getString("action").orEmpty(),
            targetCollection = getString("targetCollection").orEmpty(),
            targetId = getString("targetId").orEmpty(),
            summary = getString("summary").orEmpty(),
            timestampMillis = getTimestamp("createdAt")?.toDate()?.time ?: 0L,
        )
    }

    private fun DocumentSnapshot.number(field: String): Long? = when (val value = get(field)) {
        is Long -> value
        is Int -> value.toLong()
        is Double -> value.toLong()
        else -> null
    }

    private fun DocumentSnapshot.stringList(field: String): List<String> {
        val raw = get(field) as? List<*> ?: return emptyList()
        return raw.mapNotNull { it as? String }
    }
}
