package studio.manjupets.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    private var started = false
    private var profileJob: Job? = null

    fun start(role: AppRole) {
        expectedRole = role
        if (!authRepository.firebaseConfigured) {
            _state.value = SessionState.FirebaseMissing
            return
        }
        if (started) return
        started = true
        viewModelScope.launch {
            authRepository.authUid().collect { uid ->
                if (uid == null) {
                    profileJob?.cancel()
                    if (_state.value !is SessionState.Denied) {
                        _state.value = SessionState.SignedOut
                    }
                } else {
                    val current = _state.value
                    if (current is SessionState.SignedIn && current.profile.uid == uid) return@collect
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
        _busy.value = false
    }

    fun setBusy(busy: Boolean) {
        _busy.value = busy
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

    fun reload() {
        val current = _state.value
        if (current is SessionState.SignedIn) {
            viewModelScope.launch { resolve(current.profile.uid) }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            profileJob?.cancel()
            authRepository.signOut()
            _state.value = SessionState.SignedOut
            _message.value = null
        }
    }

    private suspend fun resolve(uid: String) {
        val cached = authRepository.loadProfile(uid, fromCache = true)
        if (cached is AppResult.Success && canEnterApp(cached.value)) {
            _state.value = SessionState.SignedIn(cached.value)
        } else if (_state.value !is SessionState.SignedIn) {
            _state.value = SessionState.Loading
        }
        if (expectedRole == AppRole.STAFF) {
            val existing = authRepository.loadProfile(uid)
            val alreadyStaff = existing is AppResult.Success && existing.value.role == AppRole.STAFF
            if (!alreadyStaff) {
                authRepository.claimStaffInviteIfNeeded(uid)
                when (val applicant = authRepository.ensureWalkerApplicantProfile(uid)) {
                    is AppResult.Failure -> {
                        authRepository.signOut()
                        _state.value = SessionState.Denied(applicant.message)
                        return
                    }
                    is AppResult.Success -> Unit
                }
            }
        }
        if (expectedRole == AppRole.CUSTOMER) {
            when (val created = authRepository.ensureCustomerProfile(uid)) {
                is AppResult.Failure -> {
                    authRepository.signOut()
                    _state.value = SessionState.Denied(created.message)
                    return
                }
                is AppResult.Success -> Unit
            }
        }
        var lastFailure = "Could not load profile."
        repeat(4) { attempt ->
            when (val profile = authRepository.loadProfile(uid)) {
                is AppResult.Success -> {
                    if (canEnterApp(profile.value)) {
                        _state.value = SessionState.SignedIn(profile.value)
                        watchProfile(uid)
                    } else {
                        authRepository.signOut()
                        _state.value = SessionState.Denied(roleMismatchMessage(profile.value.role))
                    }
                    return
                }
                is AppResult.Failure -> {
                    lastFailure = profile.message
                    if (attempt < 3) delay(200)
                }
            }
        }
        if (_state.value is SessionState.SignedIn) {
            watchProfile(uid)
            return
        }
        authRepository.signOut()
        _state.value = SessionState.Denied(lastFailure)
    }

    private fun watchProfile(uid: String) {
        profileJob?.cancel()
        profileJob = viewModelScope.launch {
            authRepository.observeProfile(uid).collect { result ->
                when (result) {
                    is AppResult.Success -> {
                        if (canEnterApp(result.value)) {
                            _state.value = SessionState.SignedIn(result.value)
                        } else {
                            authRepository.signOut()
                            _state.value = SessionState.Denied(roleMismatchMessage(result.value.role))
                        }
                    }
                    is AppResult.Failure -> Unit
                }
            }
        }
    }

    private fun canEnterApp(profile: UserProfile): Boolean {
        val staffApplicant = expectedRole == AppRole.STAFF &&
            profile.role != AppRole.ADMIN &&
            !profile.disabled
        return AccessPolicy.allows(profile, expectedRole) || staffApplicant
    }

    private fun roleMismatchMessage(actual: AppRole): String = when (expectedRole) {
        AppRole.CUSTOMER -> "This Gmail is a ${actual.name.lowercase()} account. Open the matching Manju Pets app to continue."
        else -> authRepository.expectedRoleMessage(expectedRole)
    }
}
