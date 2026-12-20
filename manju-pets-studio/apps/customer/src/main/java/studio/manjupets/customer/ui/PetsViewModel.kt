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
            _state.value = LoadState.Loading
            when (val result = repository.loadPets(customerId)) {
                is AppResult.Failure -> _state.value = LoadState.Failed(result.message)
                is AppResult.Success -> {
                    _state.value = if (result.value.isEmpty()) {
                        LoadState.Empty("No pets are saved on this account.")
                    } else {
                        LoadState.Ready(result.value)
                    }
                }
            }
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
}
