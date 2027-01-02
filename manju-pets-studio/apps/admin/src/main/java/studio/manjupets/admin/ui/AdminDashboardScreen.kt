package studio.manjupets.admin.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.model.UserProfile
import studio.manjupets.ui.StudioDarkHeroCard
import studio.manjupets.ui.StudioLoadingBlock
import studio.manjupets.ui.StudioMetricTile
import studio.manjupets.ui.StudioScrollScreen
import studio.manjupets.ui.StudioSectionHeader
import studio.manjupets.ui.StudioStateMessage
import studio.manjupets.ui.StudioSurfaceCard
import studio.manjupets.ui.formatCurrencyMinorUnits
import studio.manjupets.ui.theme.CreamMuted
import studio.manjupets.ui.theme.Gold
import studio.manjupets.ui.theme.InkSoft

@Composable
fun AdminDashboardScreen(
    profile: UserProfile,
    onOpenBookings: () -> Unit,
    onOpenCatalogue: () -> Unit,
    onOpenPeople: () -> Unit,
    onOpenGrowth: () -> Unit,
    onOpenBooking: (String) -> Unit = {},
    viewModel: AdminDashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activeWalks by viewModel.activeWalks.collectAsStateWithLifecycle()
    val walkNotice by viewModel.walkNotice.collectAsStateWithLifecycle()

    when (val current = state) {
        AdminLoadState.Loading -> StudioLoadingBlock("Loading studio metrics...")
        is AdminLoadState.Empty -> StudioStateMessage("Dashboard", current.message, "Refresh", viewModel::refresh)
        is AdminLoadState.Failed -> StudioStateMessage("Dashboard unavailable", current.message, "Retry", viewModel::refresh)
        is AdminLoadState.Ready -> {
            val metrics = current.value
            StudioScrollScreen {
                StudioDarkHeroCard(
                    badge = "MANJU PETS STUDIO",
                    title = "Welcome, ${profile.displayName.ifBlank { "Studio" }}",
                    subtitle = "Today's bookings, customers, and studio activity.",
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = onOpenBookings, modifier = Modifier.weight(1f)) {
                            Text("Review Bookings")
                        }
                        OutlinedButton(
                            onClick = viewModel::refresh,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                        ) {
                            Text("Refresh")
                        }
                    }
                }

                if (activeWalks.isNotEmpty() || walkNotice != null) {
                    StudioSurfaceCard {
                        Text("Ongoing walk", style = MaterialTheme.typography.titleMedium)
                        walkNotice?.let { Text(it, color = InkSoft) }
                        activeWalks.forEach { booking ->
                            Text("${booking.petName} · ${booking.serviceName}", style = MaterialTheme.typography.bodyMedium)
                            Text("Walker: ${booking.assignedStaffName.ifBlank { "Assigned" }}", color = InkSoft)
                            Button(
                                onClick = { onOpenBooking(booking.id) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Open live walk") }
                        }
                    }
                }

                if (metrics.pendingBookings > 0) {
                    StudioSurfaceCard {
                        Text("New booking requests", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${metrics.pendingBookings} request${if (metrics.pendingBookings == 1) "" else "s"} waiting. Reject, or accept to confirm cash bookings and send payment for UPI or card.",
                            color = InkSoft,
                        )
                        Button(onClick = onOpenBookings, modifier = Modifier.fillMaxWidth()) { Text("Review new requests") }
                    }
                }

                StudioSectionHeader("Bookings & Operations")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StudioMetricTile("Total Bookings", metrics.totalBookings.toString(), Modifier.weight(1f), accent = true)
                    StudioMetricTile("Pending Review", metrics.pendingBookings.toString(), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StudioMetricTile("Active / Assigned", metrics.activeBookings.toString(), Modifier.weight(1f))
                    StudioMetricTile("Completed", metrics.completedBookings.toString(), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StudioMetricTile("Customers", metrics.totalCustomers.toString(), Modifier.weight(1f))
                    StudioMetricTile("Active Staff", metrics.activeStaffCount.toString(), Modifier.weight(1f))
                }

                StudioSectionHeader("Revenue Overview", trailing = metrics.currencyCode.ifBlank { "Multi / None" })
                StudioSurfaceCard {
                    Text("Completed Booking Totals", style = MaterialTheme.typography.labelMedium, color = InkSoft)
                    Text(
                        formatCurrencyMinorUnits(metrics.completedRevenueMinorUnits, metrics.currencyCode),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Gold,
                    )
                    HorizontalDivider(color = CreamMuted)
                    Text("Active Pipeline Totals", style = MaterialTheme.typography.labelMedium, color = InkSoft)
                    Text(
                        formatCurrencyMinorUnits(metrics.pipelineRevenueMinorUnits, metrics.currencyCode),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        "Totals are based on booking amounts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft,
                    )
                }

                StudioSectionHeader("Quick Actions")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onOpenCatalogue, modifier = Modifier.weight(1f)) { Text("Catalogue") }
                    OutlinedButton(onClick = onOpenPeople, modifier = Modifier.weight(1f)) { Text("Staff & Customers") }
                }
                OutlinedButton(onClick = onOpenGrowth, modifier = Modifier.fillMaxWidth()) {
                    Text("Payments, Memberships & Coupons")
                }

                StudioSectionHeader("Daily Reports (Recent)")
                if (metrics.dailyReports.isEmpty()) {
                    StudioSurfaceCard {
                        Text("No scheduled bookings recorded yet.", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                    }
                } else {
                    StudioSurfaceCard {
                        metrics.dailyReports.forEachIndexed { index, report ->
                            if (index > 0) HorizontalDivider(color = CreamMuted)
                            ReportRow(
                                period = studio.manjupets.ui.formatDateFriendly(report.period),
                                totalBookings = report.totalBookings,
                                completedBookings = report.completedBookings,
                                value = formatCurrencyMinorUnits(report.revenueMinorUnits, metrics.currencyCode),
                            )
                        }
                    }
                }

                StudioSectionHeader("Monthly Reports")
                if (metrics.monthlyReports.isEmpty()) {
                    StudioSurfaceCard {
                        Text("No monthly data available yet.", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                    }
                } else {
                    StudioSurfaceCard {
                        metrics.monthlyReports.forEachIndexed { index, report ->
                            if (index > 0) HorizontalDivider(color = CreamMuted)
                            ReportRow(
                                period = studio.manjupets.ui.formatMonthFriendly(report.period),
                                totalBookings = report.totalBookings,
                                completedBookings = report.completedBookings,
                                value = formatCurrencyMinorUnits(report.revenueMinorUnits, metrics.currencyCode),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportRow(period: String, totalBookings: Int, completedBookings: Int, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(period, style = MaterialTheme.typography.titleSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            Text(
                "${if (totalBookings == 1) "1 booking" else "$totalBookings bookings"} · $completedBookings completed",
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft,
            )
        }
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = studio.manjupets.ui.theme.Ink,
        )
    }
}
