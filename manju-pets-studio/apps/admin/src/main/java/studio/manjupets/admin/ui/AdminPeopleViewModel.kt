package studio.manjupets.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.admin.data.AdminRepository
import studio.manjupets.admin.data.CustomerDetailSnapshot
import studio.manjupets.admin.data.PeopleSnapshot
import studio.manjupets.common.AppResult
import studio.manjupets.model.BookingAssignment
import studio.manjupets.model.StaffJobRole
import studio.manjupets.model.StaffProfile
import javax.inject.Inject

@HiltViewModel
class AdminPeopleViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {
    private val _people = MutableStateFlow<AdminLoadState<PeopleSnapshot>>(AdminLoadState.Loading)
    val people: StateFlow<AdminLoadState<PeopleSnapshot>> = _people.asStateFlow()

    private val _customerDetail = MutableStateFlow<AdminLoadState<CustomerDetailSnapshot>>(AdminLoadState.Loading)
    val customerDetail: StateFlow<AdminLoadState<CustomerDetailSnapshot>> = _customerDetail.asStateFlow()

    private val _staffAssignments = MutableStateFlow<AdminLoadState<List<BookingAssignment>>>(AdminLoadState.Loading)
    val staffAssignments: StateFlow<AdminLoadState<List<BookingAssignment>>> = _staffAssignments.asStateFlow()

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
            if (_people.value !is AdminLoadState.Ready) {
                _people.value = AdminLoadState.Loading
                when (val cached = repository.loadPeople(fromCache = true)) {
                    is AppResult.Success -> _people.value = AdminLoadState.Ready(cached.value)
                    is AppResult.Failure -> Unit
                }
            }
            when (val res = repository.loadPeople()) {
                is AppResult.Success -> _people.value = AdminLoadState.Ready(res.value)
                is AppResult.Failure -> if (_people.value !is AdminLoadState.Ready) {
                    _people.value = AdminLoadState.Failed(res.message)
                }
            }
        }
    }

    fun loadCustomerDetail(customerId: String) {
        viewModelScope.launch {
            if (_customerDetail.value !is AdminLoadState.Ready) {
                _customerDetail.value = AdminLoadState.Loading
            }
            _customerDetail.value = when (val res = repository.loadCustomerDetail(customerId)) {
                is AppResult.Success -> AdminLoadState.Ready(res.value)
                is AppResult.Failure -> AdminLoadState.Failed(res.message)
            }
        }
    }

    fun loadStaffAssignments(staffUid: String) {
        viewModelScope.launch {
            _staffAssignments.value = AdminLoadState.Loading
            _staffAssignments.value = when (val res = repository.loadStaffAssignments(staffUid)) {
                is AppResult.Success -> if (res.value.isEmpty()) {
                    AdminLoadState.Empty("No bookings assigned to this staff member yet.")
                } else {
                    AdminLoadState.Ready(res.value)
                }
                is AppResult.Failure -> AdminLoadState.Failed(res.message)
            }
        }
    }

    fun inviteStaff(email: String, role: StaffJobRole) {
        mutate("Staff invitation saved. They can now activate in the Staff app.") {
            repository.inviteStaff(email, role)
        }
    }

    fun saveStaffProfile(staff: StaffProfile) {
        mutate("Staff profile updated.") {
            repository.saveStaffProfile(staff)
        }
    }

    fun setStaffEnabled(staffUid: String, enabled: Boolean) {
        mutate(if (enabled) "Staff account enabled." else "Staff account disabled.") {
            repository.setStaffEnabled(staffUid, enabled)
        }
    }

    fun reviewWalkerApplication(uid: String, approve: Boolean, note: String) {
        mutate(if (approve) "Walker approved. The refundable deposit is now visible in the walker app." else "Walker application rejected.") {
            repository.reviewWalkerApplication(uid, approve, note)
        }
    }

    fun markWalkerDepositReceived(uid: String) {
        mutate("Walker deposit marked received. The walker account is now active.") {
            repository.markWalkerDepositReceived(uid, "ADMIN_MARKED")
        }
    }

    private fun mutate(successMsg: String, block: suspend () -> AppResult<Unit>) {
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
