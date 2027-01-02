package studio.manjupets.customer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.common.AppResult
import studio.manjupets.customer.data.CatalogueFeed
import studio.manjupets.customer.data.CustomerRepository
import studio.manjupets.model.BookingDraft
import studio.manjupets.model.BookingDraftValidator
import studio.manjupets.model.BookingQuote
import studio.manjupets.model.CheckoutMethod
import studio.manjupets.model.CustomerBooking
import studio.manjupets.model.PetProfile
import studio.manjupets.model.PetType
import studio.manjupets.model.ServiceAddress
import studio.manjupets.model.ServiceAddonOffer
import java.time.LocalDate
import javax.inject.Inject

data class BookingUi(
    val loading: Boolean = true,
    val error: String? = null,
    val catalogue: CatalogueFeed? = null,
    val pets: List<PetProfile> = emptyList(),
    val addresses: List<ServiceAddress> = emptyList(),
    val petType: PetType? = null,
    val petId: String = "",
    val breed: String = "",
    val serviceId: String = "",
    val packageId: String = "",
    val addonIds: Set<String> = emptySet(),
    val date: String = "",
    val startTime: String = "",
    val addressId: String = "",
    val instructions: String = "",
    val paymentMethod: CheckoutMethod? = null,
    val submitting: Boolean = false,
    val submitError: String? = null,
    val confirmed: CustomerBooking? = null,
)

@HiltViewModel
class BookingViewModel @Inject constructor(
    private val repository: CustomerRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(BookingUi())
    val state: StateFlow<BookingUi> = _state.asStateFlow()

    fun load(customerId: String, preferredServiceId: String) {
        viewModelScope.launch {
            _state.value = BookingUi(loading = true, serviceId = preferredServiceId)
            if (!repository.firebaseConfigured) {
                _state.value = BookingUi(
                    loading = false,
                    error = "Unable to send this booking right now. Please try again.",
                )
                return@launch
            }
            applyBookingLoad(customerId, preferredServiceId, fromCache = true, keepLoadingOnMiss = true)
            applyBookingLoad(customerId, preferredServiceId, fromCache = false, keepLoadingOnMiss = false)
        }
    }

    private suspend fun applyBookingLoad(
        customerId: String,
        preferredServiceId: String,
        fromCache: Boolean,
        keepLoadingOnMiss: Boolean,
    ) {
        val (catalogue, pets, addresses) = coroutineScope {
            val catalogueDeferred = async { repository.loadCatalogue(fromCache) }
            val petsDeferred = async { repository.loadPets(customerId, fromCache) }
            val addressesDeferred = async { repository.loadAddresses(customerId, fromCache) }
            Triple(catalogueDeferred.await(), petsDeferred.await(), addressesDeferred.await())
        }
        val failure = listOf(catalogue, pets, addresses)
            .filterIsInstance<AppResult.Failure>()
            .firstOrNull()
        if (failure != null) {
            if (!keepLoadingOnMiss && _state.value.catalogue == null) {
                _state.value = BookingUi(loading = false, error = failure.message)
            }
            return
        }
        val feed = (catalogue as AppResult.Success).value
        if (feed.services.isEmpty()) {
            if (!keepLoadingOnMiss) {
                _state.value = BookingUi(
                    loading = false,
                    error = "No active services are published, so a booking cannot be submitted.",
                )
            }
            return
        }
        val petList = (pets as AppResult.Success).value
        val addressList = (addresses as AppResult.Success).value
        val preferredPet = petList.singleOrNull()
        val preferredService = feed.services.firstOrNull { it.id == preferredServiceId }
        val current = _state.value
        _state.value = BookingUi(
            loading = false,
            catalogue = feed,
            pets = petList,
            addresses = addressList,
            petType = current.petType ?: preferredPet?.petType,
            petId = current.petId.ifBlank { preferredPet?.id.orEmpty() },
            breed = current.breed.ifBlank { preferredPet?.breed.orEmpty() },
            serviceId = current.serviceId.ifBlank { preferredService?.id.orEmpty() },
            packageId = current.packageId,
            addonIds = current.addonIds,
            date = current.date.ifBlank { LocalDate.now().toString() },
            startTime = current.startTime,
            addressId = current.addressId.ifBlank { addressList.firstOrNull()?.id.orEmpty() },
            instructions = current.instructions,
            paymentMethod = current.paymentMethod,
        )
    }

    fun update(transform: (BookingUi) -> BookingUi) {
        _state.value = transform(_state.value).copy(submitError = null, confirmed = null)
    }

    fun quoteLabel(): String? {
        val draft = draftOrNull() ?: return null
        val service = draft.service ?: return null
        val currency = BookingQuote.currencyCode(service, draft.selectedPackage, draft.addons)
        if (currency.isBlank()) return null
        return formatMinorUnits(BookingQuote.totalMinorUnits(service, draft.selectedPackage, draft.addons), currency)
    }

    fun submit(customerId: String) {
        val draft = draftOrNull()
        val error = if (draft == null) "Complete the booking details." else BookingDraftValidator.error(draft)
        if (error != null) {
            _state.value = _state.value.copy(submitError = error)
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(submitting = true, submitError = null)
            when (val result = repository.submitBooking(customerId, draft!!)) {
                is AppResult.Failure -> _state.value = _state.value.copy(
                    submitting = false,
                    submitError = result.message,
                    confirmed = null,
                )
                is AppResult.Success -> _state.value = _state.value.copy(
                    submitting = false,
                    confirmed = result.value,
                )
            }
        }
    }

    private fun draftOrNull(): BookingDraft? {
        val current = _state.value
        val catalogue = current.catalogue ?: return null
        val pet = current.pets.firstOrNull { it.id == current.petId }
        val service = catalogue.services.firstOrNull { it.id == current.serviceId }
        val pack = catalogue.packages.firstOrNull { it.id == current.packageId }
        val addons: List<ServiceAddonOffer> = catalogue.addons.filter { it.id in current.addonIds }
        val address = current.addresses.firstOrNull { it.id == current.addressId }
        return BookingDraft(
            petType = current.petType,
            pet = pet,
            breed = current.breed.ifBlank { pet?.breed.orEmpty() },
            service = service,
            selectedPackage = pack,
            addons = addons,
            scheduledDate = current.date,
            scheduledStart = current.startTime,
            address = address,
            specialInstructions = current.instructions,
            paymentMethod = current.paymentMethod,
        )
    }
}
