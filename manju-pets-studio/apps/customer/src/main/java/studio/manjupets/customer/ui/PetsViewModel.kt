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
import studio.manjupets.model.PetProfile
import studio.manjupets.model.PetType
import javax.inject.Inject

@HiltViewModel
class PetsViewModel @Inject constructor(
    private val repository: CustomerRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<LoadState<List<PetProfile>>>(LoadState.Loading)
    val state: StateFlow<LoadState<List<PetProfile>>> = _state.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun refresh(customerId: String) {
        viewModelScope.launch {
            if (_state.value !is LoadState.Ready) {
                _state.value = LoadState.Loading
                applyPets(repository.loadPets(customerId, fromCache = true), allowEmpty = false)
            }
            applyPets(repository.loadPets(customerId), allowEmpty = true)
        }
    }

    fun save(
        customerId: String,
        id: String,
        name: String,
        petType: PetType,
        breed: String,
        ageText: String,
        vaccinationNotes: String,
        onSaved: () -> Unit,
    ) {
        val age = ageText.toIntOrNull()
        if (age == null) {
            _message.value = "Enter the age in years."
            return
        }
        viewModelScope.launch {
            _message.value = null
            when (
                val result = repository.savePet(
                    PetProfile(id, customerId, name, petType, breed, age, vaccinationNotes),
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

    fun delete(customerId: String, petId: String) {
        viewModelScope.launch {
            when (val result = repository.deletePet(petId)) {
                is AppResult.Failure -> _message.value = result.message
                is AppResult.Success -> refresh(customerId)
            }
        }
    }

    private fun applyPets(result: AppResult<List<PetProfile>>, allowEmpty: Boolean) {
        when (result) {
            is AppResult.Failure -> if (allowEmpty && _state.value !is LoadState.Ready) {
                _state.value = LoadState.Failed(result.message)
            }
            is AppResult.Success -> {
                if (result.value.isEmpty()) {
                    if (allowEmpty) _state.value = LoadState.Empty("No pets are saved on this account.")
                } else {
                    _state.value = LoadState.Ready(result.value)
                }
            }
        }
    }
}
