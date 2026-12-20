package studio.manjupets.auth.ui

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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.auth.SessionState
import studio.manjupets.auth.SessionViewModel
import studio.manjupets.model.AppRole
import studio.manjupets.model.UserProfile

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
            "Firebase is not configured for this build. Add google-services.json and enable Email/Password sign-in. This screen does not simulate a login.",
        )
        SessionState.SignedOut -> LoginForm(
            appName = appName,
            expectedRole = expectedRole,
            allowCustomerSignUp = allowCustomerSignUp,
            allowStaffActivation = allowStaffActivation,
            busy = busy,
            message = message,
            onSignIn = viewModel::signIn,
            onSignUp = viewModel::signUpCustomer,
            onActivateStaff = viewModel::activateInvitedStaff,
        )
        is SessionState.Denied -> Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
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
private fun LoginForm(
    appName: String,
    expectedRole: AppRole,
    allowCustomerSignUp: Boolean,
    allowStaffActivation: Boolean,
    busy: Boolean,
    message: String?,
    onSignIn: (String, String) -> Unit,
    onSignUp: (String, String, String) -> Unit,
    onActivateStaff: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("signin") }

    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(appName, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            when (expectedRole) {
                AppRole.CUSTOMER -> "Customer sign-in"
                AppRole.STAFF -> "Staff sign-in. Only admin-invited accounts can enter."
                AppRole.ADMIN -> "Admin sign-in"
            },
        )
        Spacer(Modifier.height(16.dp))
        if (mode == "signup") {
            OutlinedTextField(name, { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            password,
            { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        if (message != null) {
            Spacer(Modifier.height(8.dp))
            Text(message, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                when (mode) {
                    "signup" -> onSignUp(name, email, password)
                    "activate" -> onActivateStaff(email, password)
                    else -> onSignIn(email, password)
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                when (mode) {
                    "signup" -> "Create customer account"
                    "activate" -> "Activate invited staff account"
                    else -> "Sign in"
                },
            )
        }
        if (allowCustomerSignUp) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { mode = if (mode == "signup") "signin" else "signup" },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (mode == "signup") "Have an account? Sign in" else "Create a customer account") }
        }
        if (allowStaffActivation) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { mode = if (mode == "activate") "signin" else "activate" },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (mode == "activate") "Already activated? Sign in" else "Activate an admin invite") }
        }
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
