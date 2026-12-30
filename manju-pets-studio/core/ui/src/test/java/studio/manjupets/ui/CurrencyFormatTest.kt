package studio.manjupets.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyFormatTest {
    @Test
    fun rupeesUseSymbolAndIndianGrouping() {
        assertEquals("₹199", formatCurrencyMinorUnits(19_900, "INR"))
        assertEquals("₹1,797", formatCurrencyMinorUnits(179_700, "inr"))
        assertEquals("₹12,34,567", formatCurrencyMinorUnits(123_456_700, "INR"))
    }

    @Test
    fun paiseShownOnlyWhenPresent() {
        assertEquals("₹999.50", formatCurrencyMinorUnits(99_950, "INR"))
        assertEquals("₹0.05", formatCurrencyMinorUnits(5, "INR"))
    }

    @Test
    fun blankCurrencyDefaultsToRupeesAndNegativesKeepSign() {
        assertEquals("₹250", formatCurrencyMinorUnits(25_000, " "))
        assertEquals("-₹1,000", formatCurrencyMinorUnits(-100_000, "INR"))
    }

    @Test
    fun otherCurrenciesKeepCodePrefix() {
        assertEquals("USD 1234.50", formatCurrencyMinorUnits(123_450, "USD"))
    }
}

class ScheduleFormatTest {
    @Test
    fun formatsIsoDateAndTime() {
        assertEquals("Fri, 1 Jan · 11:00 AM", formatScheduleFriendly("2027-01-01", "11:00"))
        assertEquals("Thu, 31 Dec · 4:00 PM", formatScheduleFriendly("2026-12-31", "16:00"))
    }

    @Test
    fun keepsRawTextWhenUnparseable() {
        assertEquals("Tomorrow · 7:30 AM", formatScheduleFriendly("Tomorrow", "07:30"))
        assertEquals("Wed, 30 Dec", formatScheduleFriendly("2026-12-30", ""))
    }
}

class FriendlyLabelTest {
    @Test
    fun datesMonthsAndSlotsAreReadable() {
        assertEquals("Fri, 1 Jan 2027", formatDateFriendly("2027-01-01"))
        assertEquals("Jan 2027", formatMonthFriendly("2027-01"))
        assertEquals("Tue, 29 Dec · 9:00 – 10:00 AM", formatSlotFriendly("2026-12-29", "09:00", "10:00"))
        assertEquals("Tue, 29 Dec · 12:00 – 1:00 PM", formatSlotFriendly("2026-12-29", "12:00", "13:00"))
        assertEquals("Tue, 29 Dec · 11:00 AM – 12:00 PM", formatSlotFriendly("2026-12-29", "11:00", "12:00"))
        assertEquals("soon", formatDateFriendly("soon"))
        assertEquals("2027-13", formatMonthFriendly("2027-13"))
    }

    @Test
    fun rawStatusCodesBecomeSentenceCase() {
        assertEquals("Pending", formatStatusLabel("PENDING"))
        assertEquals("In progress", formatStatusLabel("IN_PROGRESS"))
        assertEquals("Waiting for review", formatStatusLabel("Waiting for review"))
        assertEquals("Paid", formatStatusLabel("Paid"))
    }

    @Test
    fun bookingReferenceIsShortUppercaseSuffix() {
        assertEquals("#1CZ0DK2A", formatBookingRef("Q7mXr9LpA3vT1cZ0dK2a"))
        assertEquals("#AB12", formatBookingRef("ab12"))
    }
}
