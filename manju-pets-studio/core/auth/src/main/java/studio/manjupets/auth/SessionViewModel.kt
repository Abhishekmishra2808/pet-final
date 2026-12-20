package studio.manjupets.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.common.AppResult
import studio.manjupets.model.AccessPolicy
import studio.manjupets.model.AppRole
import studio.manjupets.model.UserProfile
import javax.inject.Inject

sealed interface SessionState {
    data object Loading : SessionState
    data object FirebaseMissing : SessionState
    data object SignedOut : SessionState
    data class SignedIn(val profile: UserProfile) : SessionState
    data class Denied(val message: String) : SessionState
}

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<SessionState>(SessionState.Loading)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private var expectedRole: AppRole = AppRole.CUSTOMER

    fun start(role: AppRole) {
        expectedRole = role
        if (!authRepository.firebaseConfigured) {
            _state.value = SessionState.FirebaseMissing
            return
        }
        viewModelScope.launch {
            authRepository.authUid().collect { uid ->
                if (uid == null) {
                    _state.value = SessionState.SignedOut
                } else {
                    resolve(uid)
                }
            }
        }
    }

    fun signInWithGoogle(idToken: String) {
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            when (val result = authRepository.signInWithGoogle(idToken, expectedRole)) {
                is AppResult.Failure -> _message.value = result.message
                is AppResult.Success -> Unit
            }
            _busy.value = false
        }
    }

    fun reportAuthError(error: String) {
        _message.value = error
    }

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            when (val result = authRepository.signIn(email, password)) {
                is AppResult.Failure -> _message.value = result.message
                is AppResult.Success -> Unit
            }
            _busy.value = false
        }
    }

    fun signUpCustomer(name: String, email: String, password: String) {
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            when (val result = authRepository.signUpCustomer(name, email, password)) {
                is AppResult.Failure -> _message.value = result.message
                is AppResult.Success -> Unit
            }
            _busy.value = false
        }
    }

    fun activateInvitedStaff(email: String, password: String) {
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            when (val result = authRepository.activateInvitedStaff(email, password)) {
                is AppResult.Failure -> _message.value = result.message
                is AppResult.Success -> Unit
            }
            _busy.value = false
        }
    }

    fun inviteStaff(email: String) {
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            when (val result = authRepository.inviteStaff(email)) {
                is AppResult.Failure -> _message.value = result.message
                is AppResult.Success -> _message.value = "Staff invite saved. The staff member activates it in the staff app with that email."
            }
            _busy.value = false
        }
    }

    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }

    private suspend fun resolve(uid: String) {
        _state.value = SessionState.Loading
        if (expectedRole == AppRole.STAFF) {
            when (val claim = authRepository.claimStaffInviteIfNeeded(uid)) {
                is AppResult.Failure -> {
                    authRepository.signOut()
                    _state.value = SessionState.Denied(claim.message)
                    return
                }
                is AppResult.Success -> Unit
            }
        }
        when (val profile = authRepository.loadProfile(uid)) {
            is AppResult.Failure -> {
                authRepository.signOut()
                _state.value = SessionState.Denied(profile.message)
            }
            is AppResult.Success -> {
                if (AccessPolicy.allows(profile.value, expectedRole)) {
                    _state.value = SessionState.SignedIn(profile.value)
                } else {
                    authRepository.signOut()
                    _state.value = SessionState.Denied(authRepository.expectedRoleMessage(expectedRole))
                }
            }
        }
    }
}
