package studio.manjupets.staff.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.model.UserProfile
import studio.manjupets.model.WalkerApplication
import studio.manjupets.model.WalkerApplicationStatus
import studio.manjupets.model.WalkerDeposit
import studio.manjupets.model.displayLabel
import studio.manjupets.ui.StudioLoadingBlock
import studio.manjupets.ui.StudioStateMessage
import studio.manjupets.ui.StudioStatusPill
import studio.manjupets.ui.theme.Gold
import studio.manjupets.ui.theme.InkSoft
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun WalkerOnboardingRoot(
    profile: UserProfile,
    onActivated: () -> Unit,
    onSignOut: () -> Unit,
    viewModel: WalkerOnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val checkout by viewModel.checkout.collectAsStateWithLifecycle()
    val activated by viewModel.activated.collectAsStateWithLifecycle()

    LaunchedEffect(profile.uid) { viewModel.start(profile) }
    LaunchedEffect(activated) { if (activated) onActivated() }
    LaunchedEffect(checkout) {
        checkout?.let { order ->
            viewModel.consumeCheckout()
            StaffRazorpayCheckoutHost.open(order)
        }
    }
    LaunchedEffect(Unit) {
        StaffRazorpayCheckoutHost.onVerifiedNeeded = { orderId, paymentId, signature ->
            viewModel.verifyDeposit(orderId, paymentId, signature)
        }
        StaffRazorpayCheckoutHost.onFailed = viewModel::reportPaymentError
    }
    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        when (val current = state) {
            WalkerOnboardingState.Loading -> StudioLoadingBlock("Loading walker registration...")
            is WalkerOnboardingState.Failed -> StudioStateMessage(
                "Could not load registration",
                current.message,
                "Retry",
                viewModel::refresh,
            )
            is WalkerOnboardingState.Form -> WalkerApplicationForm(
                profile = profile,
                previous = current.application,
                busy = busy,
                message = message,
                onSubmit = viewModel::submit,
                onSignOut = onSignOut,
            )
            is WalkerOnboardingState.Status -> WalkerApplicationStatusScreen(
                application = current.application,
                busy = busy,
                message = message,
                onPay = viewModel::startDepositPayment,
                onSkipPay = viewModel::skipDepositForTesting,
                onRefresh = viewModel::refresh,
                onActivated = onActivated,
                onSignOut = onSignOut,
            )
        }
    }
}

@Composable
private fun WalkerApplicationForm(
    profile: UserProfile,
    previous: WalkerApplication?,
    busy: Boolean,
    message: String?,
    onSubmit: (String, String, String, String, String) -> Unit,
    onSignOut: () -> Unit,
) {
    var fullName by remember { mutableStateOf(previous?.fullName ?: profile.displayName) }
    var dateOfBirth by remember { mutableStateOf(previous?.dateOfBirth.orEmpty()) }
    var mobileNumber by remember { mutableStateOf(previous?.mobileNumber.orEmpty()) }
    var address by remember { mutableStateOf(previous?.address.orEmpty()) }
    var aadhaarUri by remember { mutableStateOf("") }
    var showDobPicker by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        aadhaarUri = uri?.toString().orEmpty()
    }

    CaptainScreen {
        CaptainHero(
            eyebrow = "Pet Captain",
            title = "Join as a walker",
            subtitle = "Share your details and Aadhaar. The refundable ${WalkerDeposit.DISPLAY_AMOUNT} deposit opens after approval.",
        )
        CaptainStepPips(current = 0)
        if (previous?.status == WalkerApplicationStatus.REJECTED) {
            CaptainCard {
                Text("Request needs an update", style = MaterialTheme.typography.titleMedium)
                Text(previous.reviewNote.ifBlank { "Update your details and send the request again." }, color = InkSoft)
            }
        }
        CaptainCard {
            Text("Your details", style = MaterialTheme.typography.titleMedium)
            CaptainField(
                value = fullName,
                onValueChange = { fullName = it },
                label = "Full name",
                placeholder = "As on Aadhaar",
                leadingIcon = Icons.Outlined.Person,
            )
            CaptainChoiceRow(
                title = if (dateOfBirth.isBlank()) "Date of birth" else dateOfBirth,
                subtitle = "Walkers must be 18 or older",
                icon = Icons.Outlined.Cake,
                selected = dateOfBirth.isNotBlank(),
                onClick = { showDobPicker = true },
            )
            CaptainField(
                value = mobileNumber,
                onValueChange = { mobileNumber = it },
                label = "Mobile number",
                placeholder = "10-digit number",
                keyboardType = KeyboardType.Phone,
                leadingIcon = Icons.Outlined.Call,
            )
            CaptainField(
                value = address,
                onValueChange = { address = it },
                label = "Address",
                placeholder = "House, street, area, city",
                singleLine = false,
                minLines = 3,
                leadingIcon = Icons.Outlined.Home,
            )
        }
        CaptainCard {
            Text("Aadhaar verification", style = MaterialTheme.typography.titleMedium)
            CaptainChoiceRow(
                title = if (aadhaarUri.isBlank()) "Add Aadhaar card photo" else "Aadhaar photo selected",
                subtitle = "Used only to verify your walker request",
                icon = Icons.Outlined.Badge,
                selected = aadhaarUri.isNotBlank(),
                onClick = { photoPicker.launch("image/*") },
            )
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        CaptainPrimaryButton(
            text = if (busy) "Sending request..." else "Send request",
            onClick = { onSubmit(fullName, dateOfBirth, mobileNumber, address, aadhaarUri) },
            enabled = !busy,
        )
        CaptainSecondaryButton(text = "Sign out", onClick = onSignOut)
    }

    if (showDobPicker) {
        WalkerDobDialog(
            selectedDate = dateOfBirth,
            onDismiss = { showDobPicker = false },
            onConfirm = {
                dateOfBirth = it
                showDobPicker = false
            },
        )
    }
}

@Composable
private fun WalkerApplicationStatusScreen(
    application: WalkerApplication,
    busy: Boolean,
    message: String?,
    onPay: () -> Unit,
    onSkipPay: () -> Unit,
    onRefresh: () -> Unit,
    onActivated: () -> Unit,
    onSignOut: () -> Unit,
) {
    CaptainScreen {
        CaptainHero(
            eyebrow = "Pet Captain",
            title = application.fullName.ifBlank { "Walker request" },
            subtitle = application.status.displayLabel(),
        )
        CaptainStepPips(
            current = when (application.status) {
                WalkerApplicationStatus.PENDING -> 1
                WalkerApplicationStatus.APPROVED -> 2
                WalkerApplicationStatus.PAID -> 2
                WalkerApplicationStatus.REJECTED -> 0
            },
        )
        CaptainCard {
            StudioStatusPill(application.status.displayLabel(), highlighted = true)
            CaptainJobMeta(Icons.Outlined.Call, application.mobileNumber)
            CaptainJobMeta(Icons.Outlined.Cake, application.dateOfBirth)
            CaptainJobMeta(Icons.Outlined.Home, application.address)
            when (application.status) {
                WalkerApplicationStatus.PENDING -> {
                    Text("Your request is under review. Payment opens after approval.", color = InkSoft)
                }
                WalkerApplicationStatus.APPROVED -> {
                    if (studio.manjupets.model.TestFlags.SKIP_PAYMENTS) {
                        Text("Approved. Payment is skipped for this test build.", color = Gold)
                        CaptainPrimaryButton(
                            text = if (busy) "Activating..." else "Continue without payment",
                            onClick = onSkipPay,
                            enabled = !busy,
                        )
                    } else {
                        Text("Approved. Pay the refundable ${WalkerDeposit.DISPLAY_AMOUNT} deposit to start taking walks.", color = Gold)
                        CaptainPrimaryButton(
                            text = if (busy) "Opening payment..." else "Pay refundable ${WalkerDeposit.DISPLAY_AMOUNT}",
                            onClick = onPay,
                            enabled = !busy,
                        )
                    }
                }
                WalkerApplicationStatus.PAID -> {
                    Text("Deposit received. Your walker account is ready.", color = Gold)
                    CaptainPrimaryButton(text = "Continue to jobs", onClick = onActivated)
                }
                WalkerApplicationStatus.REJECTED -> Unit
            }
            if (application.reviewNote.isNotBlank()) {
                Text(application.reviewNote, color = InkSoft)
            }
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            CaptainSecondaryButton(text = "Refresh", onClick = onRefresh, modifier = Modifier.weight(1f))
            CaptainSecondaryButton(text = "Sign out", onClick = onSignOut, modifier = Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WalkerDobDialog(
    selectedDate: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val latest = LocalDate.now().minusYears(18)
    val initial = runCatching { LocalDate.parse(selectedDate) }.getOrDefault(latest)
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val date = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                return !date.isAfter(latest)
            }

            override fun isSelectableYear(year: Int): Boolean = year <= latest.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = datePickerState.selectedDateMillis ?: return@TextButton
                    onConfirm(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString())
                },
                enabled = datePickerState.selectedDateMillis != null,
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = datePickerState, showModeToggle = false)
    }
}
