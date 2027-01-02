package studio.manjupets.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.admin.data.AdminGrowthRepository
import studio.manjupets.admin.data.AdminGrowthSnapshot
import studio.manjupets.admin.data.AdminRefundGateway
import studio.manjupets.common.AppResult
import studio.manjupets.model.CouponRecord
import studio.manjupets.model.MembershipPlan
import javax.inject.Inject

@HiltViewModel
class AdminGrowthViewModel @Inject constructor(
    private val repository: AdminGrowthRepository,
    private val refundGateway: AdminRefundGateway,
) : ViewModel() {
    val refundServerConfigured: Boolean
        get() = refundGateway.refundServerConfigured

    private val _state = MutableStateFlow<AdminLoadState<AdminGrowthSnapshot>>(AdminLoadState.Loading)
    val state: StateFlow<AdminLoadState<AdminGrowthSnapshot>> = _state.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    init {
        refresh()
    }

    fun clearNotice() {
        _notice.value = null
    }

    fun refresh() {
        viewModelScope.launch {
            if (_state.value !is AdminLoadState.Ready) {
                _state.value = AdminLoadState.Loading
                when (val cached = repository.loadGrowthSnapshot(fromCache = true)) {
                    is AppResult.Success -> _state.value = AdminLoadState.Ready(cached.value)
                    is AppResult.Failure -> Unit
                }
            }
            when (val res = repository.loadGrowthSnapshot()) {
                is AppResult.Success -> _state.value = AdminLoadState.Ready(res.value)
                is AppResult.Failure -> if (_state.value !is AdminLoadState.Ready) {
                    _state.value = AdminLoadState.Failed(res.message)
                }
            }
        }
    }

    fun savePlan(plan: MembershipPlan) {
        mutate("Membership plan saved.") { repository.saveMembershipPlan(plan) }
    }

    fun saveCoupon(coupon: CouponRecord) {
        mutate("Coupon saved.") { repository.saveCoupon(coupon) }
    }

    fun initiateRefund(orderId: String, reason: String) {
        viewModelScope.launch {
            _busy.value = true
            when (val res = refundGateway.initiateRefund(orderId, reason)) {
                is AppResult.Success -> {
                    _notice.value = "Refund initiated: ${res.value}"
                    refresh()
                }
                is AppResult.Failure -> _notice.value = res.message
            }
            _busy.value = false
        }
    }

    private fun <T> mutate(successMsg: String, block: suspend () -> AppResult<T>) {
        viewModelScope.launch {
            _busy.value = true
            when (val res = block()) {
                is AppResult.Success -> {
                    _notice.value = successMsg
                    refresh()
                }
                is AppResult.Failure -> _notice.value = res.message
            }
            _busy.value = false
        }
    }
}
