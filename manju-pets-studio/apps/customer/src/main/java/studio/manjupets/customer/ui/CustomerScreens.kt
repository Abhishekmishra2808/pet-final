package studio.manjupets.customer.ui

import androidx.compose.material3.ButtonDefaults
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import studio.manjupets.ui.StudioStatusPill
import studio.manjupets.ui.formatScheduleFriendly
import studio.manjupets.ui.theme.Cream
import studio.manjupets.ui.theme.CreamMuted
import studio.manjupets.ui.theme.OrangeDeep
import studio.manjupets.ui.theme.OrangeSoft
import studio.manjupets.ui.theme.Gold
import studio.manjupets.ui.theme.Ink
import studio.manjupets.ui.theme.InkSoft
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.model.BookingPaymentStatus
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.CheckoutMethod
import studio.manjupets.model.PaymentEligibility
import studio.manjupets.model.PetProfile
import studio.manjupets.model.displayLabel
import studio.manjupets.model.PetType
import studio.manjupets.model.ServiceAddress
import studio.manjupets.model.UserProfile
import studio.manjupets.ui.LiveWalkSummaryCard
import studio.manjupets.ui.StudioDarkHeroCard
import studio.manjupets.ui.StudioStatusPill
import studio.manjupets.ui.StudioSurfaceCard

@Composable
fun PetsScreen(customerId: String, viewModel: PetsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<PetProfile?>(null) }
    var creating by remember { mutableStateOf(false) }
    LaunchedEffect(customerId) { viewModel.refresh(customerId) }
    if (creating || editing != null) {
        PetEditor(
            initial = editing,
            message = message,
            onCancel = { creating = false; editing = null },
            onSave = { id, name, type, breed, age, notes ->
                viewModel.save(customerId, id, name, type, breed, age, notes) {
                    creating = false
                    editing = null
                }
            },
        )
        return
    }
    when (val current = state) {
        LoadState.Loading -> LoadingBlock()
        is LoadState.Failed -> StateMessage("Pets could not load", current.message) { viewModel.refresh(customerId) }
        is LoadState.Empty, is LoadState.Ready -> ScreenColumn {
            Text("Your Pets", style = MaterialTheme.typography.headlineMedium)
            Text("Save breed, age, and vaccination notes for faster booking.", color = InkSoft)
            if (message != null) Text(message!!)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Gold)
                            .clickable { creating = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add Pet", tint = Color.White)
                    }
                    Text("Add Pet", color = Gold, style = MaterialTheme.typography.labelMedium)
                }
                if (current is LoadState.Ready) {
                    current.value.forEach { pet ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { editing = pet }) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(OrangeSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(pet.name.take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = OrangeDeep, fontWeight = FontWeight.Bold)
                            }
                            Text(pet.name, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            if (current is LoadState.Empty) Text(current.message)
            if (current is LoadState.Ready) {
                current.value.forEach { pet ->
                    StudioCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Pets, contentDescription = null, tint = Gold)
                            Text(pet.name, style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "${pet.petType.name.lowercase().replaceFirstChar { it.uppercase() }} · ${pet.breed} · ${pet.ageYears} years",
                            color = InkSoft,
                        )
                        if (pet.vaccinationNotes.isNotBlank()) {
                            Text(pet.vaccinationNotes, color = InkSoft, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { editing = pet }) { Text("Edit") }
                            OutlinedButton(
                                onClick = { viewModel.delete(customerId, pet.id) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = studio.manjupets.ui.theme.Danger),
                            ) { Text("Delete") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PetEditor(
    initial: PetProfile?,
    message: String?,
    onCancel: () -> Unit,
    onSave: (String, String, PetType, String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var breed by remember { mutableStateOf(initial?.breed.orEmpty()) }
    var age by remember { mutableStateOf(initial?.ageYears?.toString().orEmpty()) }
    var notes by remember { mutableStateOf(initial?.vaccinationNotes.orEmpty()) }
    var type by remember { mutableStateOf(initial?.petType ?: PetType.DOG) }
    ScreenColumn {
        Text(if (initial == null) "Add a pet" else "Edit pet", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            PetType.entries.forEach { option ->
                FilterChip(selected = type == option, onClick = { type = option }, label = { Text(option.name, maxLines = 1, softWrap = false) })
            }
        }
        OutlinedTextField(name, { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(breed, { breed = it }, label = { Text("Breed") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(age, { age = it }, label = { Text("Age in years") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(notes, { notes = it }, label = { Text("Vaccination details") }, modifier = Modifier.fillMaxWidth())
        Text("Photo upload stays unavailable until a free storage option is chosen.")
        if (message != null) Text(message)
        ActionRow("Save pet", { onSave(initial?.id.orEmpty(), name, type, breed, age, notes) }, "Cancel", onCancel)
    }
}

@Composable
fun AddressesScreen(customerId: String, viewModel: AddressesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<ServiceAddress?>(null) }
    var creating by remember { mutableStateOf(false) }
    LaunchedEffect(customerId) { viewModel.refresh(customerId) }
    if (creating || editing != null) {
        AddressEditor(
            initial = editing,
            message = message,
            onCancel = { creating = false; editing = null },
            onSave = { id, label, line1, line2, city, pincode, notes ->
                viewModel.save(customerId, id, label, line1, line2, city, pincode, notes) {
                    creating = false
                    editing = null
                }
            },
        )
        return
    }
    when (val current = state) {
        LoadState.Loading -> LoadingBlock()
        is LoadState.Failed -> StateMessage("Addresses could not load", current.message) { viewModel.refresh(customerId) }
        is LoadState.Empty, is LoadState.Ready -> ScreenColumn {
            Text("Addresses", style = MaterialTheme.typography.headlineMedium)
            if (message != null) Text(message!!)
            Button(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) { Text("Add an address") }
            if (current is LoadState.Empty) Text(current.message)
            if (current is LoadState.Ready) {
                current.value.forEach { address ->
                    StudioCard {
                        Text(address.label.ifBlank { "Address" }, style = MaterialTheme.typography.titleMedium)
                        Text(
                            listOf(address.line1, address.line2, address.city, address.pincode)
                                .filter { it.isNotBlank() }
                                .joinToString(", ")
                                .ifBlank { address.summary() },
                            color = InkSoft,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { editing = address }) { Text("Edit") }
                            OutlinedButton(
                                onClick = { viewModel.delete(customerId, address.id) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = studio.manjupets.ui.theme.Danger),
                            ) { Text("Delete") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddressEditor(
    initial: ServiceAddress?,
    message: String?,
    onCancel: () -> Unit,
    onSave: (String, String, String, String, String, String, String) -> Unit,
) {
    var label by remember { mutableStateOf(initial?.label.orEmpty()) }
    var line1 by remember { mutableStateOf(initial?.line1.orEmpty()) }
    var line2 by remember { mutableStateOf(initial?.line2.orEmpty()) }
    var city by remember { mutableStateOf(initial?.city.orEmpty()) }
    var pincode by remember { mutableStateOf(initial?.pincode.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    ScreenColumn {
        Text(if (initial == null) "Add an address" else "Edit address", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(label, { label = it }, label = { Text("Label") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(line1, { line1 = it }, label = { Text("Address line") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(line2, { line2 = it }, label = { Text("Address line 2") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(city, { city = it }, label = { Text("City") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(pincode, { pincode = it }, label = { Text("Pincode") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
        if (message != null) Text(message)
        ActionRow("Save address", { onSave(initial?.id.orEmpty(), label, line1, line2, city, pincode, notes) }, "Cancel", onCancel)
    }
}

@Composable
fun HistoryScreen(
    customerId: String,
    onOpenBooking: (String) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(customerId) { viewModel.refresh(customerId) }
    when (val current = state) {
        LoadState.Loading -> LoadingBlock()
        is LoadState.Failed -> StateMessage("Bookings could not load", current.message) { viewModel.refresh(customerId) }
        is LoadState.Empty, is LoadState.Ready -> {
            var historyTab by remember { mutableStateOf(false) }
            val bookings = (current as? LoadState.Ready)?.value.orEmpty()
            val ongoing = bookings.filter {
                it.status != BookingStatus.COMPLETED &&
                    it.status != BookingStatus.CANCELLED &&
                    it.status != BookingStatus.REJECTED &&
                    it.status != BookingStatus.REFUNDED
            }
            val history = bookings.filter { it !in ongoing }
            val visible = if (historyTab) history else ongoing
            ScreenColumn {
                Text("Booking", style = MaterialTheme.typography.headlineMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Cream)
                        .padding(4.dp),
                ) {
                    BookingTab("Ongoing", selected = !historyTab, modifier = Modifier.weight(1f)) { historyTab = false }
                    BookingTab("History", selected = historyTab, modifier = Modifier.weight(1f)) { historyTab = true }
                }
                if (visible.isEmpty()) {
                    Text(if (historyTab) "No past bookings yet." else "No ongoing bookings.")
                }
                visible.forEach { booking ->
                    StudioCard(Modifier.clickable { onOpenBooking(booking.id) }) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                booking.serviceName.ifBlank { "Studio service" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Ink,
                                modifier = Modifier.weight(1f),
                            )
                            StudioStatusPill(booking.status.displayLabel())
                        }
                        BookingMetaLine(Icons.Outlined.CalendarMonth, formatScheduleFriendly(booking.scheduledDate, booking.scheduledStart))
                        BookingMetaLine(
                            Icons.Outlined.Pets,
                            listOf(booking.petName, booking.breed).filter { it.isNotBlank() }.joinToString(" · "),
                        )
                        if (booking.assignedStaffName.isNotBlank()) {
                            BookingMetaLine(Icons.Outlined.Person, "Pet Hero · ${booking.assignedStaffName}")
                        }
                        HorizontalDivider(color = CreamMuted, modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    formatMinorUnits(booking.amountMinorUnits, booking.currencyCode),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Ink,
                                )
                                Text(studio.manjupets.ui.formatBookingRef(booking.id), color = InkSoft, style = MaterialTheme.typography.labelSmall)
                            }
                            if (studio.manjupets.model.PaymentEligibility.canCustomerPayOnline(booking)) {
                                Text("Pay now  →", color = Gold, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            } else {
                                StudioStatusPill(booking.paymentStatus.lowercase().replaceFirstChar { it.uppercase() })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BookingDetailScreen(
    customerId: String,
    bookingId: String,
    autoPay: Boolean = false,
    onOpenLiveMap: () -> Unit = {},
    viewModel: HistoryViewModel = hiltViewModel(),
    engagementViewModel: CustomerEngagementViewModel = hiltViewModel(),
    liveWalkViewModel: CustomerLiveWalkViewModel = hiltViewModel(),
) {
    val detail by viewModel.detail.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val contact by viewModel.contact.collectAsStateWithLifecycle()
    val paymentNotice by engagementViewModel.notice.collectAsStateWithLifecycle()
    val busy by engagementViewModel.busy.collectAsStateWithLifecycle()
    val checkoutOrder by engagementViewModel.checkoutOrder.collectAsStateWithLifecycle()
    val paidBookingId by engagementViewModel.paidBookingId.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var paymentReference by remember { mutableStateOf("") }
    val walkSession by remember(bookingId) { liveWalkViewModel.observeWalk(bookingId) }
        .collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(bookingId) { viewModel.loadDetail(customerId, bookingId) }
    LaunchedEffect(autoPay, detail, engagementViewModel.checkoutConfigured) {
        val booking = (detail as? LoadState.Ready)?.value ?: return@LaunchedEffect
        if (autoPay && engagementViewModel.checkoutConfigured &&
            PaymentEligibility.canCustomerPayOnline(booking)
        ) {
            engagementViewModel.initiatePayment(booking.id)
        }
    }
    LaunchedEffect(paidBookingId) {
        if (paidBookingId == bookingId) viewModel.loadDetail(customerId, bookingId)
    }
    androidx.compose.runtime.DisposableEffect(bookingId) {
        RazorpayCheckoutHost.onVerifiedNeeded = { orderId, paymentId, signature ->
            engagementViewModel.verifyCheckout(bookingId, orderId, paymentId, signature)
        }
        RazorpayCheckoutHost.onFailed = { engagementViewModel.reportCheckoutError(it) }
        onDispose {
            RazorpayCheckoutHost.onVerifiedNeeded = null
            RazorpayCheckoutHost.onFailed = null
        }
    }
    LaunchedEffect(checkoutOrder) {
        val order = checkoutOrder ?: return@LaunchedEffect
        val method = (detail as? LoadState.Ready)?.value?.paymentMethod.orEmpty()
        RazorpayCheckoutHost.open(order, method)
        engagementViewModel.consumeCheckoutOrder()
    }
    when (val current = detail) {
        LoadState.Loading -> LoadingBlock()
        is LoadState.Empty -> StateMessage("Booking missing", current.message)
        is LoadState.Failed -> StateMessage("Booking could not load", current.message) {
            viewModel.loadDetail(customerId, bookingId)
        }
        is LoadState.Ready -> {
            val booking = current.value
            ScreenColumn {
                StudioDarkHeroCard(
                    badge = "BOOKING ${studio.manjupets.ui.formatBookingRef(booking.id)}",
                    title = booking.serviceName.ifBlank { "Booking" },
                    subtitle = formatScheduleFriendly(booking.scheduledDate, booking.scheduledStart),
                ) {
                    StudioStatusPill(booking.status.displayLabel(), highlighted = booking.status == BookingStatus.IN_PROGRESS)
                }
                StudioSurfaceCard {
                    Text("Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink)
                    DetailRow("Pet", listOf(booking.petName, booking.breed).filter { it.isNotBlank() }.joinToString(" · "))
                    if (booking.packageName.isNotBlank()) DetailRow("Package", booking.packageName)
                    if (booking.addonNames.isNotEmpty()) DetailRow("Add-ons", booking.addonNames.joinToString())
                    DetailRow("Address", booking.addressSummary)
                    if (booking.specialInstructions.isNotBlank()) DetailRow("Note", booking.specialInstructions)
                    if (booking.assignedStaffName.isNotBlank()) DetailRow("Pet Hero", booking.assignedStaffName)
                    HorizontalDivider(color = CreamMuted, modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                formatMinorUnits(booking.amountMinorUnits, booking.currencyCode),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Ink,
                            )
                            Text(
                                booking.paymentMethod.ifBlank { "Payment method not selected" },
                                color = InkSoft,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        val awaitingConfirmation = booking.status == BookingStatus.REQUESTED ||
                            booking.status == BookingStatus.UNDER_REVIEW ||
                            booking.status == BookingStatus.APPROVED
                        StudioStatusPill(
                            if (awaitingConfirmation && booking.paymentStatus != BookingPaymentStatus.PAID.name) {
                                "Due after confirmation"
                            } else {
                                booking.paymentStatus
                            },
                        )
                    }
                }
                if (message != null) Text(message!!)
                if (paymentNotice != null) Text(paymentNotice!!)
                StudioSurfaceCard {
                    Text("Payment", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink)
                    when {
                        booking.paymentStatus == BookingPaymentStatus.PAID.name ->
                            Text("Payment received. Thank you.")
                        booking.status == BookingStatus.REQUESTED || booking.status == BookingStatus.UNDER_REVIEW || booking.status == BookingStatus.APPROVED ->
                            Text("Payment opens after your booking is confirmed.")
                        studio.manjupets.model.TestFlags.SKIP_PAYMENTS && booking.paymentStatus != BookingPaymentStatus.PAID.name ->
                            Text("Payment is skipped for this test build.")
                        PaymentEligibility.canCustomerSettle(booking) -> {
                            Text("Amount due: ${formatMinorUnits(booking.amountMinorUnits, booking.currencyCode)}")
                            if (engagementViewModel.checkoutConfigured && PaymentEligibility.canCustomerPayOnline(booking)) {
                                Text("Pay securely with UPI or card.")
                                Button(
                                    onClick = { engagementViewModel.initiatePayment(booking.id) },
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text(if (busy) "Opening checkout…" else "Pay now") }
                            } else {
                                when (booking.paymentMethod) {
                                    CheckoutMethod.UPI.name -> {
                                        val upiId = contact?.upiId.orEmpty()
                                        if (upiId.isBlank()) {
                                            Text("The studio UPI ID is not published yet. Contact the studio to pay.")
                                        } else {
                                            Text("Pay $upiId with any UPI app, then submit the reference.")
                                            Button(
                                                onClick = {
                                                    val amount = booking.amountMinorUnits / 100.0
                                                    val uri = Uri.parse(
                                                        "upi://pay?pa=${Uri.encode(upiId)}" +
                                                            "&pn=${Uri.encode(contact?.studioName?.ifBlank { "Manju Pets Studio" } ?: "Manju Pets Studio")}" +
                                                            "&am=${"%.2f".format(amount)}" +
                                                            "&cu=${Uri.encode(booking.currencyCode.ifBlank { "INR" })}" +
                                                            "&tn=${Uri.encode("Manju Pets ${booking.id.takeLast(8)}")}",
                                                    )
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                            ) { Text("Pay with UPI") }
                                        }
                                        OutlinedTextField(
                                            paymentReference,
                                            { paymentReference = it },
                                            label = { Text("UPI reference / UTR") },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Button(
                                            onClick = { viewModel.submitPaymentReference(customerId, booking.id, paymentReference) },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text("Submit UPI reference") }
                                    }
                                    CheckoutMethod.CARD.name ->
                                        Text("Pay by card with the studio. We'll confirm once the payment is collected.")
                                    else ->
                                        Text("Pay cash to the walker or studio. We'll confirm once cash is collected.")
                                }
                            }
                            if (booking.paymentStatus == BookingPaymentStatus.SUBMITTED.name) {
                                Text("Reference submitted: ${booking.paymentReference}")
                            }
                        }
                    }
                }
                if (booking.status == BookingStatus.REQUESTED) {
                    OutlinedButton(
                        onClick = { viewModel.cancel(customerId, booking.id) },
                        modifier = Modifier.fillMaxWidth(),
                        border = androidx.compose.foundation.BorderStroke(1.dp, studio.manjupets.ui.theme.Danger),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = studio.manjupets.ui.theme.Danger),
                    ) { Text("Cancel request") }
                }
                if (booking.status == BookingStatus.IN_PROGRESS && walkSession == null) {
                    StudioSurfaceCard {
                        Text("Live walk", style = MaterialTheme.typography.titleMedium)
                        Text("The walker has started. The live timer and OpenStreetMap route will appear here as soon as GPS sharing begins.")
                        OutlinedButton(onClick = onOpenLiveMap, modifier = Modifier.fillMaxWidth()) {
                            Text("Open Live Map")
                        }
                    }
                }
                walkSession?.let { session ->
                    LiveWalkSummaryCard(
                        session = session,
                        onOpenFullMap = onOpenLiveMap,
                    )
                }
            }
        }
    }
}

@Composable
private fun BookingTab(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Gold else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (selected) Color.White else Ink, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
fun AccountScreen(
    profile: UserProfile,
    onAddresses: () -> Unit,
    onRewards: () -> Unit,
    onPaymentsAndReviews: () -> Unit,
    onPets: () -> Unit,
    onSignOut: () -> Unit,
    petsViewModel: PetsViewModel = hiltViewModel(),
) {
    val petsState by petsViewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(profile.uid) { petsViewModel.refresh(profile.uid) }
    val pets = (petsState as? LoadState.Ready)?.value.orEmpty()
    ScreenColumn {
        Text("My Profile", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.fillMaxWidth())
        StudioCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Gold),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(profile.displayName.take(1).uppercase(), color = Color.White, style = MaterialTheme.typography.titleLarge)
                }
                Column(Modifier.weight(1f)) {
                    Text(profile.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(profile.email, color = InkSoft)
                }
            }
        }
        Text("Your Pets (${pets.size})", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onPets)) {
                Box(
                    modifier = Modifier.size(64.dp).clip(CircleShape).background(Gold),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add Pet", tint = Color.White)
                }
                Text("Add Pet", color = Gold, style = MaterialTheme.typography.labelMedium)
            }
            pets.forEach { pet ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onPets)) {
                    Box(
                        modifier = Modifier.size(64.dp).clip(CircleShape).background(OrangeSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(pet.name.take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = OrangeDeep, fontWeight = FontWeight.Bold)
                    }
                    Text(pet.name, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        StudioCard {
            ProfileMenuRow(Icons.Outlined.WorkspacePremium, "Membership", onRewards)
            HorizontalDivider(color = CreamMuted)
            ProfileMenuRow(Icons.Outlined.LocationOn, "Service Address", onAddresses)
            HorizontalDivider(color = CreamMuted)
            ProfileMenuRow(Icons.Outlined.ReceiptLong, "Payments, Reviews & Alerts", onPaymentsAndReviews)
        }
        StudioCard {
            ProfileMenuRow(Icons.AutoMirrored.Outlined.Logout, "Logout", onSignOut, tint = studio.manjupets.ui.theme.Danger)
        }
    }
}

@Composable
private fun ProfileMenuRow(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color = Ink) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(if (tint == Ink) OrangeSoft else studio.manjupets.ui.theme.DangerSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = if (tint == Ink) Gold else tint, modifier = Modifier.size(20.dp))
        }
        Text(label, style = MaterialTheme.typography.titleSmall, color = tint, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = InkSoft)
    }
}

@Composable
private fun BookingMetaLine(icon: ImageVector, text: String) {
    if (text.isBlank()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = InkSoft, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = studio.manjupets.ui.theme.BodyGray)
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, color = InkSoft, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(76.dp))
        Text(value, color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}
