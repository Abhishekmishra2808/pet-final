package studio.manjupets.customer.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import studio.manjupets.ui.studioCardOutline
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import studio.manjupets.customer.R
import studio.manjupets.customer.data.HomeFeed
import studio.manjupets.model.ServiceCategory
import studio.manjupets.model.UserProfile
import studio.manjupets.ui.theme.CardWhite
import studio.manjupets.ui.theme.Ink
import studio.manjupets.ui.theme.InkSoft
import studio.manjupets.ui.theme.Orange
import studio.manjupets.ui.theme.OrangeSoft

@Composable
fun HomeScreen(
    profile: UserProfile,
    onSearch: (String) -> Unit,
    onBook: () -> Unit,
    onOpenService: (String) -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenAccount: () -> Unit,
    onOpenRewards: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenBooking: (String) -> Unit = {},
    onPayBooking: (String) -> Unit = onOpenBooking,
    onOpenMenu: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val duePayments by viewModel.duePayments.collectAsStateWithLifecycle()
    val activeWalks by viewModel.activeWalks.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    LaunchedEffect(profile.uid) { viewModel.refresh(profile.uid) }

    when (val current = state) {
        LoadState.Loading -> LoadingBlock()
        is LoadState.Failed -> StateMessage("Home could not load", current.message) { viewModel.refresh(profile.uid) }
        is LoadState.Empty -> HomeReady(
            profile = profile,
            query = query,
            onQuery = { query = it },
            feed = HomeFeed(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), null),
            emptyMessage = current.message,
            onMenu = onOpenMenu,
            onSearch = onSearch,
            onBook = onBook,
            onOpenService = onOpenService,
            onOpenCategory = onOpenCategory,
            onOpenAccount = onOpenAccount,
            onOpenRewards = onOpenRewards,
            onOpenBooking = onOpenBooking,
            onPayBooking = onPayBooking,
            duePayments = duePayments,
            activeWalks = activeWalks,
            onRefresh = { viewModel.refresh(profile.uid) },
        )
        is LoadState.Ready -> HomeReady(
            profile = profile,
            query = query,
            onQuery = { query = it },
            feed = current.value,
            emptyMessage = null,
            onMenu = onOpenMenu,
            onSearch = onSearch,
            onBook = onBook,
            onOpenService = onOpenService,
            onOpenCategory = onOpenCategory,
            onOpenAccount = onOpenAccount,
            onOpenRewards = onOpenRewards,
            onOpenBooking = onOpenBooking,
            onPayBooking = onPayBooking,
            duePayments = duePayments,
            activeWalks = activeWalks,
            onRefresh = { viewModel.refresh(profile.uid) },
        )
    }
}

@Composable
private fun HomeReady(
    profile: UserProfile,
    query: String,
    onQuery: (String) -> Unit,
    feed: HomeFeed,
    emptyMessage: String?,
    onMenu: () -> Unit,
    onSearch: (String) -> Unit,
    onBook: () -> Unit,
    onOpenService: (String) -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenAccount: () -> Unit,
    onOpenRewards: () -> Unit,
    onOpenBooking: (String) -> Unit,
    onPayBooking: (String) -> Unit,
    duePayments: List<studio.manjupets.model.CustomerBooking>,
    activeWalks: List<studio.manjupets.model.CustomerBooking>,
    onRefresh: () -> Unit,
) {
    val slides = buildList {
        add(PromoSlide("Pet Grooming services at Home", R.drawable.img_grooming))
        add(PromoSlide("Dog Walking with live tracking", R.drawable.img_walk))
        add(PromoSlide("Pet Boarding you can trust", R.drawable.img_boarding))
        feed.offers.take(2).forEach { offer ->
            add(PromoSlide(offer.title, petImageFor(offer.title)))
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(studio.manjupets.ui.theme.OffWhite)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
    ) {
        HomeTopBar(profile.displayName, onMenu, onOpenAccount)
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            placeholder = { Text("Search services") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = InkSoft) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CardWhite,
                unfocusedContainerColor = CardWhite,
                focusedBorderColor = Orange,
                unfocusedBorderColor = studio.manjupets.ui.theme.CardBorder,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(14.dp))
        PromoCarousel(slides = slides, onBook = onBook)
        if (activeWalks.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            activeWalks.forEach { booking ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clickable { onOpenBooking(booking.id) },
                    shape = RoundedCornerShape(20.dp),
                    color = Orange,
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Live walk in progress", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        Text("${booking.petName} · ${booking.serviceName}", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Tap to open the live map.", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall)
                        Button(
                            onClick = { onOpenBooking(booking.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Orange),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Open live walk") }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        if (duePayments.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            duePayments.forEach { booking ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .studioCardOutline()
                        .clickable { onOpenBooking(booking.id) },
                    shape = RoundedCornerShape(14.dp),
                    color = CardWhite,
                ) {
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        Box(Modifier.width(5.dp).fillMaxHeight().background(Orange))
                        Row(
                            Modifier.padding(14.dp).weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("PAYMENT DUE", color = Orange, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text(booking.serviceName, color = Ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${formatMinorUnits(booking.amountMinorUnits, booking.currencyCode)} · ${booking.paymentMethod.ifBlank { "UPI" }}",
                                    color = InkSoft,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Button(
                                onClick = { onPayBooking(booking.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = Orange, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                            ) { Text("Pay now", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        MembershipBanner(onJoin = onOpenRewards)
        Spacer(Modifier.height(18.dp))
        Text(
            "At-Home Services",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = Ink,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        if (feed.categories.isEmpty()) {
            Text(
                "Categories appear here after they are published.",
                color = InkSoft,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        } else {
            feed.categories.groupBy(::categoryGroup).forEach { (group, categories) ->
                Text(
                    group,
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                    modifier = Modifier.padding(start = 20.dp, top = 14.dp, end = 20.dp),
                )
                Text(
                    if (group == "Wellness") "Care & routine" else "Studio care",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSoft,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                )
                CategoryGrid(categories = categories, onOpenCategory = onOpenCategory)
            }
        }
        if (feed.featuredServices.isNotEmpty()) {
            SectionLabel("Popular Services")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                feed.featuredServices.forEach { service ->
                    Column(
                        modifier = Modifier
                            .width(168.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(CardWhite)
                            .studioCardOutline(RoundedCornerShape(18.dp))
                            .clickable { onOpenService(service.id) },
                    ) {
                        Image(
                            painter = painterResource(petImageFor(service.name)),
                            contentDescription = service.name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(108.dp),
                            contentScale = ContentScale.Crop,
                        )
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(service.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            PriceText(service.priceMinorUnits, service.currencyCode)
                        }
                    }
                }
            }
        }
        if (feed.popularPackages.isNotEmpty()) {
            SectionLabel("Popular packages")
            feed.popularPackages.forEach { pack ->
                PhotoOfferCard(
                    title = pack.name,
                    body = pack.description,
                    image = petImageFor(pack.name),
                    trailing = formatMinorUnits(pack.priceMinorUnits, pack.currencyCode),
                    onClick = onBook,
                )
            }
        }
        if (feed.testimonials.isNotEmpty()) {
            SectionLabel("Customer reviews")
            feed.testimonials.forEach { review ->
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(CardWhite)
                        .studioCardOutline(RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(review.rating.coerceIn(0, 5)) {
                            Icon(Icons.Outlined.Star, contentDescription = null, tint = Orange, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(review.customerName, style = MaterialTheme.typography.titleSmall)
                    Text(review.comment, color = InkSoft)
                }
            }
        }
        val contact = feed.contact
        if (contact != null) {
            SectionLabel("Contact and support")
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CardWhite)
                    .studioCardOutline(RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(contact.studioName.ifBlank { "Manju Pets Studio" }, style = MaterialTheme.typography.titleMedium)
                if (contact.phone.isNotBlank()) ContactLine(Icons.Outlined.Call, contact.phone)
                if (contact.email.isNotBlank()) ContactLine(Icons.Outlined.Email, contact.email)
                if (contact.address.isNotBlank()) ContactLine(Icons.Outlined.LocationOn, contact.address)
                if (contact.supportNote.isNotBlank()) Text(contact.supportNote, color = InkSoft)
            }
        }
        if (emptyMessage != null) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Nothing published yet", style = MaterialTheme.typography.titleMedium)
                Text(emptyMessage, color = InkSoft)
                OutlinedButton(onClick = onRefresh) { Text("Refresh") }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun HomeTopBar(displayName: String, onMenu: () -> Unit, onOpenAccount: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onMenu) {
            Icon(Icons.Outlined.Menu, contentDescription = "Menu", tint = Ink)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Manju Pets", style = MaterialTheme.typography.headlineSmall, color = Ink)
            Text("Pet  ·  Parent  ·  Partner", style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(OrangeSoft)
                .clickable(onClick = onOpenAccount),
            contentAlignment = Alignment.Center,
        ) {
            Text(displayName.take(1).uppercase(), color = Orange, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PromoCarousel(slides: List<PromoSlide>, onBook: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { slides.size })
    LaunchedEffect(slides.size) {
        if (slides.size < 2) return@LaunchedEffect
        while (true) {
            delay(4200)
            val next = (pagerState.currentPage + 1) % slides.size
            pagerState.animateScrollToPage(next)
        }
    }
    HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(start = 20.dp, end = 52.dp),
        pageSpacing = 12.dp,
    ) { page ->
        val slide = slides[page]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Orange)
                .clickable(onClick = onBook),
        ) {
            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(slide.title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                studio.manjupets.ui.StudioButton(
                    onClick = onBook,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Ink),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                ) { Text(slide.action) }
            }
            Image(
                painter = painterResource(slide.image),
                contentDescription = slide.title,
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun MembershipBanner(onJoin: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFFFFF1E6))
            .clickable(onClick = onJoin)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Save more with studio rewards", style = MaterialTheme.typography.titleSmall, color = Ink)
            Text("Loyalty points, referrals, and member offers.", color = InkSoft, style = MaterialTheme.typography.bodySmall)
            Button(
                onClick = onJoin,
                colors = ButtonDefaults.buttonColors(containerColor = Orange),
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            ) { Text("Join now") }
        }
        Image(
            painter = painterResource(R.drawable.img_dog),
            contentDescription = "Studio rewards",
            modifier = Modifier
                .size(78.dp)
                .clip(RoundedCornerShape(16.dp)),
            contentScale = ContentScale.Crop,
        )
    }
}

@Composable
private fun CategoryGrid(categories: List<ServiceCategory>, onOpenCategory: (String) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        categories.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { category ->
                    CategoryTile(
                        category = category,
                        badge = if (category.sortOrder <= 1) "Popular" else "New",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenCategory(category.id) },
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CategoryTile(category: ServiceCategory, badge: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(CardWhite)
            .studioCardOutline(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box {
            Image(
                painter = painterResource(petImageFor(category.name)),
                contentDescription = category.name,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Orange)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(badge, color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
        Text(
            category.name,
            style = MaterialTheme.typography.labelMedium,
            color = Ink,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PhotoOfferCard(
    title: String,
    body: String,
    image: Int,
    trailing: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CardWhite)
            .studioCardOutline(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(image),
            contentDescription = title,
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(14.dp)),
            contentScale = ContentScale.Crop,
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, color = InkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(trailing, color = Orange, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = Ink,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun ContactLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = Orange)
        Text(text)
    }
}

@Composable
private fun DrawerRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Filled.Pets, contentDescription = null, tint = Orange)
        Text(label, style = MaterialTheme.typography.titleSmall, color = Ink)
    }
}

/** Side menu for the customer app; hosted at the app root so it covers the bottom navigation. */
@Composable
fun CustomerDrawerSheet(
    displayName: String,
    onOpenRewards: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenAccount: () -> Unit,
    onBook: () -> Unit,
) {
    ModalDrawerSheet(drawerContainerColor = CardWhite) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(
                painter = painterResource(R.drawable.img_welcome),
                contentDescription = "Manju Pets",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(18.dp)),
                contentScale = ContentScale.Crop,
            )
            Text("Manju Pets Studio", style = MaterialTheme.typography.titleLarge, color = Ink)
            Text(displayName, color = InkSoft)
            Spacer(Modifier.height(8.dp))
            DrawerRow("Refer & Earn", onOpenRewards)
            DrawerRow("Support", onOpenSupport)
            DrawerRow("My Profile", onOpenAccount)
            DrawerRow("Book a service", onBook)
        }
    }
}
