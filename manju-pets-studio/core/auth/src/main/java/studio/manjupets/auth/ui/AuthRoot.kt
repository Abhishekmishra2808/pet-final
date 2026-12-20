package studio.manjupets.auth.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch
import studio.manjupets.auth.SessionState
import studio.manjupets.auth.SessionViewModel
import studio.manjupets.model.AppRole
import studio.manjupets.model.UserProfile
import studio.manjupets.ui.StudioDarkHeroCard
import studio.manjupets.ui.StudioSurfaceCard
import studio.manjupets.ui.theme.InkSoft

@Composable
fun AuthRoot(
    appName: String,
    expectedRole: AppRole,
    allowCustomerSignUp: Boolean,
    allowStaffActivation: Boolean,
    viewModel: SessionViewModel = hiltViewModel(),
    signedInContent: @Composable (UserProfile, SessionViewModel) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    LaunchedEffect(expectedRole) { viewModel.start(expectedRole) }

    when (val current = state) {
        SessionState.Loading -> CenterMessage("Checking sign-in…", showProgress = true)
        SessionState.FirebaseMissing -> CenterMessage(
            "Firebase is not configured for this build. Add google-services.json and enable Google sign-in.",
        )
        SessionState.SignedOut -> GoogleSignInScreen(
            appName = appName,
            expectedRole = expectedRole,
            busy = busy,
            message = message,
            onGoogleIdToken = viewModel::signInWithGoogle,
            onError = viewModel::reportAuthError,
        )
        is SessionState.Denied -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(current.message, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(16.dp))
            Button(onClick = viewModel::signOut) { Text("Back to sign-in") }
        }
        is SessionState.SignedIn -> signedInContent(current.profile, viewModel)
    }
}

@Composable
fun RoleHomeScreen(
    title: String,
    profile: UserProfile,
    detail: String,
    onSignOut: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("MANJU PETS STUDIO", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text("${profile.displayName} · ${profile.role.name}")
            Spacer(Modifier.height(12.dp))
            Text(detail, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(20.dp))
            extra()
            Spacer(Modifier.height(20.dp))
            OutlinedButton(onClick = onSignOut) { Text("Sign out") }
        }
    }
}

@Composable
private fun GoogleSignInScreen(
    appName: String,
    expectedRole: AppRole,
    busy: Boolean,
    message: String?,
    onGoogleIdToken: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            StudioDarkHeroCard(
                badge = "MANJU PETS STUDIO",
                title = appName,
                subtitle = when (expectedRole) {
                    AppRole.CUSTOMER -> "Sign in with your Gmail / Google account to book luxury pet care."
                    AppRole.STAFF -> "Sign in with the Gmail account invited by your studio admin."
                    AppRole.ADMIN -> "Sign in with your authorized studio admin Gmail account."
                },
            )
            Spacer(Modifier.height(20.dp))
            StudioSurfaceCard {
                Button(
                    onClick = {
                        scope.launch {
                            launchGoogleSignIn(context, onGoogleIdToken, onError)
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (busy) "Signing in…" else "Continue with Google (Gmail)")
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    when (expectedRole) {
                        AppRole.CUSTOMER -> "New customers are automatically registered on first Gmail sign-in."
                        AppRole.STAFF -> "Admin-invited Gmail accounts are automatically activated on first sign-in."
                        AppRole.ADMIN -> "Admin access is verified against Firestore role rules."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSoft,
                )
                if (message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private suspend fun launchGoogleSignIn(
    context: Context,
    onGoogleIdToken: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (resId == 0) {
        onError("Google Sign-In is not configured: default_web_client_id missing from google-services.json.")
        return
    }
    val webClientId = context.getString(resId)
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(webClientId)
        .setAutoSelectEnabled(false)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    try {
        val credentialManager = CredentialManager.create(context)
        val result = credentialManager.getCredential(context = context, request = request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            onGoogleIdToken(googleCred.idToken)
        } else {
            onError("Unexpected credential type returned by Google Sign-In.")
        }
    } catch (_: GetCredentialCancellationException) {
        // User cancelled the account picker; no error needed.
    } catch (_: NoCredentialException) {
        onError("No Google account found on this device. Add a Gmail account in Android Settings and try again.")
    } catch (error: Exception) {
        onError(error.message ?: "Google Sign-In failed.")
    }
}

@Composable
private fun CenterMessage(text: String, showProgress: Boolean = false) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        if (showProgress) {
            CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
        }
        Text(text)
    }
}
