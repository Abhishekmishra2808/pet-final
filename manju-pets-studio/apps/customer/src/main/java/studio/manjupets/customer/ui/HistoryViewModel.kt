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
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.CustomerBooking
import javax.inject.Inject

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val repository: CustomerRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<LoadState<List<CustomerBooking>>>(LoadState.Loading)
    val state: StateFlow<LoadState<List<CustomerBooking>>> = _state.asStateFlow()
    private val _detail = MutableStateFlow<LoadState<CustomerBooking>>(LoadState.Loading)
    val detail: StateFlow<LoadState<CustomerBooking>> = _detail.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun refresh(customerId: String) {
        viewModelScope.launch {
            if (_state.value !is LoadState.Ready) {
                _state.value = LoadState.Loading
            }
            when (val result = repository.loadBookings(customerId)) {
                is AppResult.Failure -> _state.value = LoadState.Failed(result.message)
                is AppResult.Success -> {
                    _state.value = if (result.value.isEmpty()) {
                        LoadState.Empty("No bookings are saved on this account.")
                    } else {
                        LoadState.Ready(result.value)
                    }
                }
            }
        }
    }

    fun loadDetail(customerId: String, bookingId: String) {
        viewModelScope.launch {
            val current = _detail.value
            if (current !is LoadState.Ready || current.value.id != bookingId) {
                _detail.value = LoadState.Loading
            }
            _message.value = null
            when (val result = repository.loadBooking(customerId, bookingId)) {
                is AppResult.Failure -> _detail.value = LoadState.Failed(result.message)
                is AppResult.Success -> _detail.value = LoadState.Ready(result.value)
            }
        }
    }

    fun cancel(customerId: String, bookingId: String) {
        viewModelScope.launch {
            when (val result = repository.cancelRequestedBooking(customerId, bookingId)) {
                is AppResult.Failure -> _message.value = result.message
                is AppResult.Success -> loadDetail(customerId, bookingId)
            }
        }
    }

    fun groomingHistory(bookings: List<CustomerBooking>): List<CustomerBooking> =
        bookings.filter { it.status == BookingStatus.COMPLETED }
}
