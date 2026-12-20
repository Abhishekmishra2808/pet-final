package studio.manjupets.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.admin.data.AdminRepository
import studio.manjupets.common.AppResult
import studio.manjupets.model.DashboardMetrics
import javax.inject.Inject

@HiltViewModel
class AdminDashboardViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<AdminLoadState<DashboardMetrics>>(AdminLoadState.Loading)
    val state: StateFlow<AdminLoadState<DashboardMetrics>> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = AdminLoadState.Loading
            _state.value = when (val result = repository.loadDashboardMetrics()) {
                is AppResult.Success -> AdminLoadState.Ready(result.value)
                is AppResult.Failure -> AdminLoadState.Failed(result.message)
            }
        }
    }
}
