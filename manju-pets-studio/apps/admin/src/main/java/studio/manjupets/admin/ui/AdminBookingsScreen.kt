package studio.manjupets.admin.ui

import studio.manjupets.ui.theme.Ink
import studio.manjupets.ui.theme.Hairline
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import studio.manjupets.ui.formatScheduleFriendly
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
                            label = { Text(item.label, maxLines = 1, softWrap = false) },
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
                                "${formatScheduleFriendly(booking.scheduledDate, booking.scheduledStart)} · #${booking.id.take(8).uppercase()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSoft,
                            )
                            Text(
                                "Pet: ${booking.petName} (${studio.manjupets.ui.formatStatusLabel(booking.petType)}, ${booking.breed})",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (booking.assignedStaffName.isNotBlank()) {
                                Text(
                                    "Staff: ${booking.assignedStaffName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSoft,
                                )
                            }
                            HorizontalDivider(Modifier.padding(top = 4.dp), color = Hairline)
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    formatCurrencyMinorUnits(booking.amountMinorUnits, booking.currencyCode),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Ink,
                                )
                                Button(
                                    onClick = { onOpenBooking(booking.id) },
                                    modifier = Modifier.height(40.dp),
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                ) {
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
