package studio.manjupets.staff

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.manjupets.model.AssignmentStatus
import studio.manjupets.model.BookingAssignment
import studio.manjupets.model.BookingStatus
import studio.manjupets.staff.ui.StaffJobFilter
import studio.manjupets.staff.ui.StaffWorkspaceViewModel

class StaffAssignmentFilterTest {
    private fun job(id: String, assign: AssignmentStatus, status: BookingStatus) = BookingAssignment(
        bookingId = id,
        customerId = "cust-1",
        customerName = "Asha",
        staffId = "staff-1",
        staffName = "Kiran",
        scheduledDate = "2026-12-21",
        scheduledStart = "10:00",
        serviceName = "Premium Bath",
        petName = "Bruno",
        petType = "DOG",
        breed = "Golden Retriever",
        addressSummary = "Indiranagar, Bengaluru",
        specialInstructions = "",
        bookingStatus = status,
        assignmentStatus = assign,
    )

    @Test
    fun filtersStaffAssignmentsByWorkflowStage() {
        val sample = listOf(
            job("b1", AssignmentStatus.PENDING, BookingStatus.ASSIGNED),
            job("b2", AssignmentStatus.ACCEPTED, BookingStatus.CONFIRMED),
            job("b3", AssignmentStatus.ACCEPTED, BookingStatus.IN_PROGRESS),
            job("b4", AssignmentStatus.ACCEPTED, BookingStatus.COMPLETED),
            job("b5", AssignmentStatus.REJECTED, BookingStatus.ASSIGNED),
        )

        assertEquals(1, StaffWorkspaceViewModel.filterAssignments(sample, StaffJobFilter.PENDING).size)
        assertEquals(1, StaffWorkspaceViewModel.filterAssignments(sample, StaffJobFilter.ACTIVE).size)
        assertEquals(1, StaffWorkspaceViewModel.filterAssignments(sample, StaffJobFilter.IN_PROGRESS).size)
        assertEquals(1, StaffWorkspaceViewModel.filterAssignments(sample, StaffJobFilter.COMPLETED).size)
    }
}
