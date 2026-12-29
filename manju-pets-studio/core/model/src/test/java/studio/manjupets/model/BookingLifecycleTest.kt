package studio.manjupets.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookingLifecycleTest {
    @Test
    fun clientRolesCannotDirectlyRefundBookings() {
        for (role in AppRole.entries) {
            for (from in BookingStatus.entries) {
                assertFalse(
                    "$role must not set REFUNDED from $from",
                    BookingLifecycle.canTransition(from, BookingStatus.REFUNDED, role),
                )
            }
        }
        assertFalse(BookingLifecycle.canTransition(BookingStatus.REQUESTED, BookingStatus.CONFIRMED, AppRole.CUSTOMER))
        assertFalse(BookingLifecycle.canTransition(BookingStatus.ASSIGNED, BookingStatus.CONFIRMED, AppRole.STAFF))
        assertTrue(BookingLifecycle.canTransition(BookingStatus.REQUESTED, BookingStatus.CONFIRMED, AppRole.ADMIN))
        assertTrue(BookingLifecycle.isServerOnlyTarget(BookingStatus.REFUNDED))
        assertFalse(BookingLifecycle.isServerOnlyTarget(BookingStatus.CONFIRMED))
    }

    @Test
    fun customerCanOnlyCancelRequestedBookings() {
        assertTrue(BookingLifecycle.canTransition(BookingStatus.REQUESTED, BookingStatus.CANCELLED, AppRole.CUSTOMER))
        assertFalse(BookingLifecycle.canTransition(BookingStatus.APPROVED, BookingStatus.CANCELLED, AppRole.CUSTOMER))
        assertFalse(BookingLifecycle.canTransition(BookingStatus.REQUESTED, BookingStatus.APPROVED, AppRole.CUSTOMER))
    }

    @Test
    fun adminCanReviewApproveAssignAndCancel() {
        assertTrue(BookingLifecycle.canTransition(BookingStatus.REQUESTED, BookingStatus.UNDER_REVIEW, AppRole.ADMIN))
        assertTrue(BookingLifecycle.canTransition(BookingStatus.REQUESTED, BookingStatus.APPROVED, AppRole.ADMIN))
        assertTrue(BookingLifecycle.canTransition(BookingStatus.APPROVED, BookingStatus.ASSIGNED, AppRole.ADMIN))
        assertTrue(BookingLifecycle.canTransition(BookingStatus.ASSIGNED, BookingStatus.PAYMENT_PENDING, AppRole.ADMIN))
        assertTrue(BookingLifecycle.canTransition(BookingStatus.COMPLETED, BookingStatus.REFUND_PENDING, AppRole.ADMIN))
        assertFalse(BookingLifecycle.canTransition(BookingStatus.CANCELLED, BookingStatus.APPROVED, AppRole.ADMIN))
    }

    @Test
    fun staffCanOnlyProgressConfirmedAndInProgressJobs() {
        assertTrue(BookingLifecycle.canTransition(BookingStatus.CONFIRMED, BookingStatus.IN_PROGRESS, AppRole.STAFF))
        assertTrue(BookingLifecycle.canTransition(BookingStatus.IN_PROGRESS, BookingStatus.COMPLETED, AppRole.STAFF))
        assertFalse(BookingLifecycle.canTransition(BookingStatus.REQUESTED, BookingStatus.IN_PROGRESS, AppRole.STAFF))
        assertEquals("Under Review", BookingStatus.UNDER_REVIEW.displayLabel())
    }
}
