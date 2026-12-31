package studio.manjupets.auth.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch
import studio.manjupets.auth.SessionState
import studio.manjupets.auth.SessionViewModel
import studio.manjupets.model.AppRole
import studio.manjupets.model.UserProfile
import studio.manjupets.ui.StudioDarkHeroCard
import studio.manjupets.ui.StudioLoadingBlock
import studio.manjupets.ui.StudioSurfaceCard
import studio.manjupets.ui.theme.CardWhite
import studio.manjupets.ui.theme.Gold
import studio.manjupets.ui.theme.Ink
import studio.manjupets.ui.theme.InkSoft
import studio.manjupets.ui.theme.Navy
import studio.manjupets.ui.theme.OffWhite
import studio.manjupets.ui.theme.Orange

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
        SessionState.Loading -> StudioLoadingBlock("Checking sign-in…")
        SessionState.FirebaseMissing -> CenterMessage(
            "Sign-in is unavailable right now. Please try again later.",
        )
        SessionState.SignedOut -> GoogleSignInScreen(
            appName = appName,
            expectedRole = expectedRole,
            busy = busy,
            message = message,
            onGoogleIdToken = viewModel::signInWithGoogle,
            onBusy = viewModel::setBusy,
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
    onBusy: (Boolean) -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val startSignIn: () -> Unit = {
        scope.launch {
            onBusy(true)
            launchGoogleSignIn(
                context = context,
                onGoogleIdToken = onGoogleIdToken,
                onError = { error ->
                    onBusy(false)
                    onError(error)
                },
                onCancelled = { onBusy(false) },
            )
        }
    }

    Surface(Modifier.fillMaxSize(), color = Color.White) {
        if (expectedRole == AppRole.CUSTOMER) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(28.dp))
                Text("Manju Pets", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text("Pet  ·  Parent  ·  Partner", color = InkSoft)
                Spacer(Modifier.height(20.dp))
                Image(
                    painter = painterResource(studio.manjupets.ui.R.drawable.img_welcome),
                    contentDescription = "Pets with their family",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(24.dp)),
                    contentScale = ContentScale.Crop,
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    "Pet Grooming - Dog Walking - Pet Boarding - Pet Spa - Dog Training",
                    color = Gold,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Trusted pet care at home — from people who treat your pets like family",
                    color = InkSoft,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(36.dp))
                Button(
                    onClick = startSignIn,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.size(8.dp))
                        Text("Signing in…")
                    } else {
                        Text("Continue with Google")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("New customers are registered automatically on first Gmail sign-in.", style = MaterialTheme.typography.bodySmall, color = InkSoft, textAlign = TextAlign.Center)
                if (message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                }
            }
        } else if (expectedRole == AppRole.STAFF) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(OffWhite)
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
            ) {
                Surface(shape = RoundedCornerShape(28.dp), color = Navy, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = RoundedCornerShape(999.dp), color = Orange) {
                            Text(
                                "PET CAPTAIN",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(appName, style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Register as a walker or continue to your assigned jobs.", color = Color.White.copy(alpha = 0.82f))
                    }
                }
                Spacer(Modifier.height(18.dp))
                Surface(shape = studio.manjupets.ui.StudioCardShape, color = CardWhite, border = studio.manjupets.ui.studioCardBorder(), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = startSignIn,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            if (busy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.size(8.dp))
                                Text("Signing in…")
                            } else {
                                Text("Continue with Google")
                            }
                        }
                        Text("The studio reviews your details first. The refundable deposit opens after approval.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                        if (message != null) {
                            Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        } else {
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
                        AppRole.CUSTOMER -> "Sign in with Gmail to book grooming, walking, and boarding."
                        AppRole.STAFF -> "Sign in with Gmail to register as a walker or continue as staff."
                        AppRole.ADMIN -> "Sign in with your studio account."
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Pets, contentDescription = null, tint = Color.White)
                        Text("Luxury pet care, live walks, and studio booking.", color = Color.White)
                    }
                }
                Spacer(Modifier.height(20.dp))
                StudioSurfaceCard {
                    Button(
                        onClick = startSignIn,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.size(8.dp))
                            Text("Signing in…")
                        } else {
                            Text("Continue with Google")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when (expectedRole) {
                            AppRole.CUSTOMER -> "New customers are registered automatically on first Gmail sign-in."
                            AppRole.STAFF -> "New walkers register here. The refundable deposit opens after approval."
                            AppRole.ADMIN -> "Studio access is verified when you sign in."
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
}

private suspend fun launchGoogleSignIn(
    context: Context,
    onGoogleIdToken: (String) -> Unit,
    onError: (String) -> Unit,
    onCancelled: () -> Unit,
) {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (resId == 0) {
        onError("Google Sign-In is unavailable right now. Please try again later.")
        return
    }
    val webClientId = context.getString(resId)
    val credentialManager = CredentialManager.create(context)

    suspend fun request(option: androidx.credentials.CredentialOption) =
        credentialManager.getCredential(
            context = context,
            request = GetCredentialRequest.Builder().addCredentialOption(option).build(),
        )

    try {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()
        handleCredential(request(googleIdOption).credential, onGoogleIdToken, onError)
    } catch (_: GetCredentialCancellationException) {
        onCancelled()
    } catch (_: NoCredentialException) {
        try {
            val fallback = GetSignInWithGoogleOption.Builder(webClientId).build()
            handleCredential(request(fallback).credential, onGoogleIdToken, onError)
        } catch (_: GetCredentialCancellationException) {
            onCancelled()
        } catch (_: NoCredentialException) {
            onError("No Google account found on this device. Add a Gmail account in Android Settings and try again.")
        } catch (error: Exception) {
            onError(error.message ?: "Google Sign-In failed.")
        }
    } catch (error: GetCredentialException) {
        try {
            val fallback = GetSignInWithGoogleOption.Builder(webClientId).build()
            handleCredential(request(fallback).credential, onGoogleIdToken, onError)
        } catch (_: GetCredentialCancellationException) {
            onCancelled()
        } catch (fallbackError: Exception) {
            onError(fallbackError.message ?: error.message ?: "Google Sign-In failed.")
        }
    } catch (error: Exception) {
        onError(error.message ?: "Google Sign-In failed.")
    }
}

private fun handleCredential(
    credential: androidx.credentials.Credential,
    onGoogleIdToken: (String) -> Unit,
    onError: (String) -> Unit,
) {
    if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
        val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
        onGoogleIdToken(googleCred.idToken)
    } else {
        onError("Unexpected credential type returned by Google Sign-In.")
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
