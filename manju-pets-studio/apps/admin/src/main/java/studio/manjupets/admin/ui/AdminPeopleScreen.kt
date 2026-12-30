package studio.manjupets.admin.ui

import studio.manjupets.ui.formatScheduleFriendly
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.model.StaffJobRole
import studio.manjupets.model.StaffProfile
import studio.manjupets.model.WalkerApplication
import studio.manjupets.model.WalkerApplicationStatus
import studio.manjupets.model.WalkerDeposit
import studio.manjupets.model.displayLabel
import studio.manjupets.ui.StudioDarkHeroCard
import studio.manjupets.ui.StudioLoadingBlock
import studio.manjupets.ui.StudioScrollScreen
import studio.manjupets.ui.StudioSectionHeader
import studio.manjupets.ui.StudioStateMessage
import studio.manjupets.ui.StudioStatusPill
import studio.manjupets.ui.StudioSurfaceCard
import studio.manjupets.ui.formatCurrencyMinorUnits
import studio.manjupets.ui.theme.CreamMuted
import studio.manjupets.ui.theme.Gold
import studio.manjupets.ui.theme.InkSoft

private enum class PeopleTab(val label: String) {
    APPLICATIONS("Applications"),
    STAFF("Staff"),
    CUSTOMERS("Customers"),
}

@Composable
fun AdminPeopleScreen(
    onOpenCustomer: (String) -> Unit,
    onOpenStaffAssignments: (String, String) -> Unit,
    viewModel: AdminPeopleViewModel = hiltViewModel(),
) {
    val state by viewModel.people.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(PeopleTab.APPLICATIONS) }

    when (val current = state) {
        AdminLoadState.Loading -> StudioLoadingBlock("Loading staff and customers...")
        is AdminLoadState.Empty -> StudioStateMessage("People", current.message, "Refresh", viewModel::refresh)
        is AdminLoadState.Failed -> StudioStateMessage("Could not load people", current.message, "Retry", viewModel::refresh)
        is AdminLoadState.Ready -> {
            val data = current.value
            StudioScrollScreen {
                StudioSectionHeader("People Management")
                notice?.let { msg ->
                    StudioSurfaceCard {
                        Text(msg, color = Gold)
                        OutlinedButton(onClick = viewModel::clearNotice) { Text("Dismiss") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    PeopleTab.entries.forEach { item ->
                        FilterChip(
                            selected = tab == item,
                            onClick = { tab = item },
                            label = {
                                val count = when (item) {
                                    PeopleTab.APPLICATIONS -> data.walkerApplications.size
                                    PeopleTab.STAFF -> data.staff.size
                                    PeopleTab.CUSTOMERS -> data.customers.size
                                }
                                Text("${item.label} ($count)")
                            },
                        )
                    }
                }

                if (tab == PeopleTab.APPLICATIONS) {
                    WalkerApplicationsSection(
                        applications = data.walkerApplications,
                        busy = busy,
                        onApprove = { uid -> viewModel.reviewWalkerApplication(uid, true, "") },
                        onReject = { uid, note -> viewModel.reviewWalkerApplication(uid, false, note) },
                        onMarkPaid = viewModel::markWalkerDepositReceived,
                    )
                } else if (tab == PeopleTab.STAFF) {
                    StaffManagementSection(
                        staff = data.staff,
                        invites = data.invites,
                        busy = busy,
                        onInvite = viewModel::inviteStaff,
                        onSaveStaff = viewModel::saveStaffProfile,
                        onSetEnabled = viewModel::setStaffEnabled,
                        onOpenAssignments = onOpenStaffAssignments,
                    )
                } else {
                    if (data.customers.isEmpty()) {
                        StudioSurfaceCard {
                            Text("No customer accounts have registered yet.", color = InkSoft)
                        }
                    } else {
                        data.customers.forEach { customer ->
                            StudioSurfaceCard {
                                Text(customer.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(customer.email, style = MaterialTheme.typography.bodySmall, color = InkSoft)
                                if (customer.phone.isNotBlank()) {
                                    Text(customer.phone, style = MaterialTheme.typography.bodySmall, color = InkSoft)
                                }
                                OutlinedButton(onClick = { onOpenCustomer(customer.uid) }) {
                                    Text("View Profile, Pets & History")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffManagementSection(
    staff: List<StaffProfile>,
    invites: List<studio.manjupets.model.StaffInviteRecord>,
    busy: Boolean,
    onInvite: (String, StaffJobRole) -> Unit,
    onSaveStaff: (StaffProfile) -> Unit,
    onSetEnabled: (String, Boolean) -> Unit,
    onOpenAssignments: (String, String) -> Unit,
) {
    var inviteEmail by remember { mutableStateOf("") }
    var inviteRole by remember { mutableStateOf(StaffJobRole.GROOMER) }

    var editing by remember { mutableStateOf<StaffProfile?>(null) }
    var editName by remember { mutableStateOf("") }
    var editPhone by remember { mutableStateOf("") }
    var editAvailability by remember { mutableStateOf("") }
    var editRole by remember { mutableStateOf(StaffJobRole.GROOMER) }

    StudioSurfaceCard {
        StudioSectionHeader("Invite New Staff")
        OutlinedTextField(
            value = inviteEmail,
            onValueChange = { inviteEmail = it },
            label = { Text("Staff email") },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StaffJobRole.entries.forEach { role ->
                FilterChip(
                    selected = inviteRole == role,
                    onClick = { inviteRole = role },
                    label = { Text(role.name, maxLines = 1, softWrap = false) },
                )
            }
        }
        Button(
            onClick = {
                onInvite(inviteEmail, inviteRole)
                inviteEmail = ""
            },
            enabled = !busy && inviteEmail.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Send Staff Invite") }
    }

    editing?.let { target ->
        StudioSurfaceCard {
            StudioSectionHeader("Edit Staff: ${target.email}")
            OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Display name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = editPhone, onValueChange = { editPhone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = editAvailability, onValueChange = { editAvailability = it }, label = { Text("Availability note") }, modifier = Modifier.fillMaxWidth())
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StaffJobRole.entries.forEach { role ->
                    FilterChip(selected = editRole == role, onClick = { editRole = role }, label = { Text(role.name, maxLines = 1, softWrap = false) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        onSaveStaff(
                            target.copy(
                                displayName = editName,
                                phone = editPhone,
                                availabilityNote = editAvailability,
                                staffRole = editRole,
                            ),
                        )
                        editing = null
                    },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) { Text("Save") }
                OutlinedButton(onClick = { editing = null }, modifier = Modifier.weight(1f)) { Text("Cancel") }
            }
        }
    }

    StudioSectionHeader("Active & Disabled Staff", trailing = "${staff.size}")
    if (staff.isEmpty()) {
        StudioSurfaceCard {
            Text("No staff have activated accounts yet.", color = InkSoft)
        }
    } else {
        staff.forEach { member ->
            StudioSurfaceCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(member.displayName, style = MaterialTheme.typography.titleMedium)
                    StudioStatusPill(if (member.active) "Active" else "Disabled", highlighted = member.active)
                }
                Text("${member.staffRole.name} · ${member.email}", style = MaterialTheme.typography.bodySmall, color = Gold)
                if (member.availabilityNote.isNotBlank()) {
                    Text("Availability: ${member.availabilityNote}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            editing = member
                            editName = member.displayName
                            editPhone = member.phone
                            editAvailability = member.availabilityNote
                            editRole = member.staffRole
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Edit") }
                    OutlinedButton(
                        onClick = { onSetEnabled(member.uid, !member.active) },
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                    ) { Text(if (member.active) "Disable" else "Enable") }
                }
                Button(
                    onClick = { onOpenAssignments(member.uid, member.displayName) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("View Assigned Bookings") }
            }
        }
    }

    if (invites.isNotEmpty()) {
        StudioSectionHeader("Staff Invitations", trailing = "${invites.size}")
        StudioSurfaceCard {
            invites.forEachIndexed { idx, invite ->
                if (idx > 0) HorizontalDivider(color = CreamMuted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${invite.email} (${invite.staffRole.name})", style = MaterialTheme.typography.bodyMedium)
                    StudioStatusPill(if (invite.claimed) "Claimed" else "Pending", highlighted = !invite.claimed)
                }
            }
        }
    }
}

@Composable
fun AdminCustomerDetailScreen(
    customerId: String,
    onBack: () -> Unit,
    onOpenBooking: (String) -> Unit,
    viewModel: AdminPeopleViewModel = hiltViewModel(),
) {
    LaunchedEffect(customerId) { viewModel.loadCustomerDetail(customerId) }
    val state by viewModel.customerDetail.collectAsStateWithLifecycle()

    when (val current = state) {
        AdminLoadState.Loading -> StudioLoadingBlock("Loading customer profile...")
        is AdminLoadState.Empty -> StudioStateMessage("Customer", current.message, "Back", onBack)
        is AdminLoadState.Failed -> StudioStateMessage("Customer unavailable", current.message, "Retry") {
            viewModel.loadCustomerDetail(customerId)
        }
        is AdminLoadState.Ready -> {
            val detail = current.value
            StudioScrollScreen {
                OutlinedButton(onClick = onBack) { Text("Back to People") }
                StudioDarkHeroCard(
                    badge = "CUSTOMER PROFILE",
                    title = detail.customer.displayName,
                    subtitle = detail.customer.email.ifBlank { detail.customer.uid },
                )

                StudioSectionHeader("Pets", trailing = "${detail.pets.size}")
                if (detail.pets.isEmpty()) {
                    StudioSurfaceCard { Text("No pets added yet.", color = InkSoft) }
                } else {
                    detail.pets.forEach { pet ->
                        StudioSurfaceCard {
                            Text("${pet.name} · ${pet.petType.name}", style = MaterialTheme.typography.titleSmall)
                            Text("Breed: ${pet.breed} · Age: ${pet.ageYears} yrs", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                            if (pet.vaccinationNotes.isNotBlank()) {
                                Text("Vaccination: ${pet.vaccinationNotes}", style = MaterialTheme.typography.bodySmall, color = Gold)
                            }
                        }
                    }
                }

                StudioSectionHeader("Saved Addresses", trailing = "${detail.addresses.size}")
                if (detail.addresses.isEmpty()) {
                    StudioSurfaceCard { Text("No saved addresses.", color = InkSoft) }
                } else {
                    detail.addresses.forEach { addr ->
                        StudioSurfaceCard {
                            Text(addr.label.ifBlank { "Address" }, style = MaterialTheme.typography.titleSmall)
                            Text(addr.summary(), style = MaterialTheme.typography.bodySmall, color = InkSoft)
                        }
                    }
                }

                StudioSectionHeader("Booking History", trailing = "${detail.bookings.size}")
                if (detail.bookings.isEmpty()) {
                    StudioSurfaceCard { Text("No bookings yet.", color = InkSoft) }
                } else {
                    detail.bookings.forEach { booking ->
                        StudioSurfaceCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(booking.serviceName, style = MaterialTheme.typography.titleSmall)
                                StudioStatusPill(booking.status.displayLabel())
                            }
                            Text("${formatScheduleFriendly(booking.scheduledDate, booking.scheduledStart)} · ${booking.petName}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(formatCurrencyMinorUnits(booking.amountMinorUnits, booking.currencyCode), color = Gold)
                                OutlinedButton(onClick = { onOpenBooking(booking.id) }) { Text("Open") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminStaffAssignmentsScreen(
    staffUid: String,
    staffName: String,
    onBack: () -> Unit,
    onOpenBooking: (String) -> Unit,
    viewModel: AdminPeopleViewModel = hiltViewModel(),
) {
    LaunchedEffect(staffUid) { viewModel.loadStaffAssignments(staffUid) }
    val state by viewModel.staffAssignments.collectAsStateWithLifecycle()

    StudioScrollScreen {
        OutlinedButton(onClick = onBack) { Text("Back to People") }
        StudioDarkHeroCard(
            badge = "STAFF SCHEDULE",
            title = staffName.ifBlank { "Staff Member" },
            subtitle = "Assigned jobs visible to this employee.",
        )

        when (val current = state) {
            AdminLoadState.Loading -> StudioLoadingBlock("Loading assignments...")
            is AdminLoadState.Empty -> StudioSurfaceCard { Text(current.message, color = InkSoft) }
            is AdminLoadState.Failed -> StudioSurfaceCard { Text(current.message, color = InkSoft) }
            is AdminLoadState.Ready -> {
                current.value.forEach { item ->
                    StudioSurfaceCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.serviceName, style = MaterialTheme.typography.titleMedium)
                            StudioStatusPill(item.assignmentStatus.name, highlighted = true)
                        }
                        Text("${formatScheduleFriendly(item.scheduledDate, item.scheduledStart)} · Booking ${item.bookingStatus.displayLabel()}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                        Text("Pet: ${item.petName} (${item.breed}) · ${item.addressSummary}", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { onOpenBooking(item.bookingId) }) { Text("Open Booking") }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalkerApplicationsSection(
    applications: List<WalkerApplication>,
    busy: Boolean,
    onApprove: (String) -> Unit,
    onReject: (String, String) -> Unit,
    onMarkPaid: (String) -> Unit,
) {
    val context = LocalContext.current
    StudioSectionHeader("Walker applications", "${applications.count { it.status == WalkerApplicationStatus.PENDING }} pending")
    if (applications.isEmpty()) {
        StudioSurfaceCard {
            Text("No walker registration requests yet.", color = InkSoft)
        }
        return
    }
    applications.forEach { application ->
        var rejectNote by remember(application.uid) { mutableStateOf("") }
        StudioSurfaceCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(application.fullName.ifBlank { application.email }, style = MaterialTheme.typography.titleMedium)
                StudioStatusPill(application.status.displayLabel(), highlighted = application.status == WalkerApplicationStatus.PENDING)
            }
            Text(application.email, style = MaterialTheme.typography.bodySmall, color = InkSoft)
            Text("DOB: ${application.dateOfBirth} · ${application.mobileNumber}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            Text(application.address, style = MaterialTheme.typography.bodySmall)
            if (application.aadhaarPhotoUrl.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(application.aadhaarPhotoUrl)))
                    },
                ) { Text("View Aadhaar photo") }
            }
            if (application.reviewNote.isNotBlank()) {
                Text(application.reviewNote, color = InkSoft)
            }
            when (application.status) {
                WalkerApplicationStatus.PENDING -> {
                    OutlinedTextField(
                        value = rejectNote,
                        onValueChange = { rejectNote = it },
                        label = { Text("Rejection note") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onApprove(application.uid) },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                        ) { Text("Approve") }
                        studio.manjupets.ui.StudioOutlinedButton(
                            danger = true,
                            onClick = { onReject(application.uid, rejectNote.ifBlank { "Please update your details and apply again." }) },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                        ) { Text("Reject") }
                    }
                }
                WalkerApplicationStatus.APPROVED -> {
                    Text("Approved. The walker can now pay the refundable ${WalkerDeposit.DISPLAY_AMOUNT} deposit.", color = Gold)
                    OutlinedButton(
                        onClick = { onMarkPaid(application.uid) },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Mark deposit received") }
                }
                WalkerApplicationStatus.PAID -> Text("Deposit received. Walker account is active.", color = Gold)
                WalkerApplicationStatus.REJECTED -> Text("Rejected. The walker can submit a new request.", color = InkSoft)
            }
        }
    }
}
