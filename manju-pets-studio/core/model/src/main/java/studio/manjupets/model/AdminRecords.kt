package studio.manjupets.model

enum class StaffJobRole {
    GROOMER,
    WALKER,
    TRAINER,
    BOARDING_CARER,
    SUPERVISOR,
}

enum class AssignmentStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
}

data class CustomerSummary(
    val uid: String,
    val displayName: String,
    val email: String,
    val phone: String = "",
    val disabled: Boolean = false,
)

data class StaffProfile(
    val uid: String,
    val email: String,
    val displayName: String,
    val staffRole: StaffJobRole,
    val phone: String = "",
    val specializations: List<String> = emptyList(),
    val active: Boolean = true,
    val availabilityNote: String = "",
)

data class StaffInviteRecord(
    val email: String,
    val staffRole: StaffJobRole,
    val invitedBy: String,
    val claimed: Boolean,
    val claimedBy: String = "",
)

data class BookingAssignment(
    val bookingId: String,
    val customerId: String,
    val customerName: String,
    val staffId: String,
    val staffName: String,
    val scheduledDate: String,
    val scheduledStart: String,
    val serviceName: String,
    val petName: String,
    val petType: String,
    val breed: String,
    val addressSummary: String,
    val specialInstructions: String,
    val bookingStatus: BookingStatus,
    val assignmentStatus: AssignmentStatus = AssignmentStatus.PENDING,
    val notes: String = "",
    val staffResponseNote: String = "",
    val beforePhotoNote: String = "",
    val afterPhotoNote: String = "",
    val beforePhotoUrl: String = "",
    val afterPhotoUrl: String = "",
)

data class InAppNotification(
    val id: String,
    val userId: String,
    val title: String,
    val body: String,
    val bookingId: String = "",
    val read: Boolean = false,
    val createdAtMillis: Long = 0L,
)

data class BookingStatusHistoryEntry(
    val id: String,
    val bookingId: String,
    val customerId: String,
    val staffId: String,
    val previousStatus: String,
    val newStatus: String,
    val changedBy: String,
    val reason: String,
    val timestampMillis: Long,
)

data class ServiceArea(
    val id: String,
    val name: String,
    val city: String,
    val pincodes: List<String>,
    val active: Boolean,
)

data class AdminAuditLog(
    val id: String,
    val actorUid: String,
    val action: String,
    val targetCollection: String,
    val targetId: String,
    val summary: String,
    val timestampMillis: Long,
)

data class PeriodBookingSummary(
    val period: String,
    val totalBookings: Int,
    val completedBookings: Int,
    val revenueMinorUnits: Long,
)

data class DashboardMetrics(
    val totalBookings: Int,
    val pendingBookings: Int,
    val activeBookings: Int,
    val completedBookings: Int,
    val cancelledOrRejectedBookings: Int,
    val totalCustomers: Int,
    val activeStaffCount: Int,
    val completedRevenueMinorUnits: Long,
    val pipelineRevenueMinorUnits: Long,
    val currencyCode: String,
    val dailyReports: List<PeriodBookingSummary>,
    val monthlyReports: List<PeriodBookingSummary>,
)

object DashboardMetricsCalculator {
    private val pendingStatuses = setOf(
        BookingStatus.REQUESTED,
        BookingStatus.UNDER_REVIEW,
    )

    private val activeStatuses = setOf(
        BookingStatus.APPROVED,
        BookingStatus.ASSIGNED,
        BookingStatus.PAYMENT_PENDING,
        BookingStatus.CONFIRMED,
        BookingStatus.IN_PROGRESS,
    )

    private val closedNegativeStatuses = setOf(
        BookingStatus.CANCELLED,
        BookingStatus.REJECTED,
        BookingStatus.REFUND_PENDING,
        BookingStatus.REFUNDED,
    )

    fun compute(
        bookings: List<CustomerBooking>,
        customers: List<CustomerSummary>,
        staff: List<StaffProfile>,
    ): DashboardMetrics {
        val currencies = bookings.map { it.currencyCode.trim() }.filter { it.isNotEmpty() }.distinct()
        val currency = currencies.singleOrNull().orEmpty()
        val completed = bookings.filter { it.status == BookingStatus.COMPLETED }
        val active = bookings.filter { it.status in activeStatuses }

        val daily = bookings
            .filter { it.scheduledDate.length >= 10 }
            .groupBy { it.scheduledDate.take(10) }
            .entries
            .sortedByDescending { it.key }
            .take(14)
            .map { (day, items) ->
                PeriodBookingSummary(
                    period = day,
                    totalBookings = items.size,
                    completedBookings = items.count { it.status == BookingStatus.COMPLETED },
                    revenueMinorUnits = items
                        .filter { it.status == BookingStatus.COMPLETED }
                        .sumOf { it.amountMinorUnits },
                )
            }

        val monthly = bookings
            .filter { it.scheduledDate.length >= 7 }
            .groupBy { it.scheduledDate.take(7) }
            .entries
            .sortedByDescending { it.key }
            .take(12)
            .map { (month, items) ->
                PeriodBookingSummary(
                    period = month,
                    totalBookings = items.size,
                    completedBookings = items.count { it.status == BookingStatus.COMPLETED },
                    revenueMinorUnits = items
                        .filter { it.status == BookingStatus.COMPLETED }
                        .sumOf { it.amountMinorUnits },
                )
            }

        return DashboardMetrics(
            totalBookings = bookings.size,
            pendingBookings = bookings.count { it.status in pendingStatuses },
            activeBookings = active.size,
            completedBookings = completed.size,
            cancelledOrRejectedBookings = bookings.count { it.status in closedNegativeStatuses },
            totalCustomers = customers.size,
            activeStaffCount = staff.count { it.active },
            completedRevenueMinorUnits = completed.sumOf { it.amountMinorUnits },
            pipelineRevenueMinorUnits = active.sumOf { it.amountMinorUnits },
            currencyCode = currency,
            dailyReports = daily,
            monthlyReports = monthly,
        )
    }
}

object CatalogueInputValidator {
    private val dateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val timeRegex = Regex("^\\d{2}:\\d{2}$")

    fun validateCategory(name: String, sortOrder: Int): String? {
        if (name.trim().isEmpty()) return "Enter a category name."
        if (sortOrder < 0) return "Sort order cannot be negative."
        return null
    }

    fun validateService(
        name: String,
        categoryId: String,
        durationMinutes: Int,
        priceMinorUnits: Long,
        currencyCode: String,
    ): String? {
        if (name.trim().isEmpty()) return "Enter a service name."
        if (categoryId.trim().isEmpty()) return "Select a category."
        if (durationMinutes <= 0) return "Duration must be greater than zero minutes."
        if (priceMinorUnits < 0) return "Price cannot be negative."
        if (currencyCode.trim().length != 3) return "Enter a 3-letter currency code such as INR."
        return null
    }

    fun validatePackage(
        name: String,
        priceMinorUnits: Long,
        currencyCode: String,
    ): String? {
        if (name.trim().isEmpty()) return "Enter a package name."
        if (priceMinorUnits < 0) return "Price cannot be negative."
        if (currencyCode.trim().length != 3) return "Enter a 3-letter currency code such as INR."
        return null
    }

    fun validateAddon(
        name: String,
        priceMinorUnits: Long,
        currencyCode: String,
    ): String? {
        if (name.trim().isEmpty()) return "Enter an add-on name."
        if (priceMinorUnits < 0) return "Price cannot be negative."
        if (currencyCode.trim().length != 3) return "Enter a 3-letter currency code such as INR."
        return null
    }

    fun validateSlot(date: String, startTime: String, endTime: String): String? {
        if (!dateRegex.matches(date.trim())) return "Enter date as YYYY-MM-DD."
        if (!timeRegex.matches(startTime.trim())) return "Enter start time as HH:MM."
        if (endTime.trim().isNotEmpty() && !timeRegex.matches(endTime.trim())) {
            return "Enter end time as HH:MM."
        }
        if (endTime.trim().isNotEmpty() && endTime.trim() <= startTime.trim()) {
            return "End time must be after start time."
        }
        return null
    }

    fun validateServiceArea(name: String, city: String, pincodes: List<String>): String? {
        if (name.trim().isEmpty()) return "Enter a service area name."
        if (city.trim().isEmpty()) return "Enter a city."
        if (pincodes.none { it.trim().isNotEmpty() }) return "Enter at least one pincode."
        return null
    }
}
