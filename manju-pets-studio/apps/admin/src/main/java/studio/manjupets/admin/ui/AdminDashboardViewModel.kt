package studio.manjupets.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.admin.data.AdminRepository
import studio.manjupets.common.AppResult
import studio.manjupets.model.CustomerBooking
import studio.manjupets.model.DashboardMetrics
import javax.inject.Inject

@HiltViewModel
class AdminDashboardViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<AdminLoadState<DashboardMetrics>>(AdminLoadState.Loading)
    val state: StateFlow<AdminLoadState<DashboardMetrics>> = _state.asStateFlow()

    private val _activeWalks = MutableStateFlow<List<CustomerBooking>>(emptyList())
    val activeWalks: StateFlow<List<CustomerBooking>> = _activeWalks.asStateFlow()

    private val _walkNotice = MutableStateFlow<String?>(null)
    val walkNotice: StateFlow<String?> = _walkNotice.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            if (_state.value !is AdminLoadState.Ready) {
                _state.value = AdminLoadState.Loading
                coroutineScope {
                    val metricsDeferred = async { repository.loadDashboardMetrics(fromCache = true) }
                    val walksDeferred = async { repository.loadActiveWalkBookings(fromCache = true) }
                    applyMetrics(metricsDeferred.await(), allowFailure = false)
                    applyWalks(walksDeferred.await())
                }
            }
            coroutineScope {
                val metricsDeferred = async { repository.loadDashboardMetrics() }
                val walksDeferred = async { repository.loadActiveWalkBookings() }
                applyMetrics(metricsDeferred.await(), allowFailure = true)
                applyWalks(walksDeferred.await())
            }
            when (val demo = repository.ensureDemoLiveWalk()) {
                is AppResult.Failure -> _walkNotice.value = null
                is AppResult.Success -> {
                    _walkNotice.value = null
                    applyWalks(repository.loadActiveWalkBookings())
                }
            }
        }
    }

    private fun applyMetrics(result: AppResult<DashboardMetrics>, allowFailure: Boolean) {
        when (result) {
            is AppResult.Success -> _state.value = AdminLoadState.Ready(result.value)
            is AppResult.Failure -> if (allowFailure && _state.value !is AdminLoadState.Ready) {
                _state.value = AdminLoadState.Failed(result.message)
            }
        }
    }

    private fun applyWalks(result: AppResult<List<CustomerBooking>>) {
        if (result is AppResult.Success) {
            _activeWalks.value = result.value
        }
    }
}
