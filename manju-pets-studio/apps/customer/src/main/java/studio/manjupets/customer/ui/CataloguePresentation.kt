package studio.manjupets.customer.ui

import studio.manjupets.model.CatalogueService
import studio.manjupets.model.ServiceAddonOffer
import studio.manjupets.model.ServiceCategory
import studio.manjupets.model.ServicePackageOffer

enum class ServiceGroup(val title: String, val subtitle: String) {
    FULL_GROOM("Full grooms and haircuts", "Bath, trim, and finish in one visit"),
    BATH_SPA("Baths and spa", "Wash, dry, and coat care"),
    COAT_CARE("Coat treatments", "Brush-out, de-shed, and skin care"),
    QUICK_CARE("Quick care", "Short visits you can book on their own"),
    WALKS("Walks", "Neighbourhood walks"),
    TRAINING("Training", "Obedience and manners"),
    BOARDING("Boarding", "Day and overnight stays"),
    OTHER("More services", "Other studio visits"),
}

fun normalizeOfferName(name: String): String =
    name.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

fun addonNameSet(addons: List<ServiceAddonOffer>): Set<String> =
    addons.map { normalizeOfferName(it.name) }.filter { it.isNotBlank() }.toSet()

fun primaryServices(
    services: List<CatalogueService>,
    addons: List<ServiceAddonOffer>,
): List<CatalogueService> {
    val extras = addonNameSet(addons)
    return services.filter { normalizeOfferName(it.name) !in extras }
}

fun serviceGroup(service: CatalogueService, categoryName: String = ""): ServiceGroup {
    val name = service.name.lowercase()
    val category = categoryName.lowercase()
    return when {
        "walk" in name || "walk" in category -> ServiceGroup.WALKS
        "train" in name || "obedience" in name || "train" in category -> ServiceGroup.TRAINING
        "board" in name || "board" in category -> ServiceGroup.BOARDING
        "groom" in name || "haircut" in name || "styling" in name ||
            "hygiene cut" in name || "puppy" in name -> ServiceGroup.FULL_GROOM
        "shed" in name || "brush" in name || "blow" in name || "condition" in name ||
            "tick" in name || "flea" in name -> ServiceGroup.COAT_CARE
        "bath" in name || "spa" in name || "shampoo" in name -> ServiceGroup.BATH_SPA
        service.durationMinutes in 1..25 -> ServiceGroup.QUICK_CARE
        else -> ServiceGroup.OTHER
    }
}

fun groupedPrimaryServices(
    services: List<CatalogueService>,
    addons: List<ServiceAddonOffer>,
    categories: List<ServiceCategory>,
): List<Pair<ServiceGroup, List<CatalogueService>>> {
    val categoryNames = categories.associate { it.id to it.name }
    return primaryServices(services, addons)
        .groupBy { serviceGroup(it, categoryNames[it.categoryId].orEmpty()) }
        .toList()
        .sortedBy { it.first.ordinal }
}

fun relevantPackages(
    packages: List<ServicePackageOffer>,
    visibleServices: List<CatalogueService>,
    categoryName: String,
): List<ServicePackageOffer> {
    val serviceIds = visibleServices.map { it.id }.toSet()
    val category = categoryName.lowercase()
    val serviceNames = visibleServices.map { normalizeOfferName(it.name) }.toSet()
    return packages.filter { pack ->
        if (normalizeOfferName(pack.name) in serviceNames) return@filter false
        when {
            pack.serviceIds.any { it in serviceIds } -> true
            pack.serviceIds.isNotEmpty() -> false
            category.isBlank() -> true
            "cat" in category -> "cat" in pack.name.lowercase()
            "groom" in category -> "groom" in pack.name.lowercase() || "bath" in pack.name.lowercase()
            "walk" in category -> "walk" in pack.name.lowercase()
            "train" in category -> "train" in pack.name.lowercase()
            "board" in category -> "board" in pack.name.lowercase()
            else -> true
        }
    }
}

fun relevantAddons(
    addons: List<ServiceAddonOffer>,
    visibleServices: List<CatalogueService>,
): List<ServiceAddonOffer> {
    val serviceIds = visibleServices.map { it.id }.toSet()
    return addons.filter { addon ->
        addon.serviceIds.isEmpty() || addon.serviceIds.any { it in serviceIds }
    }
}

fun categoryIntro(categoryName: String): String {
    val name = categoryName.lowercase()
    return when {
        "dog" in name && "groom" in name ->
            "Choose a bath, haircut, or full groom. Ears, nails, paw butter, and perfume are extras you add while booking."
        "cat" in name && "groom" in name ->
            "Cat grooms cover bath, brush-out, and tidy-up. Add extras during booking if you need them."
        "walk" in name ->
            "Pick a walk length. Payment opens after your booking is confirmed."
        "train" in name ->
            "Training visits focus on manners, obedience, and leash work."
        "board" in name ->
            "Boarding covers feeding, rest, and supervised care."
        "spa" in name || "well" in name ->
            "Spa visits focus on coat comfort, skin care, and a calm finish."
        else ->
            "Pick a service to book. Optional extras are added after you choose the main visit."
    }
}

fun serviceSummary(service: CatalogueService): String {
    val who = service.petTypes.joinToString(" · ") { type ->
        type.lowercase().replaceFirstChar { it.titlecase() }
    }
    return listOfNotNull(
        service.durationMinutes.takeIf { it > 0 }?.let { "$it min" },
        who.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
}
