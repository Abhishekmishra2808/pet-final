package studio.manjupets.customer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.common.AppResult
import studio.manjupets.customer.data.CustomerEngagementRepository
import studio.manjupets.customer.data.CustomerPaymentGateway
import studio.manjupets.customer.data.RewardsSnapshot
import studio.manjupets.model.InAppNotification
import studio.manjupets.model.PaymentRecord
import studio.manjupets.model.RazorpayCheckoutOrder
import javax.inject.Inject

@HiltViewModel
class CustomerEngagementViewModel @Inject constructor(
    private val repository: CustomerEngagementRepository,
    private val paymentGateway: CustomerPaymentGateway,
) : ViewModel() {
    val checkoutConfigured: Boolean
        get() = paymentGateway.checkoutConfigured

    private val _rewards = MutableStateFlow<LoadState<RewardsSnapshot>>(LoadState.Loading)
    val rewards: StateFlow<LoadState<RewardsSnapshot>> = _rewards.asStateFlow()

    private val _payments = MutableStateFlow<LoadState<List<PaymentRecord>>>(LoadState.Loading)
    val payments: StateFlow<LoadState<List<PaymentRecord>>> = _payments.asStateFlow()

    private val _notifications = MutableStateFlow<LoadState<List<InAppNotification>>>(LoadState.Loading)
    val notifications: StateFlow<LoadState<List<InAppNotification>>> = _notifications.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _checkoutOrder = MutableStateFlow<RazorpayCheckoutOrder?>(null)
    val checkoutOrder: StateFlow<RazorpayCheckoutOrder?> = _checkoutOrder.asStateFlow()

    private val _paidBookingId = MutableStateFlow<String?>(null)
    val paidBookingId: StateFlow<String?> = _paidBookingId.asStateFlow()

    fun clearNotice() {
        _notice.value = null
    }

    fun loadRewards(customerId: String) {
        viewModelScope.launch {
            _rewards.value = LoadState.Loading
            _rewards.value = when (val res = repository.loadRewards(customerId)) {
                is AppResult.Success -> LoadState.Ready(res.value)
                is AppResult.Failure -> LoadState.Failed(res.message)
            }
        }
    }

    fun loadPayments(customerId: String) {
        viewModelScope.launch {
            _payments.value = LoadState.Loading
            _payments.value = when (val res = repository.loadPayments(customerId)) {
                is AppResult.Success -> if (res.value.isEmpty()) {
                    LoadState.Empty("No payment records yet.")
                } else {
                    LoadState.Ready(res.value)
                }
                is AppResult.Failure -> LoadState.Failed(res.message)
            }
        }
    }

    fun loadNotifications(customerId: String) {
        viewModelScope.launch {
            _notifications.value = LoadState.Loading
            _notifications.value = when (val res = repository.loadNotifications(customerId)) {
                is AppResult.Success -> if (res.value.isEmpty()) {
                    LoadState.Empty("No notifications yet.")
                } else {
                    LoadState.Ready(res.value)
                }
                is AppResult.Failure -> LoadState.Failed(res.message)
            }
        }
    }

    fun initiatePayment(bookingId: String) {
        viewModelScope.launch {
            _busy.value = true
            when (val res = paymentGateway.requestOrder(bookingId)) {
                is AppResult.Success -> _checkoutOrder.value = res.value
                is AppResult.Failure -> _notice.value = res.message
            }
            _busy.value = false
        }
    }

    fun consumeCheckoutOrder() {
        _checkoutOrder.value = null
    }

    fun verifyCheckout(
        bookingId: String,
        orderId: String,
        paymentId: String,
        signature: String,
    ) {
        viewModelScope.launch {
            _busy.value = true
            when (
                val res = paymentGateway.verifyPayment(
                    bookingId = bookingId,
                    razorpayOrderId = orderId,
                    razorpayPaymentId = paymentId,
                    razorpaySignature = signature,
                )
            ) {
                is AppResult.Success -> {
                    _notice.value = "Payment verified."
                    _paidBookingId.value = bookingId
                }
                is AppResult.Failure -> _notice.value = res.message
            }
            _busy.value = false
        }
    }

    fun reportCheckoutError(message: String) {
        _notice.value = message
    }

    fun submitReview(customerId: String, customerName: String, rating: Int, comment: String) {
        viewModelScope.launch {
            _busy.value = true
            when (val res = repository.submitReview(customerId, customerName, rating, comment)) {
                is AppResult.Success -> _notice.value = "Review submitted! It will appear on Home once approved by the studio."
                is AppResult.Failure -> _notice.value = res.message
            }
            _busy.value = false
        }
    }
}
