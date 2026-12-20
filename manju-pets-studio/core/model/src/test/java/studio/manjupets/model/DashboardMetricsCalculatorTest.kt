package studio.manjupets.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardMetricsCalculatorTest {
    private fun booking(id: String, date: String, status: BookingStatus, amount: Long) = CustomerBooking(
        id = id,
        customerId = "cust-1",
        petId = "pet-1",
        petName = "Bruno",
        petType = "DOG",
        breed = "Indie",
        serviceId = "svc-1",
        serviceName = "Bath",
        packageId = "",
        packageName = "",
        addonIds = emptyList(),
        addonNames = emptyList(),
        slotId = "slot-1",
        scheduledDate = date,
        scheduledStart = "10:00",
        addressId = "addr-1",
        addressSummary = "Bengaluru",
        specialInstructions = "",
        status = status,
        amountMinorUnits = amount,
        currencyCode = "INR",
    )

    @Test
    fun computesCountsRevenueAndPeriodBreakdowns() {
        val bookings = listOf(
            booking("b1", "2026-12-20", BookingStatus.REQUESTED, 100000),
            booking("b2", "2026-12-20", BookingStatus.COMPLETED, 150000),
            booking("b3", "2026-12-19", BookingStatus.ASSIGNED, 200000),
            booking("b4", "2026-11-15", BookingStatus.CANCELLED, 80000),
        )
        val customers = listOf(
            CustomerSummary("cust-1", "Asha", "asha@example.com"),
            CustomerSummary("cust-2", "Ravi", "ravi@example.com"),
        )
        val staff = listOf(
            StaffProfile("st-1", "g1@example.com", "Kiran", StaffJobRole.GROOMER, active = true),
            StaffProfile("st-2", "g2@example.com", "Meera", StaffJobRole.WALKER, active = false),
        )

        val metrics = DashboardMetricsCalculator.compute(bookings, customers, staff)

        assertEquals(4, metrics.totalBookings)
        assertEquals(1, metrics.pendingBookings)
        assertEquals(1, metrics.activeBookings)
        assertEquals(1, metrics.completedBookings)
        assertEquals(1, metrics.cancelledOrRejectedBookings)
        assertEquals(2, metrics.totalCustomers)
        assertEquals(1, metrics.activeStaffCount)
        assertEquals(150000L, metrics.completedRevenueMinorUnits)
        assertEquals(200000L, metrics.pipelineRevenueMinorUnits)
        assertEquals("INR", metrics.currencyCode)
        assertEquals("2026-12-20", metrics.dailyReports.first().period)
        assertEquals(2, metrics.dailyReports.first().totalBookings)
        assertEquals("2026-12", metrics.monthlyReports.first().period)
        assertEquals(3, metrics.monthlyReports.first().totalBookings)
    }

    @Test
    fun catalogueValidatorRejectsInvalidInputsAndAcceptsValidOnes() {
        assertEquals(
            "Enter a 3-letter currency code such as INR.",
            CatalogueInputValidator.validateService("Bath", "cat-1", 45, 50000, "RUPEES"),
        )
        assertNull(CatalogueInputValidator.validateService("Bath", "cat-1", 45, 50000, "INR"))
        assertEquals(
            "End time must be after start time.",
            CatalogueInputValidator.validateSlot("2026-12-21", "11:00", "10:00"),
        )
        assertNull(CatalogueInputValidator.validateSlot("2026-12-21", "10:00", "11:00"))
    }
}
