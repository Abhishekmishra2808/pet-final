package studio.manjupets.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.admin.data.AdminRepository
import studio.manjupets.admin.data.AdminStudioSnapshot
import studio.manjupets.common.AppResult
import studio.manjupets.model.AvailabilitySlot
import studio.manjupets.model.BusinessContact
import studio.manjupets.model.ServiceArea
import studio.manjupets.model.StudioOffer
import javax.inject.Inject

@HiltViewModel
class AdminStudioViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<AdminLoadState<AdminStudioSnapshot>>(AdminLoadState.Loading)
    val state: StateFlow<AdminLoadState<AdminStudioSnapshot>> = _state.asStateFlow()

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
                when (val cached = repository.loadStudioOps(fromCache = true)) {
                    is AppResult.Success -> _state.value = AdminLoadState.Ready(cached.value)
                    is AppResult.Failure -> Unit
                }
            }
            when (val res = repository.loadStudioOps()) {
                is AppResult.Success -> _state.value = AdminLoadState.Ready(res.value)
                is AppResult.Failure -> if (_state.value !is AdminLoadState.Ready) {
                    _state.value = AdminLoadState.Failed(res.message)
                }
            }
        }
    }

    fun saveSlot(slot: AvailabilitySlot) {
        mutate("Availability slot saved.") { repository.saveSlot(slot) }
    }

    fun toggleSlotActive(slotId: String, active: Boolean) {
        mutate(if (active) "Slot activated." else "Slot deactivated.") {
            repository.toggleSlotActive(slotId, active)
        }
    }

    fun saveServiceArea(area: ServiceArea) {
        mutate("Service area saved.") { repository.saveServiceArea(area) }
    }

    fun saveOffer(offer: StudioOffer) {
        mutate("Offer saved.") { repository.saveOffer(offer) }
    }

    fun setReviewPublished(reviewId: String, published: Boolean) {
        mutate(if (published) "Review published." else "Review hidden.") {
            repository.setReviewPublished(reviewId, published)
        }
    }

    fun saveBusinessContact(contact: BusinessContact) {
        mutate("Studio contact profile updated.") { repository.saveBusinessContact(contact) }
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
