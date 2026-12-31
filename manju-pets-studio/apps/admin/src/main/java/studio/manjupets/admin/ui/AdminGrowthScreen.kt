package studio.manjupets.admin.ui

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.model.CouponDiscountType
import studio.manjupets.model.CouponRecord
import studio.manjupets.model.MembershipPlan
import studio.manjupets.model.MembershipTier
import studio.manjupets.model.PaymentEligibility
import studio.manjupets.ui.StudioLoadingBlock
import studio.manjupets.ui.StudioScrollScreen
import studio.manjupets.ui.StudioSectionHeader
import studio.manjupets.ui.StudioStateMessage
import studio.manjupets.ui.StudioStatusPill
import studio.manjupets.ui.StudioSurfaceCard
import studio.manjupets.ui.formatCurrencyMinorUnits
import studio.manjupets.ui.theme.Gold
import studio.manjupets.ui.theme.InkSoft
import kotlin.math.roundToLong

private enum class GrowthTab(val label: String) {
    PAYMENTS("Payments"),
    MEMBERSHIPS("Memberships"),
    COUPONS("Coupons"),
}

@Composable
fun AdminGrowthScreen(
    onBack: () -> Unit,
    viewModel: AdminGrowthViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(GrowthTab.PAYMENTS) }

    when (val current = state) {
        AdminLoadState.Loading -> StudioLoadingBlock("Loading payments, memberships & coupons...")
        is AdminLoadState.Empty -> StudioStateMessage("Finance & Growth", current.message, "Back", onBack)
        is AdminLoadState.Failed -> StudioStateMessage("Unavailable", current.message, "Retry", viewModel::refresh)
        is AdminLoadState.Ready -> {
            val data = current.value
            StudioScrollScreen {
                OutlinedButton(onClick = onBack) { Text("Back") }
                StudioSectionHeader("Payments, Memberships & Coupons")
                notice?.let { msg ->
                    StudioSurfaceCard {
                        Text(msg, color = Gold)
                        OutlinedButton(onClick = viewModel::clearNotice) { Text("Dismiss") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    GrowthTab.entries.forEach { item ->
                        FilterChip(selected = tab == item, onClick = { tab = item }, label = { Text(item.label, maxLines = 1, softWrap = false) })
                    }
                }

                when (tab) {
                    GrowthTab.PAYMENTS -> {
                        var refundReason by remember { mutableStateOf("") }
                        StudioSectionHeader("Transactions", trailing = "${data.payments.size}")
                        if (data.payments.isEmpty()) {
                            StudioSurfaceCard {
                                Text(
                                    "No online payments yet.",
                                    color = InkSoft,
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = refundReason,
                                onValueChange = { refundReason = it },
                                label = { Text("Refund reason (for initiating refunds)") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            data.payments.forEach { pay ->
                                StudioSurfaceCard {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Booking #${pay.bookingId.take(10)}", style = MaterialTheme.typography.titleSmall)
                                        StudioStatusPill(pay.status.name, highlighted = true)
                                    }
                                    Text(formatCurrencyMinorUnits(pay.amountMinorUnits, pay.currencyCode), color = Gold)
                                    Text("Order: ${pay.razorpayOrderId} · Payment: ${pay.razorpayPaymentId.ifBlank { "Pending" }}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                                    if (PaymentEligibility.canAdminInitiateRefund(pay)) {
                                        OutlinedButton(
                                            onClick = { viewModel.initiateRefund(pay.razorpayOrderId, refundReason.ifBlank { "Studio refund" }) },
                                            enabled = !busy,
                                        ) { Text("Initiate Refund") }
                                    }
                                }
                            }
                        }

                        StudioSectionHeader("Refund History", trailing = "${data.refunds.size}")
                        if (data.refunds.isEmpty()) {
                            StudioSurfaceCard { Text("No refunds recorded.", color = InkSoft) }
                        } else {
                            data.refunds.forEach { ref ->
                                StudioSurfaceCard {
                                    Text("Refund ${ref.razorpayRefundId} · ${ref.status}", style = MaterialTheme.typography.titleSmall)
                                    Text("${formatCurrencyMinorUnits(ref.amountMinorUnits, ref.currencyCode)} · ${ref.reason}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                                }
                            }
                        }
                    }

                    GrowthTab.MEMBERSHIPS -> {
                        var name by remember { mutableStateOf("") }
                        var tier by remember { mutableStateOf(MembershipTier.MONTHLY) }
                        var priceMajor by remember { mutableStateOf("") }
                        var discountPct by remember { mutableStateOf("10") }
                        var birthdayNote by remember { mutableStateOf("") }
                        var desc by remember { mutableStateOf("") }

                        StudioSurfaceCard {
                            StudioSectionHeader("Create Membership Plan")
                            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Plan name (e.g., Gold Club)") }, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                MembershipTier.entries.forEach { t ->
                                    FilterChip(selected = tier == t, onClick = { tier = t }, label = { Text(t.name, maxLines = 1, softWrap = false) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(value = priceMajor, onValueChange = { priceMajor = it }, label = { Text("Price (INR)") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = discountPct, onValueChange = { discountPct = it }, label = { Text("Discount %") }, modifier = Modifier.weight(1f))
                            }
                            OutlinedTextField(value = birthdayNote, onValueChange = { birthdayNote = it }, label = { Text("Birthday offer note") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Plan description") }, modifier = Modifier.fillMaxWidth())
                            Button(
                                onClick = {
                                    val minor = ((priceMajor.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
                                    viewModel.savePlan(
                                        MembershipPlan("", name, tier, desc, minor, "INR", discountPct.toIntOrNull() ?: 0, birthdayNote, emptyList(), true),
                                    )
                                    name = ""; priceMajor = ""; desc = ""; birthdayNote = ""
                                },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Save Membership Plan") }
                        }

                        data.membershipPlans.forEach { plan ->
                            StudioSurfaceCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${plan.name} (${plan.tier.name})", style = MaterialTheme.typography.titleSmall)
                                    StudioStatusPill(if (plan.active) "Active" else "Hidden", highlighted = plan.active)
                                }
                                Text("${formatCurrencyMinorUnits(plan.priceMinorUnits, plan.currencyCode)} · ${plan.discountPercent}% off", color = Gold)
                                OutlinedButton(onClick = { viewModel.savePlan(plan.copy(active = !plan.active)) }, enabled = !busy) {
                                    Text(if (plan.active) "Deactivate" else "Activate")
                                }
                            }
                        }
                    }

                    GrowthTab.COUPONS -> {
                        var code by remember { mutableStateOf("") }
                        var desc by remember { mutableStateOf("") }
                        var type by remember { mutableStateOf(CouponDiscountType.PERCENT) }
                        var value by remember { mutableStateOf("10") }
                        var minOrderMajor by remember { mutableStateOf("500") }
                        var expiry by remember { mutableStateOf("") }

                        StudioSurfaceCard {
                            StudioSectionHeader("Create Coupon")
                            OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Coupon code (e.g., PETVIP15)") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                CouponDiscountType.entries.forEach { dt ->
                                    FilterChip(selected = type == dt, onClick = { type = dt }, label = { Text(dt.name, maxLines = 1, softWrap = false) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("Value (% or paise)") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = minOrderMajor, onValueChange = { minOrderMajor = it }, label = { Text("Min order (INR)") }, modifier = Modifier.weight(1f))
                            }
                            OutlinedTextField(value = expiry, onValueChange = { expiry = it }, label = { Text("Expires YYYY-MM-DD (optional)") }, modifier = Modifier.fillMaxWidth())
                            Button(
                                onClick = {
                                    val minMinor = ((minOrderMajor.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
                                    viewModel.saveCoupon(
                                        CouponRecord("", code, desc, type, value.toLongOrNull() ?: 0L, minMinor, 0, 0, expiry, true),
                                    )
                                    code = ""; desc = ""
                                },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Save Coupon") }
                        }

                        data.coupons.forEach { coupon ->
                            StudioSurfaceCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(coupon.code, style = MaterialTheme.typography.titleSmall)
                                    StudioStatusPill(if (coupon.active) "Active" else "Paused", highlighted = coupon.active)
                                }
                                Text("${coupon.discountType.name}: ${coupon.discountValue} · used ${coupon.usedCount}", style = MaterialTheme.typography.bodySmall, color = Gold)
                                OutlinedButton(onClick = { viewModel.saveCoupon(coupon.copy(active = !coupon.active)) }, enabled = !busy) {
                                    Text(if (coupon.active) "Disable" else "Enable")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
