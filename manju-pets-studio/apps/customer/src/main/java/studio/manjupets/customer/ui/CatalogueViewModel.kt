package studio.manjupets.customer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.common.AppResult
import studio.manjupets.customer.data.CatalogueFeed
import studio.manjupets.customer.data.CustomerRepository
import javax.inject.Inject

@HiltViewModel
class CatalogueViewModel @Inject constructor(
    private val repository: CustomerRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<LoadState<CatalogueFeed>>(LoadState.Loading)
    val state: StateFlow<LoadState<CatalogueFeed>> = _state.asStateFlow()
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    fun setQuery(value: String) {
        _query.value = value
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = LoadState.Loading
            if (!repository.firebaseConfigured) {
                _state.value = LoadState.Failed(
                    "Firebase is not configured. The catalogue is not filled with sample services or prices.",
                )
                return@launch
            }
            when (val result = repository.loadCatalogue()) {
                is AppResult.Failure -> _state.value = LoadState.Failed(result.message)
                is AppResult.Success -> {
                    _state.value = if (result.value.services.isEmpty()) {
                        LoadState.Empty("No active services are published in Firestore.")
                    } else {
                        LoadState.Ready(result.value)
                    }
                }
            }
        }
    }
}
