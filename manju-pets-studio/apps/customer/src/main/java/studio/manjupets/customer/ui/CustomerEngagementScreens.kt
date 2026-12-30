package studio.manjupets.customer.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.model.RewardsCalculator
import studio.manjupets.model.UserProfile
import studio.manjupets.ui.StudioDarkHeroCard
import studio.manjupets.ui.StudioStatusPill
import studio.manjupets.ui.formatCurrencyMinorUnits
import studio.manjupets.ui.theme.Gold
import studio.manjupets.ui.theme.InkSoft

@Composable
fun CustomerRewardsScreen(
    customerId: String,
    viewModel: CustomerEngagementViewModel = hiltViewModel(),
) {
    LaunchedEffect(customerId) { viewModel.loadRewards(customerId) }
    val state by viewModel.rewards.collectAsStateWithLifecycle()

    when (val current = state) {
        LoadState.Loading -> LoadingBlock()
        is LoadState.Empty -> StateMessage("Rewards", current.message) { viewModel.loadRewards(customerId) }
        is LoadState.Failed -> StateMessage("Rewards unavailable", current.message) { viewModel.loadRewards(customerId) }
        is LoadState.Ready -> {
            val data = current.value
            val balance = RewardsCalculator.loyaltyBalance(data.loyaltyTransactions)
            ScreenColumn {
                StudioDarkHeroCard(
                    badge = "MANJU PETS STUDIO · REWARDS",
                    title = "$balance Loyalty Points",
                    subtitle = data.activeMembership?.let {
                        "${it.planName} (${it.discountPercent}% member discount · expires ${studio.manjupets.ui.formatDateFriendly(it.expiresAtDate)})"
                    } ?: "Explore monthly, quarterly, and yearly studio memberships.",
                )

                SectionTitle("Membership Plans")
                if (data.plans.isEmpty()) {
                    StudioCard {
                        Text("No membership plans have been published by the studio yet.", color = InkSoft)
                    }
                } else {
                    data.plans.forEach { plan ->
                        val current = data.activeMembership?.planName == plan.name
                        StudioCard {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            ) {
                                Text(plan.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                if (current) StudioStatusPill("Your plan · active") else StudioStatusPill(plan.tier.name, highlighted = true)
                            }
                            Text(
                                "${formatCurrencyMinorUnits(plan.priceMinorUnits, plan.currencyCode)} · ${plan.discountPercent}% off services",
                                color = Gold,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            if (plan.description.isNotBlank()) Text(plan.description)
                            if (plan.birthdayOfferNote.isNotBlank()) {
                                Text("Birthday perk: ${plan.birthdayOfferNote}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                            }
                            if (plan.exclusiveBenefits.isNotEmpty()) {
                                Text("Includes: ${plan.exclusiveBenefits.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                SectionTitle("Loyalty Ledger")
                if (data.loyaltyTransactions.isEmpty()) {
                    StudioCard { Text("Complete bookings to earn loyalty points.", color = InkSoft) }
                } else {
                    data.loyaltyTransactions.forEach { tx ->
                        StudioCard {
                            val sign = if (tx.pointsDelta >= 0) "+" else ""
                            Text("$sign${tx.pointsDelta} pts · ${tx.reason}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                SectionTitle("Referral Rewards")
                if (data.referrals.isEmpty()) {
                    StudioCard { Text("Referral rewards tracked by the studio will appear here.", color = InkSoft) }
                } else {
                    data.referrals.forEach { ref ->
                        StudioCard {
                            Text("Code ${ref.referralCode} · ${ref.referredEmail}", style = MaterialTheme.typography.bodyMedium)
                            Text("${ref.status} · ${ref.rewardPoints} pts", style = MaterialTheme.typography.bodySmall, color = Gold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerPaymentsAndReviewsScreen(
    profile: UserProfile,
    viewModel: CustomerEngagementViewModel = hiltViewModel(),
) {
    LaunchedEffect(profile.uid) {
        viewModel.loadPayments(profile.uid)
        viewModel.loadNotifications(profile.uid)
    }
    val paymentsState by viewModel.payments.collectAsStateWithLifecycle()
    val notifState by viewModel.notifications.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }

    ScreenColumn {
        Text("Payments, Reviews & Alerts", style = MaterialTheme.typography.headlineMedium)

        notice?.let { msg ->
            StudioCard {
                Text(msg, color = Gold)
                OutlinedButton(onClick = viewModel::clearNotice) { Text("Dismiss") }
            }
        }

        SectionTitle("Payment History")
        when (val current = paymentsState) {
            LoadState.Loading -> Text("Loading payment history...", color = InkSoft)
            is LoadState.Empty -> StudioCard { Text(current.message, color = InkSoft) }
            is LoadState.Failed -> StudioCard { Text(current.message, color = InkSoft) }
            is LoadState.Ready -> {
                current.value.forEach { pay ->
                    StudioCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Booking ${studio.manjupets.ui.formatBookingRef(pay.bookingId)}", style = MaterialTheme.typography.titleSmall)
                            StudioStatusPill(pay.status.name, highlighted = true)
                        }
                        Text(
                            formatCurrencyMinorUnits(pay.amountMinorUnits, pay.currencyCode),
                            color = studio.manjupets.ui.theme.Ink,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        )
                        Text("Order: ${pay.razorpayOrderId}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                        if (pay.razorpayPaymentId.isNotBlank()) {
                            Text("Payment ID: ${pay.razorpayPaymentId} (${pay.method})", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                        }
                    }
                }
            }
        }

        SectionTitle("Share a Studio Review")
        StudioCard {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                (1..5).forEach { stars ->
                    FilterChip(
                        selected = rating == stars,
                        onClick = { rating = stars },
                        label = { Text("$stars★", maxLines = 1, softWrap = false) },
                    )
                }
            }
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                label = { Text("Tell us about your pet's experience") },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    viewModel.submitReview(profile.uid, profile.displayName, rating, comment)
                    comment = ""
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Submit Review") }
        }

        SectionTitle("Notifications")
        when (val current = notifState) {
            LoadState.Loading -> Text("Loading notifications...", color = InkSoft)
            is LoadState.Empty -> StudioCard { Text(current.message, color = InkSoft) }
            is LoadState.Failed -> StudioCard { Text(current.message, color = InkSoft) }
            is LoadState.Ready -> {
                current.value.forEach { item ->
                    StudioCard {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        Text(item.body, style = MaterialTheme.typography.bodySmall, color = InkSoft)
                    }
                }
            }
        }
    }
}
