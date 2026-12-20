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
            slot = null,
            address = null,
            specialInstructions = "",
        )
        assertEquals("Select a pet or add a new one.", BookingDraftValidator.error(draft))
    }

    @Test
    fun completeDraftWithLoadedValuesIsAccepted() {
        val pet = PetProfile("pet-1", "cust-1", "Bruno", PetType.DOG, "Indie", 3, "Vaccinated")
        val slot = AvailabilitySlot("slot-1", "2026-12-21", "10:00", "11:00", "svc-runtime", true)
        val address = ServiceAddress("addr-1", "cust-1", "Home", "12 Lake Road", "", "Bengaluru", "560001", "")
        val draft = BookingDraft(
            petType = PetType.DOG,
            pet = pet,
            breed = "Indie",
            service = service,
            selectedPackage = pack,
            addons = listOf(addon),
            slot = slot,
            address = address,
            specialInstructions = "Nervous with dryers",
        )
        assertNull(BookingDraftValidator.error(draft))
    }
}
