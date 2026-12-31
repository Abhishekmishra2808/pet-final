package studio.manjupets.customer.ui

import studio.manjupets.ui.studioCardOutline
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import studio.manjupets.ui.studioPressScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.model.CatalogueService
import studio.manjupets.model.ServiceAddonOffer
import studio.manjupets.model.ServicePackageOffer
import studio.manjupets.ui.theme.CardWhite
import studio.manjupets.ui.theme.Ink
import studio.manjupets.ui.theme.InkSoft
import studio.manjupets.ui.theme.Orange
import studio.manjupets.ui.theme.OrangeSoft

@Composable
fun CatalogueScreen(
    initialQuery: String,
    initialCategoryId: String = "",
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
            val feed = current.value
            val category = feed.categories.firstOrNull { it.id == initialCategoryId }
            val needle = query.trim().lowercase()
            val categoryServices = feed.services.filter {
                initialCategoryId.isBlank() || it.categoryId == initialCategoryId
            }
            val searched = categoryServices.filter {
                needle.isEmpty() ||
                    it.name.lowercase().contains(needle) ||
                    it.description.lowercase().contains(needle)
            }
            val grouped = groupedPrimaryServices(searched, feed.addons, feed.categories)
            val packages = relevantPackages(
                feed.packages,
                primaryServices(categoryServices, feed.addons),
                category?.name.orEmpty(),
            )
            val addons = relevantAddons(feed.addons, categoryServices)
            ScreenColumn {
                Text(
                    category?.name ?: "Studio services",
                    style = MaterialTheme.typography.headlineLarge,
                    color = Ink,
                )
                Text(
                    categoryIntro(category?.name.orEmpty()),
                    color = InkSoft,
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    query,
                    viewModel::setQuery,
                    label = { Text("Search") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (grouped.isEmpty()) {
                    Text("No published services match this search.", color = InkSoft)
                }
                grouped.forEach { (group, services) ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(group.title, style = MaterialTheme.typography.titleLarge, color = Ink)
                        Text(group.subtitle, color = InkSoft, style = MaterialTheme.typography.bodySmall)
                        services.forEach { service ->
                            CatalogueServiceRow(service = service, onClick = { onBookService(service.id) })
                        }
                    }
                }
                if (packages.isNotEmpty()) {
                    Text("Packages", style = MaterialTheme.typography.titleMedium, color = Ink)
                    packages.forEach { pack ->
                        CataloguePackageRow(pack)
                    }
                }
                if (addons.isNotEmpty()) {
                    Text("Add during booking", style = MaterialTheme.typography.titleMedium, color = Ink)
                    Text(
                        "These extras are added to a main service. They are not booked on their own.",
                        color = InkSoft,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(CardWhite)
                            .studioCardOutline(RoundedCornerShape(18.dp)),
                    ) {
                        addons.forEachIndexed { index, addon ->
                            if (index > 0) {
                                androidx.compose.material3.HorizontalDivider(
                                    color = studio.manjupets.ui.theme.Hairline,
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                )
                            }
                            CatalogueAddonRow(addon)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogueServiceRow(service: CatalogueService, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .studioPressScale(interactionSource)
            .clip(RoundedCornerShape(18.dp))
            .background(CardWhite)
            .studioCardOutline(RoundedCornerShape(18.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(
            painter = painterResource(petImageFor(service.name)),
            contentDescription = service.name,
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(14.dp)),
            contentScale = ContentScale.Crop,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(service.name, style = MaterialTheme.typography.titleMedium, color = Ink)
            Text(serviceSummary(service), color = InkSoft, style = MaterialTheme.typography.bodySmall)
            if (service.description.isNotBlank()) {
                Text(
                    service.description,
                    color = InkSoft,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                formatMinorUnits(service.priceMinorUnits, service.currencyCode),
                color = Orange,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "Book",
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(OrangeSoft)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                color = Orange,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun CataloguePackageRow(pack: ServicePackageOffer) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CardWhite)
            .studioCardOutline(RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(pack.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = Ink)
            Text(formatMinorUnits(pack.priceMinorUnits, pack.currencyCode), color = Orange, fontWeight = FontWeight.SemiBold)
        }
        if (pack.description.isNotBlank()) {
            Text(pack.description, color = InkSoft, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CatalogueAddonRow(addon: ServiceAddonOffer) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(addon.name, modifier = Modifier.weight(1f), color = Ink, style = MaterialTheme.typography.bodyLarge)
        Text(
            "+ ${formatMinorUnits(addon.priceMinorUnits, addon.currencyCode)}",
            color = Ink,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
