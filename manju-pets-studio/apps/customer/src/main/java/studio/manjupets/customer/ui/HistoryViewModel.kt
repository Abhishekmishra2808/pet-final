package studio.manjupets.customer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.common.AppResult
import studio.manjupets.customer.data.CustomerRepository
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.BusinessContact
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
    private val _contact = MutableStateFlow<BusinessContact?>(null)
    val contact: StateFlow<BusinessContact?> = _contact.asStateFlow()
    private var observeJob: Job? = null

    fun refresh(customerId: String) {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            if (_state.value !is LoadState.Ready) {
                _state.value = LoadState.Loading
            }
            repository.observeBookings(customerId).collect { result ->
                applyBookings(result, allowEmpty = true)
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
            if (_detail.value !is LoadState.Ready) {
                when (val cached = repository.loadBooking(customerId, bookingId, fromCache = true)) {
                    is AppResult.Success -> _detail.value = LoadState.Ready(cached.value)
                    is AppResult.Failure -> Unit
                }
            }
            coroutineScope {
                val bookingDeferred = async { repository.loadBooking(customerId, bookingId) }
                val contactDeferred = async { repository.loadContact() }
                when (val result = bookingDeferred.await()) {
                    is AppResult.Failure -> if (_detail.value !is LoadState.Ready) {
                        _detail.value = LoadState.Failed(result.message)
                    }
                    is AppResult.Success -> _detail.value = LoadState.Ready(result.value)
                }
                when (val contactResult = contactDeferred.await()) {
                    is AppResult.Success -> _contact.value = contactResult.value
                    is AppResult.Failure -> if (_contact.value == null) _contact.value = null
                }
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

    fun submitPaymentReference(customerId: String, bookingId: String, reference: String) {
        viewModelScope.launch {
            when (val result = repository.submitPaymentReference(customerId, bookingId, reference)) {
                is AppResult.Failure -> _message.value = result.message
                is AppResult.Success -> {
                    _message.value = "Payment reference submitted. The studio will confirm it."
                    loadDetail(customerId, bookingId)
                }
            }
        }
    }

    fun groomingHistory(bookings: List<CustomerBooking>): List<CustomerBooking> =
        bookings.filter { it.status == BookingStatus.COMPLETED }

    private fun applyBookings(result: AppResult<List<CustomerBooking>>, allowEmpty: Boolean) {
        when (result) {
            is AppResult.Failure -> if (allowEmpty && _state.value !is LoadState.Ready) {
                _state.value = LoadState.Failed(result.message)
            }
            is AppResult.Success -> {
                if (result.value.isEmpty()) {
                    if (allowEmpty) _state.value = LoadState.Empty("No bookings are saved on this account.")
                } else {
                    _state.value = LoadState.Ready(result.value)
                }
            }
        }
    }
}
