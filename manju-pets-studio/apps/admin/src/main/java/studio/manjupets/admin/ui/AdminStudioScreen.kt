package studio.manjupets.admin.ui

import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.model.AvailabilitySlot
import studio.manjupets.model.BusinessContact
import studio.manjupets.model.ServiceArea
import studio.manjupets.model.StudioOffer
import studio.manjupets.model.UserProfile
import studio.manjupets.ui.StudioLoadingBlock
import studio.manjupets.ui.StudioScrollScreen
import studio.manjupets.ui.StudioSectionHeader
import studio.manjupets.ui.StudioStateMessage
import studio.manjupets.ui.StudioStatusPill
import studio.manjupets.ui.StudioSurfaceCard
import studio.manjupets.ui.theme.CreamMuted
import studio.manjupets.ui.theme.Gold
import studio.manjupets.ui.theme.InkSoft

private enum class StudioTab(val label: String) {
    SLOTS("Slots"),
    AREAS("Areas"),
    OFFERS("Offers"),
    REVIEWS("Reviews"),
    PROFILE("Studio"),
    AUDIT("Audit"),
}

@Composable
fun AdminStudioScreen(
    profile: UserProfile,
    onSignOut: () -> Unit,
    viewModel: AdminStudioViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(StudioTab.SLOTS) }

    when (val current = state) {
        AdminLoadState.Loading -> StudioLoadingBlock("Loading studio settings...")
        is AdminLoadState.Empty -> StudioStateMessage("Studio", current.message, "Refresh", viewModel::refresh)
        is AdminLoadState.Failed -> StudioStateMessage("Studio unavailable", current.message, "Retry", viewModel::refresh)
        is AdminLoadState.Ready -> {
            val data = current.value
            StudioScrollScreen {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { StudioSectionHeader("Studio Configuration") }
                    OutlinedButton(onClick = onSignOut) { Text("Sign Out") }
                }
                Text("Signed in as ${profile.email}", style = MaterialTheme.typography.bodySmall, color = InkSoft)

                notice?.let { msg ->
                    StudioSurfaceCard {
                        Text(msg, color = Gold)
                        OutlinedButton(onClick = viewModel::clearNotice) { Text("Dismiss") }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StudioTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab.label, maxLines = 1, softWrap = false) },
                        )
                    }
                }

                when (activeTab) {
                    StudioTab.SLOTS -> SlotsSection(data.slots, busy, viewModel::saveSlot, viewModel::toggleSlotActive)
                    StudioTab.AREAS -> ServiceAreasSection(data.serviceAreas, busy, viewModel::saveServiceArea)
                    StudioTab.OFFERS -> OffersSection(data.offers, busy, viewModel::saveOffer)
                    StudioTab.REVIEWS -> ReviewsSection(data.reviews, busy, viewModel::setReviewPublished)
                    StudioTab.PROFILE -> StudioContactSection(data.contact, busy, viewModel::saveBusinessContact)
                    StudioTab.AUDIT -> AuditLogsSection(data.auditLogs)
                }
            }
        }
    }
}

@Composable
private fun SlotsSection(
    slots: List<AvailabilitySlot>,
    busy: Boolean,
    onSave: (AvailabilitySlot) -> Unit,
    onToggle: (String, Boolean) -> Unit,
) {
    var date by remember { mutableStateOf("") }
    var startTime by remember { mutableStateOf("") }
    var endTime by remember { mutableStateOf("") }

    StudioSurfaceCard {
        StudioSectionHeader("Publish Availability Slot")
        OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(value = startTime, onValueChange = { startTime = it }, label = { Text("Start (HH:MM)") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = endTime, onValueChange = { endTime = it }, label = { Text("End (HH:MM)") }, modifier = Modifier.weight(1f))
        }
        Button(
            onClick = {
                onSave(AvailabilitySlot("", date, startTime, endTime, "", true))
                startTime = ""; endTime = ""
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Add Slot") }
    }

    slots.forEach { slot ->
        StudioSurfaceCard {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        studio.manjupets.ui.formatSlotFriendly(slot.date, slot.startTime, slot.endTime),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    StudioStatusPill(if (slot.active) "Open" else "Closed", highlighted = slot.active)
                }
                OutlinedButton(onClick = { onToggle(slot.id, !slot.active) }, enabled = !busy) {
                    Text(if (slot.active) "Close" else "Reopen")
                }
            }
        }
    }
}

@Composable
private fun ServiceAreasSection(
    areas: List<ServiceArea>,
    busy: Boolean,
    onSave: (ServiceArea) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var pincodes by remember { mutableStateOf("") }

    StudioSurfaceCard {
        StudioSectionHeader("Add Service Area")
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Area / zone name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = pincodes, onValueChange = { pincodes = it }, label = { Text("Pincodes (comma-separated)") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                onSave(ServiceArea("", name, city, pincodes.split(",").map { it.trim() }, true))
                name = ""; city = ""; pincodes = ""
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save Service Area") }
    }

    areas.forEach { area ->
        StudioSurfaceCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${area.name}, ${area.city}", style = MaterialTheme.typography.titleSmall)
                StudioStatusPill(if (area.active) "Active" else "Paused", highlighted = area.active)
            }
            Text("Pincodes: ${area.pincodes.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
    }
}

@Composable
private fun OffersSection(
    offers: List<StudioOffer>,
    busy: Boolean,
    onSave: (StudioOffer) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    StudioSurfaceCard {
        StudioSectionHeader("Publish Special Offer")
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Offer title") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                onSave(StudioOffer("", title, description, true))
                title = ""; description = ""
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save Offer") }
    }

    offers.forEach { offer ->
        StudioSurfaceCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(offer.title, style = MaterialTheme.typography.titleSmall)
                StudioStatusPill(if (offer.active) "Active" else "Hidden", highlighted = offer.active)
            }
            Text(offer.description, style = MaterialTheme.typography.bodySmall, color = InkSoft)
            OutlinedButton(
                onClick = { onSave(offer.copy(active = !offer.active)) },
                enabled = !busy,
            ) { Text(if (offer.active) "Hide Offer" else "Activate Offer") }
        }
    }
}

@Composable
private fun ReviewsSection(
    reviews: List<studio.manjupets.model.PublishedReview>,
    busy: Boolean,
    onSetPublished: (String, Boolean) -> Unit,
) {
    if (reviews.isEmpty()) {
        StudioSurfaceCard { Text("No customer reviews submitted yet.", color = InkSoft) }
        return
    }
    reviews.forEach { review ->
        StudioSurfaceCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${review.customerName} · ${review.rating}/5", style = MaterialTheme.typography.titleSmall)
                StudioStatusPill(if (review.published) "Published" else "Pending", highlighted = review.published)
            }
            Text(review.comment, style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(
                onClick = { onSetPublished(review.id, !review.published) },
                enabled = !busy,
            ) { Text(if (review.published) "Unpublish" else "Publish to Home") }
        }
    }
}

@Composable
private fun StudioContactSection(
    contact: BusinessContact?,
    busy: Boolean,
    onSave: (BusinessContact) -> Unit,
) {
    var studioName by remember(contact) { mutableStateOf(contact?.studioName ?: "MANJU PETS STUDIO") }
    var phone by remember(contact) { mutableStateOf(contact?.phone.orEmpty()) }
    var email by remember(contact) { mutableStateOf(contact?.email.orEmpty()) }
    var address by remember(contact) { mutableStateOf(contact?.address.orEmpty()) }
    var supportNote by remember(contact) { mutableStateOf(contact?.supportNote.orEmpty()) }
    var upiId by remember(contact) { mutableStateOf(contact?.upiId.orEmpty()) }

    StudioSurfaceCard {
        StudioSectionHeader("Studio Contact Profile")
        OutlinedTextField(value = studioName, onValueChange = { studioName = it }, label = { Text("Studio name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Support email") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Studio address") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = supportNote, onValueChange = { supportNote = it }, label = { Text("Support hours / note") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("Studio UPI ID") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = { onSave(BusinessContact(studioName, phone, email, address, supportNote, upiId)) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save Studio Profile") }
    }
}

@Composable
private fun AuditLogsSection(logs: List<studio.manjupets.model.AdminAuditLog>) {
    StudioSectionHeader("Recent activity", trailing = "${logs.size}")
    if (logs.isEmpty()) {
        StudioSurfaceCard { Text("No recent activity yet.", color = InkSoft) }
        return
    }
    StudioSurfaceCard {
        logs.forEachIndexed { idx, log ->
            if (idx > 0) HorizontalDivider(color = CreamMuted)
            Text(log.action, style = MaterialTheme.typography.titleSmall, color = Gold)
            Text(log.summary, style = MaterialTheme.typography.bodySmall)
            Text("${log.targetCollection}/${log.targetId} · actor ${log.actorUid}", style = MaterialTheme.typography.labelSmall, color = InkSoft)
        }
    }
}
