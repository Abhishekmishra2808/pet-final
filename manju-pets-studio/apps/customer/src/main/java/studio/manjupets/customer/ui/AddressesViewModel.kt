package studio.manjupets.customer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.common.AppResult
import studio.manjupets.customer.data.CustomerRepository
import studio.manjupets.model.ServiceAddress
import javax.inject.Inject

@HiltViewModel
class AddressesViewModel @Inject constructor(
    private val repository: CustomerRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<LoadState<List<ServiceAddress>>>(LoadState.Loading)
    val state: StateFlow<LoadState<List<ServiceAddress>>> = _state.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun refresh(customerId: String) {
        viewModelScope.launch {
            if (_state.value !is LoadState.Ready) {
                _state.value = LoadState.Loading
                applyAddresses(repository.loadAddresses(customerId, fromCache = true), allowEmpty = false)
            }
            applyAddresses(repository.loadAddresses(customerId), allowEmpty = true)
        }
    }

    fun save(
        customerId: String,
        id: String,
        label: String,
        line1: String,
        line2: String,
        city: String,
        pincode: String,
        notes: String,
        onSaved: () -> Unit,
    ) {
        viewModelScope.launch {
            _message.value = null
            when (
                val result = repository.saveAddress(
                    ServiceAddress(id, customerId, label, line1, line2, city, pincode, notes),
                )
            ) {
                is AppResult.Failure -> _message.value = result.message
                is AppResult.Success -> {
                    refresh(customerId)
                    onSaved()
                }
            }
        }
    }

    fun delete(customerId: String, addressId: String) {
        viewModelScope.launch {
            when (val result = repository.deleteAddress(addressId)) {
                is AppResult.Failure -> _message.value = result.message
                is AppResult.Success -> refresh(customerId)
            }
        }
    }

    private fun applyAddresses(result: AppResult<List<ServiceAddress>>, allowEmpty: Boolean) {
        when (result) {
            is AppResult.Failure -> if (allowEmpty && _state.value !is LoadState.Ready) {
                _state.value = LoadState.Failed(result.message)
            }
            is AppResult.Success -> {
                if (result.value.isEmpty()) {
                    if (allowEmpty) _state.value = LoadState.Empty("No service addresses are saved on this account.")
                } else {
                    _state.value = LoadState.Ready(result.value)
                }
            }
        }
    }
}
