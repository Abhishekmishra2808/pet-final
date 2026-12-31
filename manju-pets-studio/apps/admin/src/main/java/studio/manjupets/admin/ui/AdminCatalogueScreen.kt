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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.model.CatalogueService
import studio.manjupets.model.PetType
import studio.manjupets.model.ServiceAddonOffer
import studio.manjupets.model.ServiceCategory
import studio.manjupets.model.ServicePackageOffer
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

private enum class CatalogueTab(val label: String) {
    CATEGORIES("Categories"),
    SERVICES("Services"),
    PACKAGES("Packages"),
    ADDONS("Add-ons"),
}

@Composable
fun AdminCatalogueScreen(
    viewModel: AdminCatalogueViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(CatalogueTab.SERVICES) }

    when (val current = state) {
        AdminLoadState.Loading -> StudioLoadingBlock("Loading live catalogue...")
        is AdminLoadState.Empty -> StudioStateMessage("Catalogue", current.message, "Refresh", viewModel::refresh)
        is AdminLoadState.Failed -> StudioStateMessage("Catalogue unavailable", current.message, "Retry", viewModel::refresh)
        is AdminLoadState.Ready -> {
            val catalog = current.value
            StudioScrollScreen {
                StudioSectionHeader("Service catalogue")
                Text(
                    "Changes saved here update the Customer App immediately without an APK release.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSoft,
                )

                notice?.let { msg ->
                    StudioSurfaceCard {
                        Text(msg, color = Gold)
                        OutlinedButton(onClick = viewModel::clearNotice) { Text("Dismiss") }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    CatalogueTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab.label, maxLines = 1, softWrap = false) },
                        )
                    }
                }

                when (activeTab) {
                    CatalogueTab.CATEGORIES -> CategoriesEditor(catalog.categories, busy, viewModel::saveCategory)
                    CatalogueTab.SERVICES -> ServicesEditor(
                        categories = catalog.categories,
                        services = catalog.services,
                        busy = busy,
                        onSave = viewModel::saveService,
                        onToggleActive = viewModel::toggleServiceActive,
                    )
                    CatalogueTab.PACKAGES -> PackagesEditor(catalog.services, catalog.packages, busy, viewModel::savePackage)
                    CatalogueTab.ADDONS -> AddonsEditor(catalog.services, catalog.addons, busy, viewModel::saveAddon)
                }
            }
        }
    }
}

@Composable
private fun CategoriesEditor(
    categories: List<ServiceCategory>,
    busy: Boolean,
    onSave: (ServiceCategory) -> Unit,
) {
    var editingId by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf("0") }
    var active by remember { mutableStateOf(true) }

    StudioSurfaceCard {
        StudioSectionHeader(if (editingId.isBlank()) "Add Category" else "Edit Category")
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Category name (e.g., Dog Grooming)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = sortOrder, onValueChange = { sortOrder = it }, label = { Text("Sort order") }, modifier = Modifier.fillMaxWidth())
        SwitchRow("Active", active) { active = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    onSave(ServiceCategory(editingId, name, sortOrder.toIntOrNull() ?: 0, active))
                    editingId = ""; name = ""; sortOrder = "0"; active = true
                },
                enabled = !busy,
                modifier = Modifier.weight(1f),
            ) { Text("Save Category") }
            if (editingId.isNotBlank()) {
                OutlinedButton(onClick = { editingId = ""; name = ""; sortOrder = "0"; active = true }) { Text("Clear") }
            }
        }
    }

    categories.forEach { cat ->
        StudioSurfaceCard {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                androidx.compose.foundation.layout.Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("${cat.sortOrder}. ${cat.name}", style = MaterialTheme.typography.titleMedium)
                    StudioStatusPill(if (cat.active) "Active" else "Inactive", highlighted = cat.active)
                }
                OutlinedButton(onClick = {
                    editingId = cat.id; name = cat.name; sortOrder = cat.sortOrder.toString(); active = cat.active
                }) { Text("Edit") }
            }
        }
    }
}

@Composable
private fun ServicesEditor(
    categories: List<ServiceCategory>,
    services: List<CatalogueService>,
    busy: Boolean,
    onSave: (CatalogueService) -> Unit,
    onToggleActive: (String, Boolean) -> Unit,
) {
    var editingId by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf(categories.firstOrNull()?.id.orEmpty()) }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("60") }
    var priceMajor by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("INR") }
    var selectedPetTypes by remember { mutableStateOf(setOf(PetType.DOG.name)) }
    var active by remember { mutableStateOf(true) }
    var featured by remember { mutableStateOf(false) }

    StudioSurfaceCard {
        StudioSectionHeader(if (editingId.isBlank()) "Add Service" else "Edit Service")
        if (categories.isEmpty()) {
            Text("Create at least one category in the Categories tab first.", color = InkSoft)
        } else {
            Text("Category", style = MaterialTheme.typography.labelMedium, color = InkSoft)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                categories.take(6).forEach { cat ->
                    FilterChip(
                        selected = categoryId == cat.id,
                        onClick = { categoryId = cat.id },
                        label = { Text(cat.name, maxLines = 1, softWrap = false) },
                    )
                }
            }
        }
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Service name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text("Duration (min)") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = priceMajor, onValueChange = { priceMajor = it }, label = { Text("Price (e.g. 999.00)") }, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text("Currency (3 letters, e.g. INR)") }, modifier = Modifier.fillMaxWidth())
        Text("Eligible pet types", style = MaterialTheme.typography.labelMedium, color = InkSoft)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            PetType.entries.forEach { pt ->
                val picked = pt.name in selectedPetTypes
                FilterChip(
                    selected = picked,
                    onClick = {
                        selectedPetTypes = if (picked) selectedPetTypes - pt.name else selectedPetTypes + pt.name
                    },
                    label = { Text(pt.name, maxLines = 1, softWrap = false) },
                )
            }
        }
        SwitchRow("Active in customer app", active) { active = it }
        SwitchRow("Featured on home screen", featured) { featured = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val minor = parseMajorToMinorUnits(priceMajor) ?: -1L
                    onSave(
                        CatalogueService(
                            id = editingId,
                            categoryId = categoryId,
                            name = name,
                            description = description,
                            petTypes = selectedPetTypes.toList(),
                            durationMinutes = duration.toIntOrNull() ?: 0,
                            priceMinorUnits = minor,
                            currencyCode = currency,
                            active = active,
                            featured = featured,
                        ),
                    )
                    editingId = ""; name = ""; description = ""; priceMajor = ""
                },
                enabled = !busy,
                modifier = Modifier.weight(1f),
            ) { Text("Save Service") }
            if (editingId.isNotBlank()) {
                OutlinedButton(onClick = { editingId = ""; name = ""; description = ""; priceMajor = "" }) { Text("Clear") }
            }
        }
    }

    services.forEach { svc ->
        StudioSurfaceCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(svc.name, style = MaterialTheme.typography.titleMedium)
                StudioStatusPill(if (svc.active) "Active" else "Inactive", highlighted = svc.active)
            }
            Text(
                "${formatCurrencyMinorUnits(svc.priceMinorUnits, svc.currencyCode)} · ${svc.durationMinutes} min · ${svc.petTypes.joinToString("/")}",
                color = Gold,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (svc.description.isNotBlank()) {
                Text(svc.description, style = MaterialTheme.typography.bodySmall, color = InkSoft)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    editingId = svc.id
                    categoryId = svc.categoryId
                    name = svc.name
                    description = svc.description
                    duration = svc.durationMinutes.toString()
                    priceMajor = minorUnitsToMajorInput(svc.priceMinorUnits)
                    currency = svc.currencyCode
                    selectedPetTypes = svc.petTypes.toSet()
                    active = svc.active
                    featured = svc.featured
                }) { Text("Edit") }
                OutlinedButton(onClick = { onToggleActive(svc.id, !svc.active) }, enabled = !busy) {
                    Text(if (svc.active) "Deactivate" else "Activate")
                }
            }
        }
    }
}

@Composable
private fun PackagesEditor(
    services: List<CatalogueService>,
    packages: List<ServicePackageOffer>,
    busy: Boolean,
    onSave: (ServicePackageOffer) -> Unit,
) {
    var editingId by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priceMajor by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("INR") }
    var includedIds by remember { mutableStateOf(setOf<String>()) }
    var active by remember { mutableStateOf(true) }
    var popular by remember { mutableStateOf(false) }

    StudioSurfaceCard {
        StudioSectionHeader(if (editingId.isBlank()) "Add Package" else "Edit Package")
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Package name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(value = priceMajor, onValueChange = { priceMajor = it }, label = { Text("Price (e.g. 1999.00)") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text("Currency") }, modifier = Modifier.weight(1f))
        }
        if (services.isNotEmpty()) {
            Text("Included services (optional filter)", style = MaterialTheme.typography.labelMedium, color = InkSoft)
            services.take(8).forEach { svc ->
                val picked = svc.id in includedIds
                FilterChip(
                    selected = picked,
                    onClick = { includedIds = if (picked) includedIds - svc.id else includedIds + svc.id },
                    label = { Text(svc.name, maxLines = 1, softWrap = false) },
                )
            }
        }
        SwitchRow("Active", active) { active = it }
        SwitchRow("Popular on home screen", popular) { popular = it }
        Button(
            onClick = {
                val minor = parseMajorToMinorUnits(priceMajor) ?: -1L
                onSave(ServicePackageOffer(editingId, name, description, includedIds.toList(), minor, currency, active, popular))
                editingId = ""; name = ""; description = ""; priceMajor = ""; includedIds = emptySet()
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save Package") }
    }

    packages.forEach { pack ->
        StudioSurfaceCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(pack.name, style = MaterialTheme.typography.titleMedium)
                StudioStatusPill(if (pack.active) "Active" else "Inactive", highlighted = pack.active)
            }
            Text(formatCurrencyMinorUnits(pack.priceMinorUnits, pack.currencyCode), color = Gold)
            OutlinedButton(onClick = {
                editingId = pack.id
                name = pack.name
                description = pack.description
                priceMajor = minorUnitsToMajorInput(pack.priceMinorUnits)
                currency = pack.currencyCode
                includedIds = pack.serviceIds.toSet()
                active = pack.active
                popular = pack.popular
            }) { Text("Edit") }
        }
    }
}

@Composable
private fun AddonsEditor(
    services: List<CatalogueService>,
    addons: List<ServiceAddonOffer>,
    busy: Boolean,
    onSave: (ServiceAddonOffer) -> Unit,
) {
    var editingId by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var priceMajor by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("INR") }
    var serviceIds by remember { mutableStateOf(setOf<String>()) }
    var active by remember { mutableStateOf(true) }

    StudioSurfaceCard {
        StudioSectionHeader(if (editingId.isBlank()) "Add Add-on" else "Edit Add-on")
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Add-on name") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(value = priceMajor, onValueChange = { priceMajor = it }, label = { Text("Price (e.g. 299.00)") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text("Currency") }, modifier = Modifier.weight(1f))
        }
        if (services.isNotEmpty()) {
            Text("Applicable services (leave empty for all)", style = MaterialTheme.typography.labelMedium, color = InkSoft)
            services.take(8).forEach { svc ->
                val picked = svc.id in serviceIds
                FilterChip(
                    selected = picked,
                    onClick = { serviceIds = if (picked) serviceIds - svc.id else serviceIds + svc.id },
                    label = { Text(svc.name, maxLines = 1, softWrap = false) },
                )
            }
        }
        SwitchRow("Active", active) { active = it }
        Button(
            onClick = {
                val minor = parseMajorToMinorUnits(priceMajor) ?: -1L
                onSave(ServiceAddonOffer(editingId, name, serviceIds.toList(), minor, currency, active))
                editingId = ""; name = ""; priceMajor = ""; serviceIds = emptySet()
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save Add-on") }
    }

    addons.forEach { addon ->
        StudioSurfaceCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(addon.name, style = MaterialTheme.typography.titleMedium)
                StudioStatusPill(if (addon.active) "Active" else "Inactive", highlighted = addon.active)
            }
            Text(formatCurrencyMinorUnits(addon.priceMinorUnits, addon.currencyCode), color = Gold)
            OutlinedButton(onClick = {
                editingId = addon.id
                name = addon.name
                priceMajor = minorUnitsToMajorInput(addon.priceMinorUnits)
                currency = addon.currencyCode
                serviceIds = addon.serviceIds.toSet()
                active = addon.active
            }) { Text("Edit") }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun parseMajorToMinorUnits(input: String): Long? {
    val parsed = input.trim().toDoubleOrNull() ?: return null
    if (parsed < 0.0) return null
    return (parsed * 100.0).roundToLong()
}

private fun minorUnitsToMajorInput(minorUnits: Long): String {
    val major = minorUnits / 100
    val minor = (minorUnits % 100).toString().padStart(2, '0')
    return "$major.$minor"
}
