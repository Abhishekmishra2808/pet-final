package studio.manjupets.admin

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.manjupets.admin.ui.AdminBookingsViewModel
import studio.manjupets.admin.ui.BookingFilter
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.CustomerBooking

class AdminBookingsFilterTest {
    private fun booking(id: String, status: BookingStatus) = CustomerBooking(
        id = id,
        customerId = "c1",
        petId = "p1",
        petName = "Coco",
        petType = "DOG",
        breed = "Poodle",
        serviceId = "s1",
        serviceName = "Full Grooming",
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
        status = status,
        amountMinorUnits = 120000,
        currencyCode = "INR",
    )

    @Test
    fun filtersBookingsByLifecycleGroup() {
        val sample = listOf(
            booking("1", BookingStatus.REQUESTED),
            booking("2", BookingStatus.UNDER_REVIEW),
            booking("3", BookingStatus.APPROVED),
            booking("4", BookingStatus.ASSIGNED),
            booking("5", BookingStatus.COMPLETED),
            booking("6", BookingStatus.CANCELLED),
            booking("7", BookingStatus.REJECTED),
        )

        assertEquals(7, AdminBookingsViewModel.filterBookings(sample, BookingFilter.ALL).size)
        assertEquals(2, AdminBookingsViewModel.filterBookings(sample, BookingFilter.PENDING).size)
        assertEquals(2, AdminBookingsViewModel.filterBookings(sample, BookingFilter.ACTIVE).size)
        assertEquals(1, AdminBookingsViewModel.filterBookings(sample, BookingFilter.COMPLETED).size)
        assertEquals(2, AdminBookingsViewModel.filterBookings(sample, BookingFilter.CLOSED).size)
    }
}
