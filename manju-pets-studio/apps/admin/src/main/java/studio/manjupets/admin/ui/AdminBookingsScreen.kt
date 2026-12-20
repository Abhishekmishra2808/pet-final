package studio.manjupets.admin.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.displayLabel
import studio.manjupets.ui.StudioLoadingBlock
import studio.manjupets.ui.StudioScrollScreen
import studio.manjupets.ui.StudioSectionHeader
import studio.manjupets.ui.StudioStateMessage
import studio.manjupets.ui.StudioStatusPill
import studio.manjupets.ui.StudioSurfaceCard
import studio.manjupets.ui.formatCurrencyMinorUnits
import studio.manjupets.ui.theme.Gold
import studio.manjupets.ui.theme.InkSoft

@Composable
fun AdminBookingsScreen(
    onOpenBooking: (String) -> Unit,
    viewModel: AdminBookingsViewModel = hiltViewModel(),
) {
    val state by viewModel.bookings.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(BookingFilter.ALL) }

    when (val current = state) {
        AdminLoadState.Loading -> StudioLoadingBlock("Loading bookings...")
        is AdminLoadState.Empty -> StudioStateMessage("Bookings", current.message, "Refresh", viewModel::refreshBookings)
        is AdminLoadState.Failed -> StudioStateMessage("Could not load bookings", current.message, "Retry", viewModel::refreshBookings)
        is AdminLoadState.Ready -> {
            val filtered = AdminBookingsViewModel.filterBookings(current.value, filter)
            StudioScrollScreen {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StudioSectionHeader("Booking Management", trailing = "${filtered.size} shown")
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BookingFilter.entries.forEach { item ->
                        FilterChip(
                            selected = filter == item,
                            onClick = { filter = item },
                            label = { Text(item.label) },
                        )
                    }
                }
                OutlinedButton(onClick = viewModel::refreshBookings, modifier = Modifier.fillMaxWidth()) {
                    Text("Refresh Bookings")
                }

                if (filtered.isEmpty()) {
                    StudioSurfaceCard {
                        Text("No bookings match the ${filter.label} filter.", color = InkSoft)
                    }
                } else {
                    filtered.forEach { booking ->
                        StudioSurfaceCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(booking.serviceName, style = MaterialTheme.typography.titleMedium)
                                StudioStatusPill(
                                    text = booking.status.displayLabel(),
                                    highlighted = booking.status == BookingStatus.REQUESTED || booking.status == BookingStatus.ASSIGNED,
                                )
                            }
                            Text(
                                "Booking #${booking.id.take(10)} · ${booking.scheduledDate} at ${booking.scheduledStart}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSoft,
                            )
                            Text(
                                "Pet: ${booking.petName} (${booking.petType}, ${booking.breed})",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (booking.assignedStaffName.isNotBlank()) {
                                Text(
                                    "Assigned staff: ${booking.assignedStaffName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Gold,
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    formatCurrencyMinorUnits(booking.amountMinorUnits, booking.currencyCode),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Gold,
                                )
                                Button(onClick = { onOpenBooking(booking.id) }) {
                                    Text("Manage")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
