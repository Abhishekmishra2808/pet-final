package studio.manjupets.customer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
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
    private var observeJob: Job? = null

    fun setQuery(value: String) {
        _query.value = value
    }

    fun refresh() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            if (_state.value !is LoadState.Ready) {
                _state.value = LoadState.Loading
            }
            if (!repository.firebaseConfigured) {
                _state.value = LoadState.Failed(
                    "Unable to load services right now. Please try again.",
                )
                return@launch
            }
            repository.observeCatalogue().collect { result ->
                when (result) {
                    is AppResult.Failure -> if (_state.value !is LoadState.Ready) {
                        _state.value = LoadState.Failed(result.message)
                    }
                    is AppResult.Success -> {
                        _state.value = if (result.value.services.isEmpty()) {
                            LoadState.Empty("No services are available right now.")
                        } else {
                            LoadState.Ready(result.value)
                        }
                    }
                }
            }
        }
    }
}
