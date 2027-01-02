package studio.manjupets.customer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.common.AppResult
import studio.manjupets.customer.data.CustomerRepository
import studio.manjupets.customer.data.HomeFeed
import studio.manjupets.model.CustomerBooking
import studio.manjupets.model.PaymentEligibility
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: CustomerRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<LoadState<HomeFeed>>(LoadState.Loading)
    val state: StateFlow<LoadState<HomeFeed>> = _state.asStateFlow()

    private val _duePayments = MutableStateFlow<List<CustomerBooking>>(emptyList())
    val duePayments: StateFlow<List<CustomerBooking>> = _duePayments.asStateFlow()

    private val _activeWalks = MutableStateFlow<List<CustomerBooking>>(emptyList())
    val activeWalks: StateFlow<List<CustomerBooking>> = _activeWalks.asStateFlow()

    private var observeJob: Job? = null

    fun refresh(customerId: String = "") {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            if (_state.value !is LoadState.Ready) {
                _state.value = LoadState.Loading
            }
            if (!repository.firebaseConfigured) {
                _state.value = LoadState.Failed(
                    "Unable to load services right now. Please try again.",
                )
                return@launch
            }
            launch {
                repository.observeHome().collect { result ->
                    applyHome(result)
                }
            }
            if (customerId.isNotBlank()) {
                launch {
                    repository.observeBookings(customerId).collect { result ->
                        applyBookings(result)
                    }
                }
            }
        }
    }

    private fun applyHome(result: AppResult<HomeFeed>) {
        when (result) {
            is AppResult.Failure -> if (_state.value !is LoadState.Ready) {
                _state.value = LoadState.Failed(result.message)
            }
            is AppResult.Success -> {
                val feed = result.value
                val empty = feed.categories.isEmpty() &&
                    feed.featuredServices.isEmpty() &&
                    feed.offers.isEmpty() &&
                    feed.popularPackages.isEmpty() &&
                    feed.testimonials.isEmpty() &&
                    feed.contact == null
                _state.value = if (empty) {
                    LoadState.Empty("Services will appear here once they are published.")
                } else {
                    LoadState.Ready(feed)
                }
            }
        }
    }

    private fun applyBookings(bookings: AppResult<List<CustomerBooking>>) {
        if (bookings is AppResult.Success) {
            _duePayments.value = if (studio.manjupets.model.TestFlags.SKIP_PAYMENTS) {
                emptyList()
            } else {
                bookings.value.filter { PaymentEligibility.canCustomerPayOnline(it) }
            }
            _activeWalks.value = bookings.value.filter {
                it.status == studio.manjupets.model.BookingStatus.IN_PROGRESS
            }
        }
    }
}
