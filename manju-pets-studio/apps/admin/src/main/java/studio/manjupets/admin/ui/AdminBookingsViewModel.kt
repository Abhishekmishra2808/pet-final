package studio.manjupets.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.admin.data.AdminRepository
import studio.manjupets.admin.data.BookingDetailSnapshot
import studio.manjupets.common.AppResult
import studio.manjupets.firebase.WalkTrackingRepository
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.CustomerBooking
import studio.manjupets.model.WalkSession
import javax.inject.Inject

enum class BookingFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    ACTIVE("Active"),
    COMPLETED("Completed"),
    CLOSED("Closed"),
}

@HiltViewModel
class AdminBookingsViewModel @Inject constructor(
    private val repository: AdminRepository,
    private val walkTrackingRepository: WalkTrackingRepository,
) : ViewModel() {
    private val _bookings = MutableStateFlow<AdminLoadState<List<CustomerBooking>>>(AdminLoadState.Loading)
    val bookings: StateFlow<AdminLoadState<List<CustomerBooking>>> = _bookings.asStateFlow()

    private val _detail = MutableStateFlow<AdminLoadState<BookingDetailSnapshot>>(AdminLoadState.Loading)
    val detail: StateFlow<AdminLoadState<BookingDetailSnapshot>> = _detail.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    init {
        refreshBookings()
    }

    fun clearNotice() {
        _notice.value = null
    }

    fun refreshBookings() {
        viewModelScope.launch {
            if (_bookings.value !is AdminLoadState.Ready) {
                _bookings.value = AdminLoadState.Loading
                applyBookings(repository.loadBookings(fromCache = true), allowEmpty = false)
            }
            applyBookings(repository.loadBookings(), allowEmpty = true)
        }
    }

    fun loadDetail(bookingId: String) {
        viewModelScope.launch {
            val current = _detail.value
            if (current !is AdminLoadState.Ready || current.value.booking.id != bookingId) {
                _detail.value = AdminLoadState.Loading
                when (val cached = repository.loadBookingDetail(bookingId, fromCache = true)) {
                    is AppResult.Success -> _detail.value = AdminLoadState.Ready(cached.value)
                    is AppResult.Failure -> Unit
                }
            }
            when (val res = repository.loadBookingDetail(bookingId)) {
                is AppResult.Success -> _detail.value = AdminLoadState.Ready(res.value)
                is AppResult.Failure -> if (_detail.value !is AdminLoadState.Ready) {
                    _detail.value = AdminLoadState.Failed(res.message)
                }
            }
        }
    }

    fun observeWalk(bookingId: String): Flow<WalkSession?> =
        walkTrackingRepository.observeWalkSession(bookingId)

    fun transitionStatus(bookingId: String, newStatus: BookingStatus, reason: String) {
        runAction(bookingId, "Status updated to ${newStatus.name}.") {
            repository.transitionBookingStatus(bookingId, newStatus, reason)
        }
    }

    fun reviewRequest(bookingId: String, accept: Boolean, reason: String, paymentMethod: String) {
        val online = paymentMethod == "UPI" || paymentMethod == "CARD"
        val success = when {
            !accept -> "Request rejected."
            online && !studio.manjupets.model.TestFlags.SKIP_PAYMENTS -> "Request accepted. Payment is now available in the customer app."
            online -> "Request accepted. Payment is skipped for testing."
            else -> "Cash booking confirmed."
        }
        runAction(bookingId, success) {
            repository.reviewBookingRequest(bookingId, accept, reason)
        }
    }

    fun assignStaff(bookingId: String, staffId: String, notes: String) {
        runAction(bookingId, "Walker assigned.") {
            repository.assignStaffToBooking(bookingId, staffId, notes)
        }
    }

    fun requestCharge(bookingId: String) {
        runAction(bookingId, "Payment requested. The customer can now pay by the selected method.") {
            repository.requestCharge(bookingId)
        }
    }

    fun markPaymentReceived(bookingId: String, reference: String) {
        runAction(bookingId, "Payment marked as received.") {
            repository.markPaymentReceived(bookingId, reference)
        }
    }

    fun reschedule(bookingId: String, slotId: String, reason: String) {
        runAction(bookingId, "Booking rescheduled.") {
            repository.rescheduleBooking(bookingId, slotId, reason)
        }
    }

    private fun runAction(bookingId: String, successMessage: String, block: suspend () -> AppResult<Unit>) {
        viewModelScope.launch {
            _busy.value = true
            when (val res = block()) {
                is AppResult.Success -> {
                    _notice.value = successMessage
                    loadDetail(bookingId)
                    refreshBookings()
                }
                is AppResult.Failure -> _notice.value = res.message
            }
            _busy.value = false
        }
    }

    companion object {
        fun filterBookings(items: List<CustomerBooking>, filter: BookingFilter): List<CustomerBooking> = when (filter) {
            BookingFilter.ALL -> items
            BookingFilter.PENDING -> items.filter {
                it.status == BookingStatus.REQUESTED || it.status == BookingStatus.UNDER_REVIEW
            }
            BookingFilter.ACTIVE -> items.filter {
                it.status in setOf(
                    BookingStatus.APPROVED,
                    BookingStatus.ASSIGNED,
                    BookingStatus.PAYMENT_PENDING,
                    BookingStatus.CONFIRMED,
                    BookingStatus.IN_PROGRESS,
                )
            }
            BookingFilter.COMPLETED -> items.filter { it.status == BookingStatus.COMPLETED }
            BookingFilter.CLOSED -> items.filter {
                it.status in setOf(
                    BookingStatus.CANCELLED,
                    BookingStatus.REJECTED,
                    BookingStatus.REFUND_PENDING,
                    BookingStatus.REFUNDED,
                )
            }
        }
    }

    private fun applyBookings(result: AppResult<List<CustomerBooking>>, allowEmpty: Boolean) {
        when (result) {
            is AppResult.Success -> {
                _bookings.value = if (result.value.isEmpty()) {
                    if (allowEmpty) {
                        AdminLoadState.Empty("No customer bookings have been submitted yet.")
                    } else {
                        _bookings.value
                    }
                } else {
                    AdminLoadState.Ready(result.value)
                }
            }
            is AppResult.Failure -> if (allowEmpty && _bookings.value !is AdminLoadState.Ready) {
                _bookings.value = AdminLoadState.Failed(result.message)
            }
        }
    }
}
