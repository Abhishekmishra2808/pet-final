package studio.manjupets.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.admin.data.AdminCatalogueSnapshot
import studio.manjupets.admin.data.AdminRepository
import studio.manjupets.common.AppResult
import studio.manjupets.model.CatalogueService
import studio.manjupets.model.ServiceAddonOffer
import studio.manjupets.model.ServiceCategory
import studio.manjupets.model.ServicePackageOffer
import javax.inject.Inject

@HiltViewModel
class AdminCatalogueViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<AdminLoadState<AdminCatalogueSnapshot>>(AdminLoadState.Loading)
    val state: StateFlow<AdminLoadState<AdminCatalogueSnapshot>> = _state.asStateFlow()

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
                when (val cached = repository.loadCatalogue(fromCache = true)) {
                    is AppResult.Success -> _state.value = AdminLoadState.Ready(cached.value)
                    is AppResult.Failure -> Unit
                }
            }
            when (val res = repository.loadCatalogue()) {
                is AppResult.Success -> _state.value = AdminLoadState.Ready(res.value)
                is AppResult.Failure -> if (_state.value !is AdminLoadState.Ready) {
                    _state.value = AdminLoadState.Failed(res.message)
                }
            }
        }
    }

    fun saveCategory(category: ServiceCategory) {
        mutate("Category saved.") { repository.saveCategory(category) }
    }

    fun saveService(service: CatalogueService) {
        mutate("Service saved to live catalogue.") { repository.saveService(service) }
    }

    fun toggleServiceActive(serviceId: String, active: Boolean) {
        mutate(if (active) "Service activated." else "Service deactivated.") {
            repository.toggleServiceActive(serviceId, active)
        }
    }

    fun savePackage(pack: ServicePackageOffer) {
        mutate("Package saved.") { repository.savePackage(pack) }
    }

    fun saveAddon(addon: ServiceAddonOffer) {
        mutate("Add-on saved.") { repository.saveAddon(addon) }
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
