package studio.manjupets.admin.ui

import studio.manjupets.ui.formatScheduleFriendly
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.model.AppRole
import studio.manjupets.model.BookingLifecycle
import studio.manjupets.model.BookingPaymentStatus
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.PaymentEligibility
import studio.manjupets.model.displayLabel
import studio.manjupets.ui.LiveWalkSummaryCard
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

@Composable
fun AdminBookingDetailScreen(
    bookingId: String,
    onBack: () -> Unit,
    viewModel: AdminBookingsViewModel = hiltViewModel(),
) {
    LaunchedEffect(bookingId) { viewModel.loadDetail(bookingId) }
    val state by viewModel.detail.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val walkSession by remember(bookingId) { viewModel.observeWalk(bookingId) }
        .collectAsStateWithLifecycle(initialValue = null)

    var statusReason by remember { mutableStateOf("") }
    var selectedStaffId by remember { mutableStateOf("") }
    var assignmentNotes by remember { mutableStateOf("") }
    var selectedSlotId by remember { mutableStateOf("") }
    var rescheduleReason by remember { mutableStateOf("") }
    var paymentReference by remember { mutableStateOf("") }

    when (val current = state) {
        AdminLoadState.Loading -> StudioLoadingBlock("Loading booking details...")
        is AdminLoadState.Empty -> StudioStateMessage("Booking", current.message, "Back", onBack)
        is AdminLoadState.Failed -> StudioStateMessage("Booking unavailable", current.message, "Retry") {
            viewModel.loadDetail(bookingId)
        }
        is AdminLoadState.Ready -> {
            val detail = current.value
            val booking = detail.booking
            val nextStatuses = BookingLifecycle.allowedNextStatuses(booking.status, AppRole.ADMIN)
            val eligibleSlots = detail.activeSlots.filter {
                it.id != booking.slotId && (it.serviceId.isBlank() || it.serviceId == booking.serviceId)
            }

            StudioScrollScreen {
                OutlinedButton(onClick = onBack) { Text("Back to Bookings") }

                notice?.let { msg ->
                    StudioSurfaceCard {
                        Text(msg, style = MaterialTheme.typography.bodyMedium, color = Gold)
                        OutlinedButton(onClick = viewModel::clearNotice) { Text("Dismiss") }
                    }
                }

                StudioDarkHeroCard(
                    badge = "BOOKING ${studio.manjupets.ui.formatBookingRef(booking.id)}",
                    title = booking.serviceName,
                    subtitle = "${formatScheduleFriendly(booking.scheduledDate, booking.scheduledStart)} · ${booking.status.displayLabel()}",
                ) {
                    Text(
                        formatCurrencyMinorUnits(booking.amountMinorUnits, booking.currencyCode),
                        style = MaterialTheme.typography.titleMedium,
                        color = Gold,
                    )
                }

                StudioSurfaceCard {
                    StudioSectionHeader("Customer, Pet & Location")
                    Text("Customer ID: ${booking.customerId}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                    if (booking.customerName.isNotBlank()) {
                        Text("Customer: ${booking.customerName}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text("Pet: ${booking.petName} (${studio.manjupets.ui.formatStatusLabel(booking.petType)}, ${booking.breed})", style = MaterialTheme.typography.bodyMedium)
                    if (booking.packageName.isNotBlank()) {
                        Text("Package: ${booking.packageName}", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (booking.addonNames.isNotEmpty()) {
                        Text("Add-ons: ${booking.addonNames.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text("Address: ${booking.addressSummary}", style = MaterialTheme.typography.bodyMedium)
                    if (booking.specialInstructions.isNotBlank()) {
                        Text("Special instructions: ${booking.specialInstructions}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                    }
                    Text("Payment method: ${booking.paymentMethod.ifBlank { "Not selected" }}", style = MaterialTheme.typography.bodyMedium)
                    Text("Payment status: ${studio.manjupets.ui.formatStatusLabel(booking.paymentStatus)}", style = MaterialTheme.typography.bodyMedium)
                    if (booking.paymentReference.isNotBlank()) {
                        Text("Payment reference: ${booking.paymentReference}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                    }
                }

                if (booking.status == BookingStatus.REQUESTED ||
                    booking.status == BookingStatus.UNDER_REVIEW ||
                    booking.status == BookingStatus.APPROVED
                ) {
                    val online = booking.paymentMethod == "UPI" || booking.paymentMethod == "CARD"
                    StudioSurfaceCard {
                        StudioSectionHeader("Review request")
                        Text(
                            if (online) {
                                "Customer chose ${booking.paymentMethod}. Accept to send payment to the customer app, or reject the request."
                            } else {
                                "Customer chose cash. Accept to confirm the booking, or reject the request."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSoft,
                        )
                        OutlinedTextField(
                            value = statusReason,
                            onValueChange = { statusReason = it },
                            label = { Text("Reason (required to reject)") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = { viewModel.reviewRequest(booking.id, true, statusReason, booking.paymentMethod) },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (online) "Accept and send payment" else "Accept and confirm")
                        }
                        studio.manjupets.ui.StudioOutlinedButton(
                            danger = true,
                            onClick = { viewModel.reviewRequest(booking.id, false, statusReason, booking.paymentMethod) },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Reject")
                        }
                    }
                }

                StudioSurfaceCard {
                    StudioSectionHeader("Lifecycle Transitions")
                    Text(
                        "Current state: ${booking.status.displayLabel()}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft,
                    )
                    if (nextStatuses.isEmpty()) {
                        Text("No further status changes are available.", color = InkSoft)
                    } else {
                        OutlinedTextField(
                            value = statusReason,
                            onValueChange = { statusReason = it },
                            label = { Text("Reason / note (required for reject, cancel, refund)") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        nextStatuses.filterNot {
                            booking.status in setOf(BookingStatus.REQUESTED, BookingStatus.UNDER_REVIEW, BookingStatus.APPROVED) &&
                                it in setOf(BookingStatus.REJECTED, BookingStatus.CONFIRMED, BookingStatus.APPROVED, BookingStatus.ASSIGNED)
                        }.forEach { target ->
                            if (target in setOf(BookingStatus.CANCELLED, BookingStatus.REJECTED, BookingStatus.REFUNDED)) {
                                OutlinedButton(
                                    onClick = { viewModel.transitionStatus(booking.id, target, statusReason) },
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth(),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, studio.manjupets.ui.theme.Danger),
                                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                                        contentColor = studio.manjupets.ui.theme.Danger,
                                    ),
                                ) {
                                    Text("Move to ${target.displayLabel()}")
                                }
                            } else {
                                Button(
                                    onClick = { viewModel.transitionStatus(booking.id, target, statusReason) },
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Move to ${target.displayLabel()}")
                                }
                            }
                        }
                    }
                }

                if (BookingLifecycle.canAssignStaff(booking.status)) {
                    StudioSurfaceCard {
                        StudioSectionHeader("Assign walker")
                        detail.assignment?.let { existing ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Currently assigned: ${existing.staffName}", style = MaterialTheme.typography.bodyMedium)
                                StudioStatusPill(existing.assignmentStatus.name, highlighted = true)
                            }
                        }
                        if (detail.activeStaff.isEmpty()) {
                            Text("No active staff accounts available. Invite and activate staff in the People tab.", color = InkSoft)
                        } else {
                            detail.activeStaff.forEach { staff ->
                                FilterChip(
                                    selected = selectedStaffId == staff.uid,
                                    onClick = { selectedStaffId = staff.uid },
                                    label = { Text("${staff.displayName} · ${studio.manjupets.ui.formatStatusLabel(staff.staffRole.name)}") },
                                )
                            }
                            OutlinedTextField(
                                value = assignmentNotes,
                                onValueChange = { assignmentNotes = it },
                                label = { Text("Staff instructions (optional)") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = { viewModel.assignStaff(booking.id, selectedStaffId, assignmentNotes) },
                                enabled = !busy && selectedStaffId.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Assign walker")
                            }
                        }
                    }
                }

                if (BookingLifecycle.canReschedule(booking.status)) {
                    StudioSurfaceCard {
                        StudioSectionHeader("Reschedule Slot")
                        if (eligibleSlots.isEmpty()) {
                            Text("No other active slots published for this service.", color = InkSoft)
                        } else {
                            eligibleSlots.take(10).forEach { slot ->
                                FilterChip(
                                    selected = selectedSlotId == slot.id,
                                    onClick = { selectedSlotId = slot.id },
                                    label = { Text(studio.manjupets.ui.formatSlotFriendly(slot.date, slot.startTime, slot.endTime)) },
                                )
                            }
                            OutlinedTextField(
                                value = rescheduleReason,
                                onValueChange = { rescheduleReason = it },
                                label = { Text("Reschedule reason") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(
                                onClick = { viewModel.reschedule(booking.id, selectedSlotId, rescheduleReason) },
                                enabled = !busy && selectedSlotId.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Apply New Slot")
                            }
                        }
                    }
                }

                walkSession?.let { session ->
                    LiveWalkSummaryCard(session = session)
                }

                if (PaymentEligibility.bookingPickedByAdmin(booking.status) || booking.paymentStatus == BookingPaymentStatus.PAID.name) {
                    StudioSurfaceCard {
                        StudioSectionHeader("Customer payment")
                        Text(
                            "Customer chose ${booking.paymentMethod.ifBlank { "a payment method" }}. Payment opens after this booking is confirmed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSoft,
                        )
                        if (PaymentEligibility.canAdminCharge(booking) && booking.paymentStatus == BookingPaymentStatus.UNPAID.name) {
                            Button(
                                onClick = { viewModel.requestCharge(booking.id) },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Charge customer") }
                        }
                        if (booking.paymentStatus != BookingPaymentStatus.PAID.name) {
                            if (booking.paymentMethod == "CASH" || booking.paymentStatus == BookingPaymentStatus.SUBMITTED.name) {
                                OutlinedTextField(
                                    value = paymentReference,
                                    onValueChange = { paymentReference = it },
                                    label = { Text("Cash note or submitted UPI reference") },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = { viewModel.markPaymentReceived(booking.id, paymentReference) },
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("Mark payment received") }
                            } else {
                                Text("Waiting for the customer to complete payment.", color = InkSoft)
                            }
                        } else {
                            Text("Payment received.", color = Gold)
                        }
                    }
                }

                StudioSurfaceCard {
                    StudioSectionHeader("Status History", trailing = "${detail.history.size} events")
                    if (detail.history.isEmpty()) {
                        Text("No status history recorded yet.", color = InkSoft)
                    } else {
                        detail.history.forEachIndexed { idx, entry ->
                            if (idx > 0) HorizontalDivider(color = CreamMuted)
                            val transition = if (entry.previousStatus.isBlank()) {
                                entry.newStatus
                            } else {
                                "${entry.previousStatus} → ${entry.newStatus}"
                            }
                            Text(transition, style = MaterialTheme.typography.titleSmall)
                            if (entry.reason.isNotBlank()) {
                                Text(entry.reason, style = MaterialTheme.typography.bodySmall, color = InkSoft)
                            }
                            Text("Actor: ${entry.changedBy}", style = MaterialTheme.typography.labelSmall, color = Gold)
                        }
                    }
                }
            }
        }
    }
}
