package studio.manjupets.customer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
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

    fun refresh(customerId: String = "") {
        viewModelScope.launch {
            if (_state.value !is LoadState.Ready) {
                _state.value = LoadState.Loading
            }
            if (!repository.firebaseConfigured) {
                _state.value = LoadState.Failed(
                    "Unable to load services right now. Please try again.",
                )
                return@launch
            }
            when (val result = repository.loadHome()) {
                is AppResult.Failure -> _state.value = LoadState.Failed(result.message)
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
            if (customerId.isNotBlank()) {
                _duePayments.value = when (val bookings = repository.loadBookings(customerId)) {
                    is AppResult.Success -> bookings.value.filter { PaymentEligibility.canCustomerPayOnline(it) }
                    is AppResult.Failure -> emptyList()
                }
            }
        }
    }
}
