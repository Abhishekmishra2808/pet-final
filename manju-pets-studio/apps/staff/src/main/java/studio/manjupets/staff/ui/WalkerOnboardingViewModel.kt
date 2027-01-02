package studio.manjupets.staff.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import studio.manjupets.common.AppResult
import studio.manjupets.model.RazorpayCheckoutOrder
import studio.manjupets.model.UserProfile
import studio.manjupets.model.WalkerApplication
import studio.manjupets.model.WalkerApplicationStatus
import studio.manjupets.model.WalkerDeposit
import studio.manjupets.staff.BuildConfig
import studio.manjupets.staff.data.StaffPaymentApiClient
import studio.manjupets.staff.data.WalkerOnboardingRepository
import java.time.LocalDate
import java.time.Period
import javax.inject.Inject

sealed interface WalkerOnboardingState {
    data object Loading : WalkerOnboardingState
    data class Form(val application: WalkerApplication?) : WalkerOnboardingState
    data class Status(val application: WalkerApplication) : WalkerOnboardingState
    data class Failed(val message: String) : WalkerOnboardingState
}

@HiltViewModel
class WalkerOnboardingViewModel @Inject constructor(
    private val repository: WalkerOnboardingRepository,
    private val payments: StaffPaymentApiClient,
) : ViewModel() {
    private val _state = MutableStateFlow<WalkerOnboardingState>(WalkerOnboardingState.Loading)
    val state: StateFlow<WalkerOnboardingState> = _state.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _checkout = MutableStateFlow<RazorpayCheckoutOrder?>(null)
    val checkout: StateFlow<RazorpayCheckoutOrder?> = _checkout.asStateFlow()

    private val _activated = MutableStateFlow(false)
    val activated: StateFlow<Boolean> = _activated.asStateFlow()

    private var profile: UserProfile? = null

    fun start(user: UserProfile) {
        profile = user
        refresh()
    }

    fun refresh() {
        val user = profile ?: return
        viewModelScope.launch {
            _state.value = WalkerOnboardingState.Loading
            when (val result = repository.loadApplication(user.uid)) {
                is AppResult.Failure -> _state.value = WalkerOnboardingState.Failed(result.message)
                is AppResult.Success -> {
                    val application = result.value
                    _state.value = when {
                        application == null || application.status == WalkerApplicationStatus.REJECTED ->
                            WalkerOnboardingState.Form(application)
                        else -> WalkerOnboardingState.Status(application)
                    }
                    if (application?.status == WalkerApplicationStatus.PAID ||
                        (studio.manjupets.model.TestFlags.SKIP_PAYMENTS && application?.status == WalkerApplicationStatus.APPROVED)
                    ) {
                        activateIfPaid(user.uid)
                    }
                }
            }
        }
    }

    fun submit(
        fullName: String,
        dateOfBirth: String,
        mobileNumber: String,
        address: String,
        aadhaarPhotoUri: String,
    ) {
        val user = profile ?: return
        val dob = runCatching { LocalDate.parse(dateOfBirth) }.getOrNull()
        if (dob == null || Period.between(dob, LocalDate.now()).years < 18) {
            _message.value = "Walkers must be at least 18 years old."
            return
        }
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            when (
                val result = repository.submitApplication(
                    uid = user.uid,
                    fullName = fullName,
                    dateOfBirth = dateOfBirth,
                    mobileNumber = mobileNumber,
                    address = address,
                    aadhaarPhotoUri = aadhaarPhotoUri,
                )
            ) {
                is AppResult.Failure -> _message.value = result.message
                is AppResult.Success -> _state.value = WalkerOnboardingState.Status(result.value)
            }
            _busy.value = false
        }
    }

    fun skipDepositForTesting() {
        val user = profile ?: return
        val application = (_state.value as? WalkerOnboardingState.Status)?.application ?: return
        if (!studio.manjupets.model.TestFlags.SKIP_PAYMENTS) return
        if (application.status != WalkerApplicationStatus.APPROVED && application.status != WalkerApplicationStatus.PAID) {
            _message.value = "Approval is required before continuing."
            return
        }
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            when (val activated = repository.activatePaidWalker(user.uid)) {
                is AppResult.Failure -> _message.value = activated.message
                is AppResult.Success -> {
                    _activated.value = true
                    _message.value = "Walker account is active for testing."
                }
            }
            _busy.value = false
        }
    }

    fun startDepositPayment() {
        val user = profile ?: return
        val application = (_state.value as? WalkerOnboardingState.Status)?.application ?: return
        if (application.status != WalkerApplicationStatus.APPROVED) {
            _message.value = "Payment opens after approval."
            return
        }
        val baseUrl = BuildConfig.PAYMENT_API_BASE_URL
        if (baseUrl.isBlank()) {
            _message.value = "Online payment is unavailable right now. Please try again later."
            return
        }
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            when (
                val result = payments.post(
                    baseUrl,
                    "/api/create-order",
                    JSONObject()
                        .put("purpose", "WALKER_DEPOSIT")
                        .put("amount", WalkerDeposit.AMOUNT_MINOR_UNITS)
                        .put("currency", WalkerDeposit.CURRENCY)
                        .put("receipt", "walk_${user.uid.take(12)}"),
                )
            ) {
                is AppResult.Failure -> _message.value = result.message
                is AppResult.Success -> {
                    val json = result.value
                    val order = RazorpayCheckoutOrder(
                        razorpayKeyId = json.optString("razorpayKeyId").ifBlank { json.optString("key_id") },
                        razorpayOrderId = json.optString("razorpayOrderId").ifBlank { json.optString("order_id") },
                        amountMinorUnits = json.optLong("amountMinorUnits", json.optLong("amount")),
                        currencyCode = json.optString("currencyCode").ifBlank { json.optString("currency", "INR") },
                        bookingId = user.uid,
                        prefillEmail = user.email,
                        prefillPhone = application.mobileNumber,
                    )
                    if (order.razorpayKeyId.isBlank() || order.razorpayOrderId.isBlank() || order.amountMinorUnits < 100) {
                        _message.value = "Payment could not start. Please try again."
                    } else {
                        _checkout.value = order
                    }
                }
            }
            _busy.value = false
        }
    }

    fun consumeCheckout() {
        _checkout.value = null
    }

    fun verifyDeposit(orderId: String, paymentId: String, signature: String) {
        val user = profile ?: return
        val baseUrl = BuildConfig.PAYMENT_API_BASE_URL
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            when (
                val result = payments.post(
                    baseUrl,
                    "/api/verify-payment",
                    JSONObject()
                        .put("purpose", "WALKER_DEPOSIT")
                        .put("razorpay_order_id", orderId)
                        .put("razorpay_payment_id", paymentId)
                        .put("razorpay_signature", signature),
                )
            ) {
                is AppResult.Failure -> _message.value = result.message
                is AppResult.Success -> {
                    when (val activated = repository.activatePaidWalker(user.uid)) {
                        is AppResult.Failure -> {
                            _message.value = activated.message
                            refresh()
                        }
                        is AppResult.Success -> {
                            _activated.value = true
                            _message.value = "Deposit received. Your walker account is active."
                        }
                    }
                }
            }
            _busy.value = false
        }
    }

    fun reportPaymentError(message: String) {
        _message.value = message
        _busy.value = false
    }

    private suspend fun activateIfPaid(uid: String) {
        when (val activated = repository.activatePaidWalker(uid)) {
            is AppResult.Failure -> _message.value = activated.message
            is AppResult.Success -> _activated.value = true
        }
    }
}
