package studio.manjupets.model

/**
 * Totals are calculated only from catalogue values loaded at runtime.
 * The apps do not ship service prices.
 */
object BookingQuote {
    fun totalMinorUnits(
        service: CatalogueService,
        selectedPackage: ServicePackageOffer?,
        addons: List<ServiceAddonOffer>,
    ): Long {
        val base = selectedPackage?.priceMinorUnits ?: service.priceMinorUnits
        return base + addons.sumOf { it.priceMinorUnits }
    }

    fun currencyCode(
        service: CatalogueService,
        selectedPackage: ServicePackageOffer?,
        addons: List<ServiceAddonOffer>,
    ): String {
        val codes = buildList {
            add(selectedPackage?.currencyCode ?: service.currencyCode)
            addons.forEach { add(it.currencyCode) }
        }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return codes.singleOrNull().orEmpty()
    }
}

data class BookingDraft(
    val petType: PetType?,
    val pet: PetProfile?,
    val breed: String,
    val service: CatalogueService?,
    val selectedPackage: ServicePackageOffer?,
    val addons: List<ServiceAddonOffer>,
    val scheduledDate: String,
    val scheduledStart: String,
    val address: ServiceAddress?,
    val specialInstructions: String,
    val paymentMethod: CheckoutMethod?,
)

object BookingDraftValidator {
    fun error(draft: BookingDraft): String? {
        if (draft.petType == null) return "Select a pet type."
        if (draft.pet == null) return "Select a pet or add a new one."
        if (draft.pet.petType != draft.petType) return "The selected pet does not match the pet type."
        if (draft.breed.isBlank()) return "Enter the breed."
        val service = draft.service ?: return "Select a service from the catalogue."
        if (!service.active || service.priceMinorUnits < 0 || service.currencyCode.isBlank()) {
            return "That service is not available to book."
        }
        if (service.petTypes.isNotEmpty() && draft.petType.name !in service.petTypes) {
            return "That service is not offered for this pet type."
        }
        draft.selectedPackage?.let { pack ->
            if (!pack.active || pack.currencyCode.isBlank()) return "That package is not available."
            if (pack.serviceIds.isNotEmpty() && service.id !in pack.serviceIds) {
                return "That package does not include the selected service."
            }
        }
        draft.addons.forEach { addon ->
            if (!addon.active || addon.currencyCode.isBlank()) return "An add-on is not available."
            if (addon.serviceIds.isNotEmpty() && service.id !in addon.serviceIds) {
                return "An add-on does not apply to the selected service."
            }
        }
        if (BookingQuote.currencyCode(service, draft.selectedPackage, draft.addons).isBlank()) {
            return "The catalogue prices do not share one currency."
        }
        if (draft.scheduledDate.isBlank()) return "Select a date."
        if (!draft.scheduledDate.matches(Regex("""\d{4}-\d{2}-\d{2}"""))) {
            return "Select a valid date."
        }
        if (draft.scheduledStart.isBlank()) return "Select a time."
        if (!draft.scheduledStart.matches(Regex("""\d{2}:\d{2}"""))) {
            return "Select a valid time."
        }
        if (draft.address == null) return "Select a service address."
        if (draft.paymentMethod == null) return "Select UPI, card, or cash."
        return null
    }
}
