package studio.manjupets.customer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.PetProfile
import studio.manjupets.model.PetType
import studio.manjupets.model.ServiceAddress
import studio.manjupets.model.UserProfile
import studio.manjupets.model.displayLabel
import studio.manjupets.ui.LiveWalkSummaryCard
import studio.manjupets.ui.StudioDarkHeroCard
import studio.manjupets.ui.StudioStatusPill
import studio.manjupets.ui.StudioSurfaceCard

@Composable
fun HomeScreen(
    profile: UserProfile,
    onSearch: (String) -> Unit,
    onBook: () -> Unit,
    onOpenService: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { viewModel.refresh() }
    when (val current = state) {
        LoadState.Loading -> LoadingBlock()
        is LoadState.Failed -> StateMessage("Home could not load", current.message, viewModel::refresh)
        is LoadState.Empty -> ScreenColumn {
            BrandHeader(profile.displayName)
            SearchAndBook(query, { query = it }, { onSearch(query) }, onBook)
            StateMessage("Nothing published yet", current.message, viewModel::refresh)
        }
        is LoadState.Ready -> ScreenColumn {
            BrandHeader(profile.displayName)
            SearchAndBook(query, { query = it }, { onSearch(query) }, onBook)
            SectionTitle("Featured services")
            if (current.value.featuredServices.isEmpty()) {
                Text("No featured services are published.")
            } else {
                current.value.featuredServices.forEach { service ->
                    StudioCard(Modifier.clickable { onOpenService(service.id) }) {
                        Text(service.name, style = MaterialTheme.typography.titleMedium)
                        Text(service.description)
                        PriceText(service.priceMinorUnits, service.currencyCode)
                    }
                }
            }
            SectionTitle("Special offers")
            if (current.value.offers.isEmpty()) {
                Text("No offers are published.")
            } else {
                current.value.offers.forEach { offer ->
                    StudioCard {
                        Text(offer.title, style = MaterialTheme.typography.titleMedium)
                        Text(offer.description)
                    }
                }
            }
            SectionTitle("Popular packages")
            if (current.value.popularPackages.isEmpty()) {
                Text("No popular packages are published.")
            } else {
                current.value.popularPackages.forEach { pack ->
                    StudioCard {
                        Text(pack.name, style = MaterialTheme.typography.titleMedium)
                        Text(pack.description)
                        PriceText(pack.priceMinorUnits, pack.currencyCode)
                    }
                }
            }
            SectionTitle("Customer testimonials")
            if (current.value.testimonials.isEmpty()) {
                Text("No published reviews are available.")
            } else {
                current.value.testimonials.forEach { review ->
                    StudioCard {
                        Text("${review.customerName} · ${review.rating}/5")
                        Text(review.comment)
                    }
                }
            }
            SectionTitle("Contact and support")
            val contact = current.value.contact
            if (contact == null) {
                Text("Studio contact details are not published.")
            } else {
                StudioCard {
                    Text(contact.studioName.ifBlank { "Manju Pets Studio" }, style = MaterialTheme.typography.titleMedium)
                    if (contact.phone.isNotBlank()) Text(contact.phone)
                    if (contact.email.isNotBlank()) Text(contact.email)
                    if (contact.address.isNotBlank()) Text(contact.address)
                    if (contact.supportNote.isNotBlank()) Text(contact.supportNote)
                }
            }
        }
    }
}

@Composable
private fun BrandHeader(displayName: String) {
    Text("MANJU PETS STUDIO", style = MaterialTheme.typography.labelLarge)
    Text("Hello, $displayName", style = MaterialTheme.typography.headlineMedium)
    Text("Grooming, walking, and boarding from the studio catalogue.")
}

@Composable
private fun SearchAndBook(
    query: String,
    onQuery: (String) -> Unit,
    onSearch: () -> Unit,
    onBook: () -> Unit,
) {
    OutlinedTextField(query, onQuery, label = { Text("Search services") }, modifier = Modifier.fillMaxWidth())
    ActionRow("Search", onSearch, "Book appointment", onBook)
}

@Composable
fun CatalogueScreen(
    initialQuery: String,
    onBookService: (String) -> Unit,
    viewModel: CatalogueViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    LaunchedEffect(initialQuery) {
        viewModel.setQuery(initialQuery)
        viewModel.refresh()
    }
    when (val current = state) {
        LoadState.Loading -> LoadingBlock()
        is LoadState.Failed -> StateMessage("Catalogue could not load", current.message, viewModel::refresh)
        is LoadState.Empty -> StateMessage("Catalogue is empty", current.message, viewModel::refresh)
        is LoadState.Ready -> {
            val needle = query.trim().lowercase()
            val services = current.value.services.filter {
                needle.isEmpty() || it.name.lowercase().contains(needle) || it.description.lowercase().contains(needle)
            }
            ScreenColumn {
                Text("Services", style = MaterialTheme.typography.headlineMedium)
                OutlinedTextField(query, viewModel::setQuery, label = { Text("Search") }, modifier = Modifier.fillMaxWidth())
                if (services.isEmpty()) {
                    Text("No published services match this search.")
                }
                current.value.categories.forEach { category ->
                    val inCategory = services.filter { it.categoryId == category.id }
                    if (inCategory.isNotEmpty()) {
                        SectionTitle(category.name)
                        inCategory.forEach { service ->
                            StudioCard {
                                Text(service.name, style = MaterialTheme.typography.titleMedium)
                                Text(service.description)
                                Text("${service.durationMinutes} min")
                                PriceText(service.priceMinorUnits, service.currencyCode)
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(onClick = { onBookService(service.id) }) { Text("Book this service") }
                            }
                        }
                    }
                }
                val uncategorised = services.filter { service -> current.value.categories.none { it.id == service.categoryId } }
                uncategorised.forEach { service ->
                    StudioCard {
                        Text(service.name, style = MaterialTheme.typography.titleMedium)
                        PriceText(service.priceMinorUnits, service.currencyCode)
                        OutlinedButton(onClick = { onBookService(service.id) }) { Text("Book this service") }
                    }
                }
                SectionTitle("Packages")
                if (current.value.packages.isEmpty()) Text("No packages are published.")
                current.value.packages.forEach { pack ->
                    StudioCard {
                        Text(pack.name, style = MaterialTheme.typography.titleMedium)
                        Text(pack.description)
                        PriceText(pack.priceMinorUnits, pack.currencyCode)
                    }
                }
                SectionTitle("Add-ons")
                if (current.value.addons.isEmpty()) Text("No add-ons are published.")
                current.value.addons.forEach { addon ->
                    StudioCard {
                        Text(addon.name)
                        PriceText(addon.priceMinorUnits, addon.currencyCode)
                    }
                }
            }
        }
    }
}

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
            Text("Pets", style = MaterialTheme.typography.headlineMedium)
            Text("Pet photos are not uploaded. Cloud Storage is not enabled on the free plan.")
            if (message != null) Text(message!!)
            OutlinedButton(onClick = { creating = true }) { Text("Add a pet") }
            if (current is LoadState.Empty) Text(current.message)
            if (current is LoadState.Ready) {
                current.value.forEach { pet ->
                    StudioCard {
                        Text(pet.name, style = MaterialTheme.typography.titleMedium)
                        Text("${pet.petType.name} · ${pet.breed} · ${pet.ageYears} years")
                        if (pet.vaccinationNotes.isNotBlank()) Text(pet.vaccinationNotes)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { editing = pet }) { Text("Edit") }
                            OutlinedButton(onClick = { viewModel.delete(customerId, pet.id) }) { Text("Delete") }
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PetType.entries.forEach { option ->
                FilterChip(selected = type == option, onClick = { type = option }, label = { Text(option.name) })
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
            OutlinedButton(onClick = { creating = true }) { Text("Add an address") }
            if (current is LoadState.Empty) Text(current.message)
            if (current is LoadState.Ready) {
                current.value.forEach { address ->
                    StudioCard {
                        Text(address.label.ifBlank { "Address" }, style = MaterialTheme.typography.titleMedium)
                        Text(address.summary())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { editing = address }) { Text("Edit") }
                            OutlinedButton(onClick = { viewModel.delete(customerId, address.id) }) { Text("Delete") }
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
fun BookingScreen(
    customerId: String,
    preferredServiceId: String,
    onOpenPets: () -> Unit,
    onOpenAddresses: () -> Unit,
    onOpenBooking: (String) -> Unit,
    viewModel: BookingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(customerId, preferredServiceId) { viewModel.load(customerId, preferredServiceId) }
    val confirmed = state.confirmed
    if (confirmed != null) {
        ScreenColumn {
            Text("Booking requested", style = MaterialTheme.typography.headlineMedium)
            Text("Booking ID ${confirmed.id}")
            Text("Status ${confirmed.status.name}")
            PriceText(confirmed.amountMinorUnits, confirmed.currencyCode)
            Text("Payment is not collected in this phase.")
            OutlinedButton(onClick = { onOpenBooking(confirmed.id) }) { Text("View booking") }
        }
        return
    }
    when {
        state.loading -> LoadingBlock()
        state.error != null -> StateMessage("Booking is unavailable", state.error!!) {
            viewModel.load(customerId, preferredServiceId)
        }
        else -> {
            val catalogue = state.catalogue ?: return
            val services = catalogue.services.filter { service ->
                state.petType == null || service.petTypes.isEmpty() || state.petType!!.name in service.petTypes
            }
            val pets = state.pets.filter { state.petType == null || it.petType == state.petType }
            val packages = catalogue.packages.filter { pack ->
                state.serviceId.isBlank() || pack.serviceIds.isEmpty() || state.serviceId in pack.serviceIds
            }
            val addons = catalogue.addons.filter { addon ->
                state.serviceId.isBlank() || addon.serviceIds.isEmpty() || state.serviceId in addon.serviceIds
            }
            val slots = state.slots.filter { slot ->
                (state.date.isBlank() || slot.date == state.date) &&
                    (slot.serviceId.isBlank() || state.serviceId.isBlank() || slot.serviceId == state.serviceId)
            }
            ScreenColumn {
                Text("Book appointment", style = MaterialTheme.typography.headlineMedium)
                SectionTitle("Pet type")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PetType.entries.forEach { type ->
                        FilterChip(
                            selected = state.petType == type,
                            onClick = { viewModel.update { it.copy(petType = type, petId = "") } },
                            label = { Text(type.name) },
                        )
                    }
                }
                SectionTitle("Pet")
                if (pets.isEmpty()) {
                    Text("No matching pet is saved.")
                    OutlinedButton(onClick = onOpenPets) { Text("Add a pet") }
                }
                pets.forEach { pet ->
                    FilterChip(
                        selected = state.petId == pet.id,
                        onClick = { viewModel.update { it.copy(petId = pet.id, breed = pet.breed) } },
                        label = { Text(pet.name) },
                    )
                }
                OutlinedTextField(
                    state.breed,
                    { value -> viewModel.update { it.copy(breed = value) } },
                    label = { Text("Breed") },
                    modifier = Modifier.fillMaxWidth(),
                )
                SectionTitle("Service")
                services.forEach { service ->
                    FilterChip(
                        selected = state.serviceId == service.id,
                        onClick = { viewModel.update { it.copy(serviceId = service.id, packageId = "", addonIds = emptySet(), slotId = "") } },
                        label = { Text("${service.name} · ${formatMinorUnits(service.priceMinorUnits, service.currencyCode)}") },
                    )
                }
                SectionTitle("Package")
                FilterChip(
                    selected = state.packageId.isBlank(),
                    onClick = { viewModel.update { it.copy(packageId = "") } },
                    label = { Text("No package") },
                )
                packages.forEach { pack ->
                    FilterChip(
                        selected = state.packageId == pack.id,
                        onClick = { viewModel.update { it.copy(packageId = pack.id) } },
                        label = { Text("${pack.name} · ${formatMinorUnits(pack.priceMinorUnits, pack.currencyCode)}") },
                    )
                }
                SectionTitle("Add-ons")
                if (addons.isEmpty()) Text("No add-ons apply to this service.")
                addons.forEach { addon ->
                    FilterChip(
                        selected = addon.id in state.addonIds,
                        onClick = {
                            viewModel.update { current ->
                                val next = current.addonIds.toMutableSet()
                                if (!next.add(addon.id)) next.remove(addon.id)
                                current.copy(addonIds = next)
                            }
                        },
                        label = { Text("${addon.name} · ${formatMinorUnits(addon.priceMinorUnits, addon.currencyCode)}") },
                    )
                }
                SectionTitle("Date and time slot")
                OutlinedTextField(
                    state.date,
                    { value -> viewModel.update { it.copy(date = value, slotId = "") } },
                    label = { Text("Date YYYY-MM-DD") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.slots.isEmpty()) {
                    Text("No time slots are published in Firestore.")
                } else if (slots.isEmpty()) {
                    Text("No published slots match this date and service.")
                }
                slots.forEach { slot ->
                    FilterChip(
                        selected = state.slotId == slot.id,
                        onClick = { viewModel.update { it.copy(slotId = slot.id, date = slot.date) } },
                        label = { Text("${slot.date} ${slot.startTime}-${slot.endTime}") },
                    )
                }
                SectionTitle("Service address")
                if (state.addresses.isEmpty()) {
                    Text("No service address is saved.")
                    OutlinedButton(onClick = onOpenAddresses) { Text("Add an address") }
                }
                state.addresses.forEach { address ->
                    FilterChip(
                        selected = state.addressId == address.id,
                        onClick = { viewModel.update { it.copy(addressId = address.id) } },
                        label = { Text(address.summary()) },
                    )
                }
                Text("Reference photo upload is unavailable on the free plan.")
                OutlinedTextField(
                    state.instructions,
                    { value -> viewModel.update { it.copy(instructions = value) } },
                    label = { Text("Special instructions") },
                    modifier = Modifier.fillMaxWidth(),
                )
                viewModel.quoteLabel()?.let { Text("Amount from the current catalogue: $it") }
                if (state.submitError != null) Text(state.submitError!!)
                ActionRow(
                    primary = if (state.submitting) "Submitting…" else "Submit booking",
                    onPrimary = { if (!state.submitting) viewModel.submit(customerId) },
                )
            }
        }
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
        is LoadState.Empty -> StateMessage("No booking history", current.message) { viewModel.refresh(customerId) }
        is LoadState.Ready -> ScreenColumn {
            Text("Booking history", style = MaterialTheme.typography.headlineMedium)
            current.value.forEach { booking ->
                StudioCard(Modifier.clickable { onOpenBooking(booking.id) }) {
                    Text(booking.serviceName.ifBlank { booking.id }, style = MaterialTheme.typography.titleMedium)
                    Text("${booking.scheduledDate} ${booking.scheduledStart} · ${booking.status.displayLabel()}")
                    Text("Booking ID ${booking.id}")
                    PriceText(booking.amountMinorUnits, booking.currencyCode)
                }
            }
            SectionTitle("Grooming history")
            val completed = viewModel.groomingHistory(current.value)
            if (completed.isEmpty()) Text("No completed bookings yet.")
            completed.forEach { booking ->
                Text("${booking.scheduledDate} · ${booking.serviceName} · ${booking.petName}")
            }
        }
    }
}

@Composable
fun BookingDetailScreen(
    customerId: String,
    bookingId: String,
    onOpenLiveMap: () -> Unit = {},
    viewModel: HistoryViewModel = hiltViewModel(),
    engagementViewModel: CustomerEngagementViewModel = hiltViewModel(),
    liveWalkViewModel: CustomerLiveWalkViewModel = hiltViewModel(),
) {
    val detail by viewModel.detail.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val paymentNotice by engagementViewModel.notice.collectAsStateWithLifecycle()
    val busy by engagementViewModel.busy.collectAsStateWithLifecycle()
    val walkSession by remember(bookingId) { liveWalkViewModel.observeWalk(bookingId) }
        .collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(bookingId) { viewModel.loadDetail(customerId, bookingId) }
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
                    badge = "BOOKING",
                    title = booking.serviceName.ifBlank { "Booking" },
                    subtitle = "${booking.scheduledDate} ${booking.scheduledStart} · ${booking.status.displayLabel()}",
                ) {
                    StudioStatusPill(booking.status.displayLabel(), highlighted = booking.status == BookingStatus.IN_PROGRESS)
                }
                StudioSurfaceCard {
                    Text("Booking ID ${booking.id}")
                    Text("${booking.petName} · ${booking.breed}")
                    if (booking.packageName.isNotBlank()) Text("Package ${booking.packageName}")
                    if (booking.addonNames.isNotEmpty()) Text("Add-ons ${booking.addonNames.joinToString()}")
                    Text(booking.addressSummary)
                    if (booking.specialInstructions.isNotBlank()) Text(booking.specialInstructions)
                    PriceText(booking.amountMinorUnits, booking.currencyCode)
                }
                if (message != null) Text(message!!)
                if (paymentNotice != null) Text(paymentNotice!!)
                if (studio.manjupets.model.PaymentEligibility.canCustomerPay(booking.status)) {
                    StudioSurfaceCard {
                        Text("Online payment", style = MaterialTheme.typography.titleMedium)
                        if (engagementViewModel.checkoutConfigured) {
                            Button(
                                onClick = { engagementViewModel.initiatePayment(booking.id) },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Pay Now (Razorpay)") }
                        } else {
                            Text("Online Razorpay checkout is not enabled on this free Spark build. The studio will confirm payment separately.")
                            OutlinedButton(
                                onClick = { engagementViewModel.initiatePayment(booking.id) },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Why payment is unavailable") }
                        }
                    }
                }
                if (booking.status == BookingStatus.REQUESTED) {
                    OutlinedButton(onClick = { viewModel.cancel(customerId, booking.id) }) { Text("Cancel request") }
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
fun AccountScreen(
    profile: UserProfile,
    onAddresses: () -> Unit,
    onRewards: () -> Unit,
    onPaymentsAndReviews: () -> Unit,
    onSignOut: () -> Unit,
) {
    ScreenColumn {
        Text("Account", style = MaterialTheme.typography.headlineMedium)
        StudioCard {
            Text(profile.displayName, style = MaterialTheme.typography.titleMedium)
            Text(profile.email)
            Text(profile.role.name)
        }
        OutlinedButton(onClick = onAddresses, modifier = Modifier.fillMaxWidth()) { Text("Manage addresses") }
        OutlinedButton(onClick = onRewards, modifier = Modifier.fillMaxWidth()) { Text("Memberships, Loyalty & Referrals") }
        OutlinedButton(onClick = onPaymentsAndReviews, modifier = Modifier.fillMaxWidth()) { Text("Payments, Reviews & Alerts") }
        OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
    }
}
