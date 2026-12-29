package studio.manjupets.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookingQuoteTest {
    private val service = CatalogueService(
        id = "svc-runtime",
        categoryId = "cat-runtime",
        name = "Runtime service",
        description = "Loaded from Firestore",
        petTypes = listOf("DOG"),
        durationMinutes = 45,
        priceMinorUnits = 150000,
        currencyCode = "INR",
        active = true,
        featured = true,
    )

    private val pack = ServicePackageOffer(
        id = "pkg-runtime",
        name = "Runtime package",
        description = "",
        serviceIds = listOf("svc-runtime"),
        priceMinorUnits = 220000,
        currencyCode = "INR",
        active = true,
        popular = true,
    )

    private val addon = ServiceAddonOffer(
        id = "add-runtime",
        name = "Runtime add-on",
        serviceIds = listOf("svc-runtime"),
        priceMinorUnits = 25000,
        currencyCode = "INR",
        active = true,
    )

    @Test
    fun quoteUsesLoadedCataloguePrices() {
        assertEquals(150000, BookingQuote.totalMinorUnits(service, null, emptyList()))
        assertEquals(245000, BookingQuote.totalMinorUnits(service, pack, listOf(addon)))
        assertEquals("INR", BookingQuote.currencyCode(service, pack, listOf(addon)))
    }

    @Test
    fun incompleteDraftIsRejected() {
        val draft = BookingDraft(
            petType = PetType.DOG,
            pet = null,
            breed = "Indie",
            service = service,
            selectedPackage = null,
            addons = emptyList(),
            scheduledDate = "",
            scheduledStart = "",
            address = null,
            specialInstructions = "",
            paymentMethod = CheckoutMethod.UPI,
        )
        assertEquals("Select a pet or add a new one.", BookingDraftValidator.error(draft))
    }

    @Test
    fun completeDraftWithLoadedValuesIsAccepted() {
        val pet = PetProfile("pet-1", "cust-1", "Bruno", PetType.DOG, "Indie", 3, "Vaccinated")
        val address = ServiceAddress("addr-1", "cust-1", "Home", "12 Lake Road", "", "Bengaluru", "560001", "")
        val draft = BookingDraft(
            petType = PetType.DOG,
            pet = pet,
            breed = "Indie",
            service = service,
            selectedPackage = pack,
            addons = listOf(addon),
            scheduledDate = "2027-01-15",
            scheduledStart = "10:30",
            address = address,
            specialInstructions = "Nervous with dryers",
            paymentMethod = CheckoutMethod.CASH,
        )
        assertNull(BookingDraftValidator.error(draft))
        assertEquals("Select UPI, card, or cash.", BookingDraftValidator.error(draft.copy(paymentMethod = null)))
    }
}
