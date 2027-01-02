package studio.manjupets.customer.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import com.google.firebase.firestore.ListenerRegistration
import studio.manjupets.common.AppResult
import studio.manjupets.firebase.FirebaseStatus
import studio.manjupets.firebase.readSnapshot
import studio.manjupets.model.AvailabilitySlot
import studio.manjupets.model.BookingDraft
import studio.manjupets.model.BookingDraftValidator
import studio.manjupets.model.BookingQuote
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.BusinessContact
import studio.manjupets.model.CatalogueService
import studio.manjupets.model.CustomerBooking
import studio.manjupets.model.PetProfile
import studio.manjupets.model.PetType
import studio.manjupets.model.PublishedReview
import studio.manjupets.model.ServiceAddress
import studio.manjupets.model.ServiceAddonOffer
import studio.manjupets.model.ServiceCategory
import studio.manjupets.model.ServicePackageOffer
import studio.manjupets.model.StudioOffer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirestoreCustomerRepository @Inject constructor(
    private val firebaseStatus: FirebaseStatus,
) : CustomerRepository {
    override val firebaseConfigured: Boolean
        get() = firebaseStatus.isConfigured()

    override suspend fun loadHome(fromCache: Boolean): AppResult<HomeFeed> = guarded {
        coroutineScope {
            val catalogueDeferred = async { loadCatalogueOrThrow(fromCache) }
            val offersDeferred = async {
                db().collection("offers").whereEqualTo("active", true).readSnapshot(fromCache)
                    .documents.mapNotNull { it.toOffer() }
            }
            val reviewsDeferred = async {
                db().collection("reviews").whereEqualTo("published", true).readSnapshot(fromCache)
                    .documents.mapNotNull { it.toReview() }
            }
            val contactDeferred = async {
                db().collection("business_profile").document("studio").readSnapshot(fromCache)
            }
            val catalogue = catalogueDeferred.await()
            val contactSnap = contactDeferred.await()
            HomeFeed(
                categories = catalogue.categories,
                featuredServices = catalogue.services.filter { it.featured },
                offers = offersDeferred.await(),
                popularPackages = catalogue.packages.filter { it.popular },
                testimonials = reviewsDeferred.await(),
                contact = if (contactSnap.exists()) contactSnap.toContact() else null,
            )
        }
    }

    override suspend fun loadCatalogue(fromCache: Boolean): AppResult<CatalogueFeed> = guarded {
        loadCatalogueOrThrow(fromCache)
    }

    override fun observeHome(): Flow<AppResult<HomeFeed>> {
        if (!firebaseConfigured) {
            return flowOf(AppResult.Failure("Unable to load studio data right now. Please try again."))
        }
        return callbackFlow {
            val latest = HomeWatch()
            fun publish() {
                latest.toFeed()?.let { trySend(AppResult.Success(it)) }
            }
            val listeners = mutableListOf<ListenerRegistration>()
            fun listen(query: com.google.firebase.firestore.Query, onSnap: (com.google.firebase.firestore.QuerySnapshot) -> Unit) {
                listeners += query.addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(AppResult.Failure(error.message ?: "Unable to load studio data right now. Please try again."))
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        onSnap(snapshot)
                        publish()
                    }
                }
            }
            listen(db().collection("service_categories").whereEqualTo("active", true)) { snap ->
                latest.categories = snap.documents.mapNotNull { it.toCategory() }.sortedBy { it.sortOrder }
            }
            listen(db().collection("services").whereEqualTo("active", true)) { snap ->
                latest.services = snap.documents.mapNotNull { it.toService() }.sortedBy { it.name.lowercase() }
            }
            listen(db().collection("service_packages").whereEqualTo("active", true)) { snap ->
                latest.packages = snap.documents.mapNotNull { it.toPackage() }.sortedBy { it.name.lowercase() }
            }
            listen(db().collection("offers").whereEqualTo("active", true)) { snap ->
                latest.offers = snap.documents.mapNotNull { it.toOffer() }
            }
            listen(db().collection("reviews").whereEqualTo("published", true)) { snap ->
                latest.reviews = snap.documents.mapNotNull { it.toReview() }
            }
            listeners += db().collection("business_profile").document("studio").addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(AppResult.Failure(error.message ?: "Unable to load studio data right now. Please try again."))
                    return@addSnapshotListener
                }
                latest.contactReady = true
                latest.contact = if (snapshot != null && snapshot.exists()) snapshot.toContact() else null
                publish()
            }
            awaitClose { listeners.forEach { it.remove() } }
        }
    }

    override fun observeCatalogue(): Flow<AppResult<CatalogueFeed>> {
        if (!firebaseConfigured) {
            return flowOf(AppResult.Failure("Unable to load studio data right now. Please try again."))
        }
        return callbackFlow {
            val latest = CatalogueWatch()
            fun publish() {
                latest.toFeed()?.let { trySend(AppResult.Success(it)) }
            }
            val listeners = mutableListOf<ListenerRegistration>()
            fun listen(query: com.google.firebase.firestore.Query, onSnap: (com.google.firebase.firestore.QuerySnapshot) -> Unit) {
                listeners += query.addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(AppResult.Failure(error.message ?: "Unable to load studio data right now. Please try again."))
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        onSnap(snapshot)
                        publish()
                    }
                }
            }
            listen(db().collection("service_categories").whereEqualTo("active", true)) { snap ->
                latest.categories = snap.documents.mapNotNull { it.toCategory() }.sortedBy { it.sortOrder }
            }
            listen(db().collection("services").whereEqualTo("active", true)) { snap ->
                latest.services = snap.documents.mapNotNull { it.toService() }.sortedBy { it.name.lowercase() }
            }
            listen(db().collection("service_packages").whereEqualTo("active", true)) { snap ->
                latest.packages = snap.documents.mapNotNull { it.toPackage() }.sortedBy { it.name.lowercase() }
            }
            listen(db().collection("service_addons").whereEqualTo("active", true)) { snap ->
                latest.addons = snap.documents.mapNotNull { it.toAddon() }.sortedBy { it.name.lowercase() }
            }
            awaitClose { listeners.forEach { it.remove() } }
        }
    }

    override suspend fun loadPets(customerId: String, fromCache: Boolean): AppResult<List<PetProfile>> = guarded {
        requireCustomer(customerId)
        db().collection("pets").whereEqualTo("customerId", customerId).readSnapshot(fromCache)
            .documents.mapNotNull { it.toPet() }
            .sortedBy { it.name.lowercase() }
    }

    override suspend fun savePet(pet: PetProfile): AppResult<String> = guarded {
        requireCustomer(pet.customerId)
        if (pet.name.isBlank() || pet.breed.isBlank() || pet.ageYears < 0) {
            error("Enter the pet name, breed, and age.")
        }
        val data = mapOf(
            "customerId" to pet.customerId,
            "name" to pet.name.trim(),
            "petType" to pet.petType.name,
            "breed" to pet.breed.trim(),
            "ageYears" to pet.ageYears,
            "vaccinationNotes" to pet.vaccinationNotes.trim(),
            "updatedAt" to Timestamp.now(),
        )
        if (pet.id.isBlank()) {
            db().collection("pets").add(data + ("createdAt" to Timestamp.now())).await().id
        } else {
            val existing = db().collection("pets").document(pet.id).get().await()
            if (!existing.exists() || existing.getString("customerId") != pet.customerId) {
                error("That pet is not on this account.")
            }
            db().collection("pets").document(pet.id).set(data).await()
            pet.id
        }
    }

    override suspend fun deletePet(petId: String): AppResult<Unit> = guarded {
        val uid = currentUid()
        val existing = db().collection("pets").document(petId).get().await()
        if (!existing.exists() || existing.getString("customerId") != uid) {
            error("That pet is not on this account.")
        }
        db().collection("pets").document(petId).delete().await()
    }

    override suspend fun loadAddresses(customerId: String, fromCache: Boolean): AppResult<List<ServiceAddress>> = guarded {
        requireCustomer(customerId)
        db().collection("addresses").whereEqualTo("customerId", customerId).readSnapshot(fromCache)
            .documents.mapNotNull { it.toAddress() }
            .sortedBy { it.label.lowercase() }
    }

    override suspend fun saveAddress(address: ServiceAddress): AppResult<String> = guarded {
        requireCustomer(address.customerId)
        if (address.line1.isBlank() || address.city.isBlank() || address.pincode.isBlank()) {
            error("Enter the address line, city, and pincode.")
        }
        val data = mapOf(
            "customerId" to address.customerId,
            "label" to address.label.trim().ifBlank { "Home" },
            "line1" to address.line1.trim(),
            "line2" to address.line2.trim(),
            "city" to address.city.trim(),
            "pincode" to address.pincode.trim(),
            "notes" to address.notes.trim(),
            "updatedAt" to Timestamp.now(),
        )
        if (address.id.isBlank()) {
            db().collection("addresses").add(data + ("createdAt" to Timestamp.now())).await().id
        } else {
            val existing = db().collection("addresses").document(address.id).get().await()
            if (!existing.exists() || existing.getString("customerId") != address.customerId) {
                error("That address is not on this account.")
            }
            db().collection("addresses").document(address.id).set(data).await()
            address.id
        }
    }

    override suspend fun deleteAddress(addressId: String): AppResult<Unit> = guarded {
        val uid = currentUid()
        val existing = db().collection("addresses").document(addressId).get().await()
        if (!existing.exists() || existing.getString("customerId") != uid) {
            error("That address is not on this account.")
        }
        db().collection("addresses").document(addressId).delete().await()
    }

    override suspend fun loadSlots(fromCache: Boolean): AppResult<List<AvailabilitySlot>> = guarded {
        db().collection("availability_slots").whereEqualTo("active", true).readSnapshot(fromCache)
            .documents.mapNotNull { it.toSlot() }
            .sortedWith(compareBy({ it.date }, { it.startTime }))
    }

    override suspend fun submitBooking(customerId: String, draft: BookingDraft): AppResult<CustomerBooking> = guarded {
        requireCustomer(customerId)
        BookingDraftValidator.error(draft)?.let { error(it) }
        val serviceId = draft.service!!.id
        val (service, pack, addons, pet, address) = coroutineScope {
            val serviceDeferred = async {
                db().collection("services").document(serviceId).get().await().toService()
                    ?: error("The selected service is no longer in the catalogue.")
            }
            val packDeferred = async {
                draft.selectedPackage?.id?.let { id ->
                    db().collection("service_packages").document(id).get().await().toPackage()
                        ?: error("The selected package is no longer in the catalogue.")
                }
            }
            val addonsDeferred = async {
                draft.addons.map { addon ->
                    async {
                        db().collection("service_addons").document(addon.id).get().await().toAddon()
                            ?: error("An add-on is no longer in the catalogue.")
                    }
                }.map { it.await() }
            }
            val petDeferred = async {
                db().collection("pets").document(draft.pet!!.id).get().await().toPet()
                    ?: error("The selected pet is no longer saved.")
            }
            val addressDeferred = async {
                db().collection("addresses").document(draft.address!!.id).get().await().toAddress()
                    ?: error("The selected address is no longer saved.")
            }
            SubmitLookups(
                service = serviceDeferred.await(),
                pack = packDeferred.await(),
                addons = addonsDeferred.await(),
                pet = petDeferred.await(),
                address = addressDeferred.await(),
            )
        }
        if (pet.customerId != customerId || address.customerId != customerId) {
            error("Booking can use only this account's pet and address.")
        }
        val fresh = draft.copy(
            pet = pet,
            breed = draft.breed,
            service = service,
            selectedPackage = pack,
            addons = addons,
            scheduledDate = draft.scheduledDate,
            scheduledStart = draft.scheduledStart,
            address = address,
        )
        BookingDraftValidator.error(fresh)?.let { error(it) }
        val scheduledDate = runCatching { java.time.LocalDate.parse(fresh.scheduledDate) }.getOrNull()
            ?: error("Select a valid date.")
        if (scheduledDate.isBefore(java.time.LocalDate.now())) {
            error("Select today or a later date.")
        }
        val amount = BookingQuote.totalMinorUnits(service, pack, addons)
        val currency = BookingQuote.currencyCode(service, pack, addons)
        val bookingRef = db().collection("bookings").document()
        val payload = mapOf(
            "customerId" to customerId,
            "petId" to pet.id,
            "petName" to pet.name,
            "petType" to pet.petType.name,
            "breed" to fresh.breed.trim(),
            "serviceId" to service.id,
            "serviceName" to service.name,
            "packageId" to (pack?.id ?: ""),
            "packageName" to (pack?.name ?: ""),
            "addonIds" to addons.map { it.id },
            "addonNames" to addons.map { it.name },
            "slotId" to "",
            "scheduledDate" to fresh.scheduledDate,
            "scheduledStart" to fresh.scheduledStart,
            "addressId" to address.id,
            "addressSummary" to address.summary(),
            "specialInstructions" to fresh.specialInstructions.trim(),
            "referencePhotoNote" to "Photo upload is unavailable on the free plan.",
            "status" to BookingStatus.REQUESTED.name,
            "amountMinorUnits" to amount,
            "currencyCode" to currency,
            "paymentMethod" to (fresh.paymentMethod?.name ?: error("Select UPI, card, or cash.")),
            "paymentStatus" to "UNPAID",
            "paymentReference" to "",
            "createdAt" to Timestamp.now(),
            "updatedAt" to Timestamp.now(),
        )
        bookingRef.set(payload).await()
        runCatching {
            db().collection("admin_inbox").add(
                mapOf(
                    "type" to "BOOKING_REQUESTED",
                    "bookingId" to bookingRef.id,
                    "customerId" to customerId,
                    "serviceName" to service.name,
                    "scheduledDate" to fresh.scheduledDate,
                    "scheduledStart" to fresh.scheduledStart,
                    "amountMinorUnits" to amount,
                    "createdAt" to Timestamp.now(),
                    "read" to false,
                ),
            ).await()
        }
        runCatching {
            db().collection("booking_status_history").add(
                mapOf(
                    "bookingId" to bookingRef.id,
                    "customerId" to customerId,
                    "staffId" to "",
                    "previousStatus" to "",
                    "newStatus" to BookingStatus.REQUESTED.name,
                    "changedBy" to customerId,
                    "reason" to "Customer submitted the booking.",
                    "createdAt" to Timestamp.now(),
                ),
            ).await()
        }
        bookingRef.get().await().toBooking() ?: error("The booking was written but could not be read back.")
    }

    override suspend fun loadBookings(customerId: String, fromCache: Boolean): AppResult<List<CustomerBooking>> = guarded {
        requireCustomer(customerId)
        db().collection("bookings").whereEqualTo("customerId", customerId).readSnapshot(fromCache)
            .documents.mapNotNull { it.toBooking() }
            .sortedWith(compareByDescending<CustomerBooking> { it.scheduledDate }.thenByDescending { it.scheduledStart })
    }

    override fun observeBookings(customerId: String): Flow<AppResult<List<CustomerBooking>>> {
        if (!firebaseConfigured) {
            return flowOf(AppResult.Failure("Unable to load studio data right now. Please try again."))
        }
        return callbackFlow {
            if (currentUid() != customerId) {
                trySend(AppResult.Failure("This account can load only its own customer data."))
                close()
                return@callbackFlow
            }
            val registration = db().collection("bookings")
                .whereEqualTo("customerId", customerId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(AppResult.Failure(error.message ?: "Unable to load bookings right now."))
                        return@addSnapshotListener
                    }
                    val bookings = snapshot?.documents.orEmpty().mapNotNull { it.toBooking() }
                        .sortedWith(compareByDescending<CustomerBooking> { it.scheduledDate }.thenByDescending { it.scheduledStart })
                    trySend(AppResult.Success(bookings))
                }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun loadBooking(customerId: String, bookingId: String, fromCache: Boolean): AppResult<CustomerBooking> = guarded {
        requireCustomer(customerId)
        val booking = db().collection("bookings").document(bookingId).readSnapshot(fromCache).toBooking()
            ?: error("That booking was not found.")
        if (booking.customerId != customerId) error("That booking is not on this account.")
        booking
    }

    override suspend fun cancelRequestedBooking(customerId: String, bookingId: String): AppResult<Unit> = guarded {
        requireCustomer(customerId)
        val booking = db().collection("bookings").document(bookingId).get().await().toBooking()
            ?: error("That booking was not found.")
        if (booking.customerId != customerId) error("That booking is not on this account.")
        if (booking.status != BookingStatus.REQUESTED) error("Only a requested booking can be cancelled here.")
        db().collection("bookings").document(bookingId).update(
            mapOf(
                "status" to BookingStatus.CANCELLED.name,
                "updatedAt" to Timestamp.now(),
            ),
        ).await()
        runCatching {
            db().collection("booking_status_history").add(
                mapOf(
                    "bookingId" to bookingId,
                    "customerId" to customerId,
                    "staffId" to "",
                    "previousStatus" to BookingStatus.REQUESTED.name,
                    "newStatus" to BookingStatus.CANCELLED.name,
                    "changedBy" to customerId,
                    "reason" to "Customer cancelled a requested booking.",
                    "createdAt" to Timestamp.now(),
                ),
            ).await()
        }
    }

    override suspend fun loadContact(fromCache: Boolean): AppResult<BusinessContact?> = guarded {
        val contactSnap = db().collection("business_profile").document("studio").readSnapshot(fromCache)
        if (contactSnap.exists()) contactSnap.toContact() else null
    }

    override suspend fun submitPaymentReference(
        customerId: String,
        bookingId: String,
        reference: String,
    ): AppResult<Unit> = guarded {
        requireCustomer(customerId)
        val trimmed = reference.trim()
        if (trimmed.length < 4) error("Enter the UPI reference or transaction ID.")
        val booking = db().collection("bookings").document(bookingId).get().await().toBooking()
            ?: error("That booking was not found.")
        if (booking.customerId != customerId) error("That booking is not on this account.")
        if (!studio.manjupets.model.PaymentEligibility.canCustomerSettle(booking)) {
            error("Payment opens after your booking is confirmed.")
        }
        db().collection("bookings").document(bookingId).update(
            mapOf(
                "paymentStatus" to "SUBMITTED",
                "paymentReference" to trimmed,
                "updatedAt" to Timestamp.now(),
            ),
        ).await()
    }

    private suspend fun loadCatalogueOrThrow(fromCache: Boolean = false): CatalogueFeed = coroutineScope {
        val categoriesDeferred = async {
            db().collection("service_categories").whereEqualTo("active", true).readSnapshot(fromCache)
                .documents.mapNotNull { it.toCategory() }
                .sortedBy { it.sortOrder }
        }
        val servicesDeferred = async {
            db().collection("services").whereEqualTo("active", true).readSnapshot(fromCache)
                .documents.mapNotNull { it.toService() }
                .sortedBy { it.name.lowercase() }
        }
        val packagesDeferred = async {
            db().collection("service_packages").whereEqualTo("active", true).readSnapshot(fromCache)
                .documents.mapNotNull { it.toPackage() }
                .sortedBy { it.name.lowercase() }
        }
        val addonsDeferred = async {
            db().collection("service_addons").whereEqualTo("active", true).readSnapshot(fromCache)
                .documents.mapNotNull { it.toAddon() }
                .sortedBy { it.name.lowercase() }
        }
        CatalogueFeed(
            categories = categoriesDeferred.await(),
            services = servicesDeferred.await(),
            packages = packagesDeferred.await(),
            addons = addonsDeferred.await(),
        )
    }

    private suspend fun <T> guarded(block: suspend () -> T): AppResult<T> {
        if (!firebaseConfigured) {
            return AppResult.Failure(
                "Unable to load studio data right now. Please try again.",
            )
        }
        return try {
            AppResult.Success(block())
        } catch (error: Exception) {
            AppResult.Failure(error.message ?: "The request failed.", error)
        }
    }

    private fun db(): FirebaseFirestore = FirebaseFirestore.getInstance()

    private fun currentUid(): String =
        FirebaseAuth.getInstance().currentUser?.uid ?: error("Sign in is required.")

    private fun requireCustomer(customerId: String) {
        if (currentUid() != customerId) error("This account can load only its own customer data.")
    }

    private fun DocumentSnapshot.toCategory(): ServiceCategory? {
        val name = getString("name")?.trim().orEmpty()
        if (!exists() || name.isEmpty()) return null
        return ServiceCategory(id, name, (getLong("sortOrder") ?: 0L).toInt(), getBoolean("active") == true)
    }

    private fun DocumentSnapshot.toService(): CatalogueService? {
        val name = getString("name")?.trim().orEmpty()
        val price = number("priceMinorUnits") ?: return null
        val currency = getString("currencyCode")?.trim().orEmpty()
        if (!exists() || name.isEmpty() || currency.isEmpty() || getBoolean("active") != true) return null
        return CatalogueService(
            id = id,
            categoryId = getString("categoryId").orEmpty(),
            name = name,
            description = getString("description").orEmpty(),
            petTypes = stringList("petTypes"),
            durationMinutes = (getLong("durationMinutes") ?: 0L).toInt(),
            priceMinorUnits = price,
            currencyCode = currency,
            active = true,
            featured = getBoolean("featured") == true,
        )
    }

    private fun DocumentSnapshot.toPackage(): ServicePackageOffer? {
        val name = getString("name")?.trim().orEmpty()
        val price = number("priceMinorUnits") ?: return null
        val currency = getString("currencyCode")?.trim().orEmpty()
        if (!exists() || name.isEmpty() || currency.isEmpty() || getBoolean("active") != true) return null
        return ServicePackageOffer(
            id = id,
            name = name,
            description = getString("description").orEmpty(),
            serviceIds = stringList("serviceIds"),
            priceMinorUnits = price,
            currencyCode = currency,
            active = true,
            popular = getBoolean("popular") == true,
        )
    }

    private fun DocumentSnapshot.toAddon(): ServiceAddonOffer? {
        val name = getString("name")?.trim().orEmpty()
        val price = number("priceMinorUnits") ?: return null
        val currency = getString("currencyCode")?.trim().orEmpty()
        if (!exists() || name.isEmpty() || currency.isEmpty() || getBoolean("active") != true) return null
        return ServiceAddonOffer(
            id = id,
            name = name,
            serviceIds = stringList("serviceIds"),
            priceMinorUnits = price,
            currencyCode = currency,
            active = true,
        )
    }

    private fun DocumentSnapshot.toPet(): PetProfile? {
        if (!exists()) return null
        val type = runCatching { PetType.valueOf(getString("petType").orEmpty()) }.getOrNull() ?: return null
        val name = getString("name")?.trim().orEmpty()
        if (name.isEmpty()) return null
        return PetProfile(
            id = id,
            customerId = getString("customerId").orEmpty(),
            name = name,
            petType = type,
            breed = getString("breed").orEmpty(),
            ageYears = (getLong("ageYears") ?: 0L).toInt(),
            vaccinationNotes = getString("vaccinationNotes").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toAddress(): ServiceAddress? {
        if (!exists()) return null
        val line1 = getString("line1")?.trim().orEmpty()
        if (line1.isEmpty()) return null
        return ServiceAddress(
            id = id,
            customerId = getString("customerId").orEmpty(),
            label = getString("label").orEmpty(),
            line1 = line1,
            line2 = getString("line2").orEmpty(),
            city = getString("city").orEmpty(),
            pincode = getString("pincode").orEmpty(),
            notes = getString("notes").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toSlot(): AvailabilitySlot? {
        if (!exists() || getBoolean("active") != true) return null
        val date = getString("date")?.trim().orEmpty()
        val start = getString("startTime")?.trim().orEmpty()
        if (date.isEmpty() || start.isEmpty()) return null
        return AvailabilitySlot(
            id = id,
            date = date,
            startTime = start,
            endTime = getString("endTime").orEmpty(),
            serviceId = getString("serviceId").orEmpty(),
            active = true,
        )
    }

    private fun DocumentSnapshot.toOffer(): StudioOffer? {
        val title = getString("title")?.trim().orEmpty()
        if (!exists() || title.isEmpty() || getBoolean("active") != true) return null
        return StudioOffer(id, title, getString("description").orEmpty(), true)
    }

    private fun DocumentSnapshot.toReview(): PublishedReview? {
        val comment = getString("comment")?.trim().orEmpty()
        if (!exists() || comment.isEmpty() || getBoolean("published") != true) return null
        return PublishedReview(
            id = id,
            customerName = getString("customerName").orEmpty().ifBlank { "Customer" },
            comment = comment,
            rating = (getLong("rating") ?: 0L).toInt(),
            published = true,
        )
    }

    private fun DocumentSnapshot.toContact(): BusinessContact? {
        if (!exists()) return null
        return BusinessContact(
            studioName = getString("studioName").orEmpty(),
            phone = getString("phone").orEmpty(),
            email = getString("email").orEmpty(),
            address = getString("address").orEmpty(),
            supportNote = getString("supportNote").orEmpty(),
            upiId = getString("upiId").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toBooking(): CustomerBooking? {
        if (!exists()) return null
        val status = runCatching { BookingStatus.valueOf(getString("status").orEmpty()) }.getOrNull() ?: return null
        val amount = number("amountMinorUnits") ?: return null
        return CustomerBooking(
            id = id,
            customerId = getString("customerId").orEmpty(),
            petId = getString("petId").orEmpty(),
            petName = getString("petName").orEmpty(),
            petType = getString("petType").orEmpty(),
            breed = getString("breed").orEmpty(),
            serviceId = getString("serviceId").orEmpty(),
            serviceName = getString("serviceName").orEmpty(),
            packageId = getString("packageId").orEmpty(),
            packageName = getString("packageName").orEmpty(),
            addonIds = stringList("addonIds"),
            addonNames = stringList("addonNames"),
            slotId = getString("slotId").orEmpty(),
            scheduledDate = getString("scheduledDate").orEmpty(),
            scheduledStart = getString("scheduledStart").orEmpty(),
            addressId = getString("addressId").orEmpty(),
            addressSummary = getString("addressSummary").orEmpty(),
            specialInstructions = getString("specialInstructions").orEmpty(),
            status = status,
            amountMinorUnits = amount,
            currencyCode = getString("currencyCode").orEmpty(),
            assignedStaffId = getString("assignedStaffId").orEmpty(),
            assignedStaffName = getString("assignedStaffName").orEmpty(),
            paymentMethod = getString("paymentMethod").orEmpty(),
            paymentStatus = getString("paymentStatus").orEmpty().ifBlank { "UNPAID" },
            paymentReference = getString("paymentReference").orEmpty(),
        )
    }

    private fun DocumentSnapshot.number(field: String): Long? {
        val value = get(field) ?: return null
        return when (value) {
            is Long -> value
            is Int -> value.toLong()
            is Double -> value.toLong()
            else -> null
        }
    }

    private fun DocumentSnapshot.stringList(field: String): List<String> {
        val raw = get(field) as? List<*> ?: return emptyList()
        return raw.mapNotNull { it as? String }
    }

    private class HomeWatch {
        var categories: List<ServiceCategory>? = null
        var services: List<CatalogueService>? = null
        var packages: List<ServicePackageOffer>? = null
        var offers: List<StudioOffer>? = null
        var reviews: List<PublishedReview>? = null
        var contact: BusinessContact? = null
        var contactReady: Boolean = false

        fun toFeed(): HomeFeed? {
            val categories = categories ?: return null
            val services = services ?: return null
            val packages = packages ?: return null
            val offers = offers ?: return null
            val reviews = reviews ?: return null
            if (!contactReady) return null
            return HomeFeed(
                categories = categories,
                featuredServices = services.filter { it.featured },
                offers = offers,
                popularPackages = packages.filter { it.popular },
                testimonials = reviews,
                contact = contact,
            )
        }
    }

    private class CatalogueWatch {
        var categories: List<ServiceCategory>? = null
        var services: List<CatalogueService>? = null
        var packages: List<ServicePackageOffer>? = null
        var addons: List<ServiceAddonOffer>? = null

        fun toFeed(): CatalogueFeed? {
            return CatalogueFeed(
                categories = categories ?: return null,
                services = services ?: return null,
                packages = packages ?: return null,
                addons = addons ?: return null,
            )
        }
    }

    private data class SubmitLookups(
        val service: CatalogueService,
        val pack: ServicePackageOffer?,
        val addons: List<ServiceAddonOffer>,
        val pet: PetProfile,
        val address: ServiceAddress,
    )
}
