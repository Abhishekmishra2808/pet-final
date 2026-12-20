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
import studio.manjupets.customer.data.HomeFeed
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: CustomerRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<LoadState<HomeFeed>>(LoadState.Loading)
    val state: StateFlow<LoadState<HomeFeed>> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            _state.value = LoadState.Loading
            if (!repository.firebaseConfigured) {
                _state.value = LoadState.Failed(
                    "Firebase is not configured. The home screen does not invent services, offers, or prices.",
                )
                return@launch
            }
            when (val result = repository.loadHome()) {
                is AppResult.Failure -> _state.value = LoadState.Failed(result.message)
                is AppResult.Success -> {
                    val feed = result.value
                    val empty = feed.featuredServices.isEmpty() &&
                        feed.offers.isEmpty() &&
                        feed.popularPackages.isEmpty() &&
                        feed.testimonials.isEmpty() &&
                        feed.contact == null
                    _state.value = if (empty) {
                        LoadState.Empty("No studio content has been published yet. Services, offers, packages, reviews, and contact details appear here after they are saved in Firestore.")
                    } else {
                        LoadState.Ready(feed)
                    }
                }
            }
        }
    }
}
