package studio.manjupets.model

import org.junit.Assert.assertEquals
import org.junit.Test

class BookingStatusTest {
    @Test
    fun lifecycleContainsTheSpecifiedStates() {
        assertEquals(12, BookingStatus.entries.size)
        assertEquals(BookingStatus.REQUESTED, BookingStatus.valueOf("REQUESTED"))
        assertEquals(BookingStatus.REFUNDED, BookingStatus.valueOf("REFUNDED"))
    }
}
