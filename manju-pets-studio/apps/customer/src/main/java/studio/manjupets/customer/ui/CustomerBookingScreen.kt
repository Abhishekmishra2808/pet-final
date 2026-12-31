@file:OptIn(ExperimentalMaterial3Api::class)

package studio.manjupets.customer.ui

import androidx.compose.material.icons.outlined.Info
import androidx.compose.foundation.border
import androidx.compose.material3.HorizontalDivider
import studio.manjupets.ui.studioCardBorder
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.model.CatalogueService
import studio.manjupets.model.CheckoutMethod
import studio.manjupets.model.PetProfile
import studio.manjupets.model.ServiceAddonOffer
import studio.manjupets.model.ServiceAddress
import studio.manjupets.model.ServicePackageOffer
import studio.manjupets.model.displayLabel
import studio.manjupets.ui.theme.CardWhite
import studio.manjupets.ui.theme.CreamMuted
import studio.manjupets.ui.theme.Ink
import studio.manjupets.ui.theme.InkSoft
import studio.manjupets.ui.theme.OffWhite
import studio.manjupets.ui.theme.Orange
import studio.manjupets.ui.theme.OrangeSoft
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class BookingStep { PET, SERVICE, DATETIME, REVIEW }

@Composable
fun BookingScreen(
    customerId: String,
    preferredServiceId: String,
    onOpenPets: () -> Unit,
    onOpenAddresses: () -> Unit,
    onOpenBooking: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: BookingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(customerId, preferredServiceId) { viewModel.load(customerId, preferredServiceId) }
    val confirmed = state.confirmed
    if (confirmed != null) {
        BookingConfirmed(
            bookingId = confirmed.id,
            amountMinorUnits = confirmed.amountMinorUnits,
            currencyCode = confirmed.currencyCode,
            paymentMethod = confirmed.paymentMethod,
            onOpenBooking = { onOpenBooking(confirmed.id) },
            onBack = onBack,
        )
        return
    }
    when {
        state.loading -> LoadingBlock()
        state.error != null -> StateMessage("Booking is unavailable", state.error!!) {
            viewModel.load(customerId, preferredServiceId)
        }
        else -> BookingFlowContent(
            state = state,
            viewModel = viewModel,
            customerId = customerId,
            onOpenPets = onOpenPets,
            onOpenAddresses = onOpenAddresses,
            onBack = onBack,
        )
    }
}

@Composable
private fun BookingFlowContent(
    state: BookingUi,
    viewModel: BookingViewModel,
    customerId: String,
    onOpenPets: () -> Unit,
    onOpenAddresses: () -> Unit,
    onBack: () -> Unit,
) {
    val catalogue = state.catalogue ?: return
    var stepIndex by remember { mutableIntStateOf(0) }
    var showCalendar by remember { mutableStateOf(false) }
    var showClock by remember { mutableStateOf(false) }
    var stepError by remember { mutableStateOf<String?>(null) }
    val step = BookingStep.entries[stepIndex]
    val selectedPet = state.pets.firstOrNull { it.id == state.petId }
    val petServices = catalogue.services.filter { service ->
        selectedPet == null || service.petTypes.isEmpty() || selectedPet.petType.name in service.petTypes
    }
    val services = primaryServices(petServices, catalogue.addons).let { primary ->
        val preferred = petServices.firstOrNull { it.id == state.serviceId }
        if (preferred != null && primary.none { it.id == preferred.id }) primary + preferred else primary
    }
    val packages = catalogue.packages.filter { pack ->
        state.serviceId.isBlank() || pack.serviceIds.isEmpty() || state.serviceId in pack.serviceIds
    }
    val selectedServiceName = catalogue.services.firstOrNull { it.id == state.serviceId }?.name.orEmpty()
    val addons = catalogue.addons.filter { addon ->
        (state.serviceId.isBlank() || addon.serviceIds.isEmpty() || state.serviceId in addon.serviceIds) &&
            normalizeOfferName(addon.name) != normalizeOfferName(selectedServiceName)
    }
    val quote = viewModel.quoteLabel()

    BackHandler {
        if (stepIndex > 0) {
            stepError = null
            stepIndex -= 1
        } else {
            onBack()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(OffWhite),
    ) {
        BookingTopBar(
            title = when (step) {
                BookingStep.PET -> "Select pet"
                BookingStep.SERVICE -> "Select service"
                BookingStep.DATETIME -> "Select date & time"
                BookingStep.REVIEW -> "Review booking"
            },
            stepLabel = "${stepIndex + 1} of 4",
            onBack = {
                if (stepIndex > 0) {
                    stepError = null
                    stepIndex -= 1
                } else {
                    onBack()
                }
            },
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StepPips(current = stepIndex)
            when (step) {
                BookingStep.PET -> PetStep(
                    pets = state.pets,
                    selectedPetId = state.petId,
                    breed = state.breed,
                    onSelect = { pet ->
                        viewModel.update {
                            it.copy(
                                petId = pet.id,
                                petType = pet.petType,
                                breed = pet.breed.ifBlank { it.breed },
                                serviceId = if (it.serviceId.isNotBlank() &&
                                    catalogue.services.any { service ->
                                        service.id == it.serviceId &&
                                            (service.petTypes.isEmpty() || pet.petType.name in service.petTypes)
                                    }
                                ) {
                                    it.serviceId
                                } else {
                                    ""
                                },
                                packageId = "",
                                addonIds = emptySet(),
                            )
                        }
                        stepError = null
                    },
                    onBreed = { value -> viewModel.update { it.copy(breed = value) } },
                    onAddPet = onOpenPets,
                )
                BookingStep.SERVICE -> ServiceStep(
                    services = services,
                    categories = catalogue.categories,
                    packages = packages,
                    addons = addons,
                    selectedServiceId = state.serviceId,
                    selectedPackageId = state.packageId,
                    selectedAddonIds = state.addonIds,
                    onSelectService = { service ->
                        viewModel.update {
                            it.copy(
                                serviceId = service.id,
                                packageId = "",
                                addonIds = emptySet(),
                            )
                        }
                        stepError = null
                    },
                    onSelectPackage = { packageId ->
                        viewModel.update { it.copy(packageId = packageId) }
                    },
                    onToggleAddon = { addonId ->
                        viewModel.update { current ->
                            val next = current.addonIds.toMutableSet()
                            if (!next.add(addonId)) next.remove(addonId)
                            current.copy(addonIds = next)
                        }
                    },
                )
                BookingStep.DATETIME -> DateTimeStep(
                    selectedDate = state.date,
                    selectedTime = state.startTime,
                    onSelectDate = { date ->
                        viewModel.update { it.copy(date = date) }
                        stepError = null
                    },
                    onOpenCalendar = { showCalendar = true },
                    onOpenClock = { showClock = true },
                )
                BookingStep.REVIEW -> ReviewStep(
                    pet = selectedPet,
                    serviceName = catalogue.services.firstOrNull { it.id == state.serviceId }?.name.orEmpty(),
                    packageName = catalogue.packages.firstOrNull { it.id == state.packageId }?.name,
                    addonNames = catalogue.addons.filter { it.id in state.addonIds }.map { it.name },
                    date = state.date,
                    startTime = state.startTime,
                    addresses = state.addresses,
                    selectedAddressId = state.addressId,
                    instructions = state.instructions,
                    paymentMethod = state.paymentMethod,
                    quote = quote,
                    onSelectAddress = { addressId ->
                        viewModel.update { it.copy(addressId = addressId) }
                        stepError = null
                    },
                    onAddAddress = onOpenAddresses,
                    onInstructions = { value -> viewModel.update { it.copy(instructions = value) } },
                    onPayment = { method ->
                        viewModel.update { it.copy(paymentMethod = method) }
                        stepError = null
                    },
                    onEditPet = { stepIndex = 0 },
                    onEditService = { stepIndex = 1 },
                    onEditDateTime = { stepIndex = 2 },
                )
            }
            val visibleError = stepError ?: state.submitError
            if (visibleError != null) {
                Text(visibleError, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(88.dp))
        }
        BookingFooter(
            quote = quote,
            subtitle = when (step) {
                BookingStep.PET -> "Choose who this visit is for"
                BookingStep.SERVICE -> "Packages and add-ons are optional"
                BookingStep.DATETIME -> "Pick a date, then a time"
                BookingStep.REVIEW -> "Pay after confirmation"
            },
            primary = when {
                state.submitting -> "Submitting…"
                step == BookingStep.REVIEW -> "Send request"
                step == BookingStep.DATETIME -> "Review booking"
                else -> "Continue"
            },
            enabled = !state.submitting,
            onPrimary = {
                val error = stepValidation(step, state)
                if (error != null) {
                    stepError = error
                    return@BookingFooter
                }
                stepError = null
                if (step == BookingStep.REVIEW) {
                    viewModel.submit(customerId)
                } else {
                    stepIndex += 1
                }
            },
        )
    }

    if (showCalendar) {
        BookingCalendarDialog(
            selectedDate = state.date,
            onDismiss = { showCalendar = false },
            onConfirm = { date ->
                viewModel.update { it.copy(date = date) }
                showCalendar = false
                stepError = null
            },
        )
    }

    if (showClock) {
        BookingClockDialog(
            selectedTime = state.startTime,
            onDismiss = { showClock = false },
            onConfirm = { time ->
                viewModel.update { it.copy(startTime = time) }
                showClock = false
                stepError = null
            },
        )
    }
}

@Composable
private fun BookingTopBar(title: String, stepLabel: String, onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(CardWhite)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Ink)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Ink)
            Text(stepLabel, style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
    }
}

@Composable
private fun StepPips(current: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        repeat(4) { index ->
            Box(
                Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (index <= current) Orange else CreamMuted),
            )
        }
    }
}

@Composable
private fun PetStep(
    pets: List<PetProfile>,
    selectedPetId: String,
    breed: String,
    onSelect: (PetProfile) -> Unit,
    onBreed: (String) -> Unit,
    onAddPet: () -> Unit,
) {
    Text("Who is this booking for?", color = InkSoft)
    if (pets.isEmpty()) {
        EmptyChoice("No pet is saved yet.", "Add a pet", onAddPet)
        return
    }
    pets.forEach { pet ->
        SelectableCard(selected = pet.id == selectedPetId, onClick = { onSelect(pet) }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircleGlyph(Icons.Outlined.Pets)
                Column(Modifier.weight(1f)) {
                    Text(pet.name, style = MaterialTheme.typography.titleMedium, color = Ink)
                    Text(
                        listOf(pet.petType.name.lowercase().replaceFirstChar { it.titlecase(Locale.getDefault()) }, pet.breed)
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        color = InkSoft,
                    )
                }
            }
        }
    }
    OutlinedButton(onClick = onAddPet, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Text("Add another pet")
    }
    val selected = pets.firstOrNull { it.id == selectedPetId }
    if (selected != null && selected.breed.isBlank()) {
        OutlinedTextField(
            breed,
            onBreed,
            label = { Text("Breed") },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ServiceStep(
    services: List<CatalogueService>,
    categories: List<studio.manjupets.model.ServiceCategory>,
    packages: List<ServicePackageOffer>,
    addons: List<ServiceAddonOffer>,
    selectedServiceId: String,
    selectedPackageId: String,
    selectedAddonIds: Set<String>,
    onSelectService: (CatalogueService) -> Unit,
    onSelectPackage: (String) -> Unit,
    onToggleAddon: (String) -> Unit,
) {
    var browsingServices by remember { mutableStateOf(selectedServiceId.isBlank()) }
    val selectedService = services.firstOrNull { it.id == selectedServiceId }
    Text(
        if (selectedService == null || browsingServices) {
            "Choose the main visit. Ears, nails, and similar extras are added after that."
        } else {
            "Add a package or extras if you want."
        },
        color = InkSoft,
    )
    if (services.isEmpty()) {
        Text("No services are available for this pet.", color = InkSoft)
        return
    }
    if (selectedService != null && !browsingServices) {
        SelectableCard(selected = true, onClick = {}) {
            Text(selectedService.name, style = MaterialTheme.typography.titleMedium, color = Ink)
            Text(serviceSummary(selectedService), color = InkSoft, style = MaterialTheme.typography.bodySmall)
            if (selectedService.description.isNotBlank()) {
                Text(selectedService.description, color = InkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(
                formatMinorUnits(selectedService.priceMinorUnits, selectedService.currencyCode),
                color = Orange,
                fontWeight = FontWeight.SemiBold,
            )
        }
    } else {
        groupedPrimaryServices(services, addons, categories).forEach { (group, groupServices) ->
            Text(group.title, style = MaterialTheme.typography.titleSmall, color = Ink)
            groupServices.forEach { service ->
                SelectableCard(
                    selected = service.id == selectedServiceId,
                    onClick = {
                        onSelectService(service)
                        browsingServices = false
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(service.name, style = MaterialTheme.typography.titleMedium, color = Ink)
                            Text(serviceSummary(service), color = InkSoft, style = MaterialTheme.typography.bodySmall)
                            if (service.description.isNotBlank()) {
                                Text(service.description, color = InkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Text(
                            formatMinorUnits(service.priceMinorUnits, service.currencyCode),
                            color = Orange,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
    if (selectedService != null && !browsingServices) {
        OutlinedButton(
            onClick = { browsingServices = true },
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Change service") }
    }
    if (selectedServiceId.isNotBlank() && !browsingServices) {
        SectionTitle("Package")
        SelectableCard(selected = selectedPackageId.isBlank(), onClick = { onSelectPackage("") }) {
            Text("Service only", style = MaterialTheme.typography.titleSmall, color = Ink)
            Text("Use the service price above.", color = InkSoft)
        }
        packages.forEach { pack ->
            SelectableCard(selected = pack.id == selectedPackageId, onClick = { onSelectPackage(pack.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(pack.name, style = MaterialTheme.typography.titleSmall, color = Ink)
                        if (pack.description.isNotBlank()) {
                            Text(pack.description, color = InkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Text(formatMinorUnits(pack.priceMinorUnits, pack.currencyCode), color = Orange, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        SectionTitle("Add-ons")
        if (addons.isEmpty()) {
            Text("No add-ons for this service.", color = InkSoft)
        }
        addons.forEach { addon ->
            SelectableCard(selected = addon.id in selectedAddonIds, onClick = { onToggleAddon(addon.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(addon.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = Ink)
                    Text(formatMinorUnits(addon.priceMinorUnits, addon.currencyCode), color = Orange, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun DateTimeStep(
    selectedDate: String,
    selectedTime: String,
    onSelectDate: (String) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenClock: () -> Unit,
) {
    val stripDates = remember { bookingStripDates() }
    val monthLabel = selectedDate.toLocalDateOrNull()?.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()))
        ?: LocalDate.now().format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()))

    FirstWalkFreeBanner()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = CardWhite,
        border = studioCardBorder(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Select date", style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.weight(1f))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenCalendar)
                        .background(OrangeSoft)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = "Open calendar", tint = Orange, modifier = Modifier.size(18.dp))
                    Text(monthLabel, color = Orange, style = MaterialTheme.typography.labelLarge)
                }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                stripDates.forEach { date ->
                    val iso = date.toString()
                    DateChip(
                        date = date,
                        selected = iso == selectedDate,
                        enabled = true,
                        onClick = { onSelectDate(iso) },
                    )
                }
            }
            Text("Select time", style = MaterialTheme.typography.titleMedium, color = Ink)
            Text("Any time works. Spin the clock to choose.", color = InkSoft)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenClock),
                shape = RoundedCornerShape(18.dp),
                color = if (selectedTime.isBlank()) OffWhite else OrangeSoft,
                border = studioCardBorder(selected = selectedTime.isNotBlank()),
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircleGlyph(Icons.Outlined.Schedule)
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (selectedTime.isBlank()) "Choose a time" else prettyTime(selectedTime),
                            style = MaterialTheme.typography.titleMedium,
                            color = Ink,
                        )
                        Text("Tap to open the clock", color = InkSoft, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewStep(
    pet: PetProfile?,
    serviceName: String,
    packageName: String?,
    addonNames: List<String>,
    date: String,
    startTime: String,
    addresses: List<ServiceAddress>,
    selectedAddressId: String,
    instructions: String,
    paymentMethod: CheckoutMethod?,
    quote: String?,
    onSelectAddress: (String) -> Unit,
    onAddAddress: () -> Unit,
    onInstructions: (String) -> Unit,
    onPayment: (CheckoutMethod) -> Unit,
    onEditPet: () -> Unit,
    onEditService: () -> Unit,
    onEditDateTime: () -> Unit,
) {
    FirstWalkFreeBanner()
    StudioCard {
        SummaryRow("Pet", pet?.name.orEmpty(), onEditPet)
        SummaryRow("Service", listOfNotNull(serviceName, packageName).filter { it.isNotBlank() }.joinToString(" · "), onEditService)
        if (addonNames.isNotEmpty()) {
            Text("Add-ons: ${addonNames.joinToString()}", color = InkSoft)
        }
        SummaryRow(
            "When",
            listOf(prettyDate(date), prettyTime(startTime)).filter { it.isNotBlank() }.joinToString(" · "),
            onEditDateTime,
        )
        if (quote != null) {
            Text(quote, color = Orange, style = MaterialTheme.typography.titleMedium)
        }
        Text("We'll confirm your booking shortly.", color = InkSoft, style = MaterialTheme.typography.bodySmall)
    }
    SectionTitle("Service address")
    if (addresses.isEmpty()) {
        EmptyChoice("No service address is saved.", "Add an address", onAddAddress)
    }
    addresses.forEach { address ->
        SelectableCard(selected = address.id == selectedAddressId, onClick = { onSelectAddress(address.id) }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircleGlyph(Icons.Outlined.LocationOn)
                Column(Modifier.weight(1f)) {
                    Text(address.label.ifBlank { address.city }, style = MaterialTheme.typography.titleSmall, color = Ink)
                    Text(address.summary(), color = InkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    if (addresses.isNotEmpty()) {
        OutlinedButton(onClick = onAddAddress, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("Add another address")
        }
    }
    OutlinedTextField(
        instructions,
        onInstructions,
        label = { Text("Note for the studio (optional)") },
        modifier = Modifier.fillMaxWidth(),
        minLines = 3,
    )
    SectionTitle("Payment method")
    Text("Choose UPI, card, or cash. Payment opens after your booking is confirmed.", color = InkSoft)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        CheckoutMethod.entries.forEach { method ->
            val selected = paymentMethod == method
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onPayment(method) },
                shape = RoundedCornerShape(16.dp),
                color = if (selected) OrangeSoft else CardWhite,
                border = studioCardBorder(selected),
            ) {
                Text(
                    method.displayLabel(),
                    modifier = Modifier.padding(vertical = 14.dp),
                    color = Ink,
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun BookingFooter(
    quote: String?,
    subtitle: String,
    primary: String,
    enabled: Boolean,
    onPrimary: () -> Unit,
) {
    Surface(color = CardWhite) {
        Column {
        HorizontalDivider(color = studio.manjupets.ui.theme.CardBorder)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(quote ?: "Price after selection", style = MaterialTheme.typography.titleMedium, color = Ink)
                Text(subtitle, color = Orange, style = MaterialTheme.typography.bodySmall)
            }
            studio.manjupets.ui.StudioButton(
                onClick = onPrimary,
                enabled = enabled,
                modifier = Modifier.height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Orange),
            ) {
                Text(primary)
            }
        }
        }
    }
}

@Composable
private fun BookingCalendarDialog(
    selectedDate: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val today = LocalDate.now()
    val initial = selectedDate.toLocalDateOrNull() ?: today
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.toUtcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val date = utcTimeMillis.toUtcLocalDate()
                return !date.isBefore(today)
            }

            override fun isSelectableYear(year: Int): Boolean = year >= today.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val picked = datePickerState.selectedDateMillis?.toUtcLocalDate() ?: return@TextButton
                    onConfirm(picked.toString())
                },
                enabled = datePickerState.selectedDateMillis != null,
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = datePickerState, showModeToggle = false)
    }
}

@Composable
private fun BookingClockDialog(
    selectedTime: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val initial = selectedTime.toLocalTimeOrNull() ?: LocalTime.now().withSecond(0).withNano(0)
    val timePickerState = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = false,
    )
    // Plain Dialog + Surface: the M3 TimePickerDialog wrapper rendered a grey container
    // on this Material version even with containerColor set.
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CardWhite,
            tonalElevation = 0.dp,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            Column(
                Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "Choose a time",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                )
                TimePicker(
                    state = timePickerState,
                    colors = androidx.compose.material3.TimePickerDefaults.colors(
                        containerColor = CardWhite,
                        clockDialColor = OffWhite,
                        timeSelectorUnselectedContainerColor = OffWhite,
                        periodSelectorUnselectedContainerColor = CardWhite,
                    ),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    TextButton(
                        onClick = {
                            onConfirm(LocalTime.of(timePickerState.hour, timePickerState.minute).format(DateTimeFormatter.ofPattern("HH:mm")))
                        },
                    ) { Text("OK") }
                }
            }
        }
    }
}

@Composable
private fun FirstWalkFreeBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(OrangeSoft)
            .border(1.dp, Orange.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = Orange, modifier = Modifier.size(22.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "Pay after confirmation",
                color = Ink,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Send your request first. Payment appears on Home and in Bookings after confirmation.",
                color = InkSoft,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun BookingConfirmed(
    bookingId: String,
    amountMinorUnits: Long,
    currencyCode: String,
    paymentMethod: String,
    onOpenBooking: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(OffWhite)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        FirstWalkFreeBanner()
        Spacer(Modifier.height(16.dp))
        Text("Request received", style = MaterialTheme.typography.headlineMedium, color = Ink)
        Spacer(Modifier.height(8.dp))
        Text("Booking ID $bookingId", color = InkSoft)
        PriceText(amountMinorUnits, currencyCode)
        Spacer(Modifier.height(8.dp))
        Text(
            "We'll review this request. After a walker is assigned, pay by ${paymentMethod.ifBlank { "the selected method" }} from Home or Bookings.",
            color = InkSoft,
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onOpenBooking, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("View booking") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Back to home") }
    }
}

@Composable
private fun SelectableCard(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) OrangeSoft else CardWhite,
        border = studioCardBorder(selected),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) Orange else CardWhite)
                    .border(1.5.dp, if (selected) Orange else studio.manjupets.ui.theme.BorderGray, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
private fun DateChip(date: LocalDate, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val background = when {
        selected -> Orange
        enabled -> CardWhite
        else -> CreamMuted
    }
    val content = when {
        selected -> Color.White
        enabled -> Ink
        else -> InkSoft
    }
    Column(
        modifier = Modifier
            .width(72.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(date.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault())), color = content, style = MaterialTheme.typography.labelMedium)
        Text(date.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())), color = content, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SummaryRow(label: String, value: String, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = InkSoft, style = MaterialTheme.typography.bodySmall)
            Text(value.ifBlank { "Not selected" }, color = Ink, style = MaterialTheme.typography.titleSmall)
        }
        TextButton(onClick = onEdit) { Text("Edit") }
    }
}

@Composable
private fun EmptyChoice(message: String, action: String, onAction: () -> Unit) {
    StudioCard {
        Text(message, color = InkSoft)
        OutlinedButton(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun CircleGlyph(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(OrangeSoft),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Orange)
    }
}

private fun stepValidation(step: BookingStep, state: BookingUi): String? = when (step) {
    BookingStep.PET -> when {
        state.petId.isBlank() -> "Select a pet to continue."
        state.breed.isBlank() -> "Enter the breed to continue."
        else -> null
    }
    BookingStep.SERVICE -> if (state.serviceId.isBlank()) "Select a service to continue." else null
    BookingStep.DATETIME -> when {
        state.date.isBlank() -> "Select a date."
        state.startTime.isBlank() -> "Choose a time on the clock."
        else -> null
    }
    BookingStep.REVIEW -> when {
        state.addressId.isBlank() -> "Select a service address."
        state.paymentMethod == null -> "Select UPI, card, or cash."
        else -> null
    }
}

private fun bookingStripDates(): List<LocalDate> {
    val today = LocalDate.now()
    return (0..13).map { today.plusDays(it.toLong()) }
}

private fun String.toLocalDateOrNull(): LocalDate? = runCatching { LocalDate.parse(this) }.getOrNull()

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toUtcLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private fun prettyDate(raw: String): String =
    raw.toLocalDateOrNull()?.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())) ?: raw

private fun prettyTime(raw: String): String {
    val parsed = raw.toLocalTimeOrNull()
    return parsed?.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())) ?: raw
}

private fun String.toLocalTimeOrNull(): LocalTime? =
    runCatching { LocalTime.parse(this) }.getOrNull()
        ?: runCatching { LocalTime.parse(this, DateTimeFormatter.ofPattern("H:mm")) }.getOrNull()
