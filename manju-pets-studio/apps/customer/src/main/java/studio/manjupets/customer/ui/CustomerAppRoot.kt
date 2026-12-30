package studio.manjupets.customer.ui

import androidx.activity.compose.BackHandler
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.DrawerValue
import android.net.Uri
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import studio.manjupets.model.UserProfile

@Composable
fun CustomerAppRoot(profile: UserProfile, onSignOut: () -> Unit) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route.orEmpty()
    val hideBar = route.startsWith("live-walk/") || route == "book" || route.startsWith("book?")
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    fun closeDrawerThen(action: () -> Unit) {
        scope.launch { drawerState.close() }
        action()
    }
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            CustomerDrawerSheet(
                displayName = profile.displayName,
                onOpenRewards = { closeDrawerThen { navController.navigate("rewards") } },
                onOpenSupport = { closeDrawerThen { navController.navigate("account") } },
                onOpenAccount = { closeDrawerThen { navController.navigateTab("account") } },
                onBook = { closeDrawerThen { navController.navigate("book") } },
            )
        },
    ) {
    Scaffold(
        bottomBar = {
            if (!hideBar) {
                CustomerBottomBar(
                    selected = when {
                        route == "home" -> "home"
                        route == "bookings" || route.startsWith("booking/") -> "bookings"
                        route == "payments" -> "alerts"
                        route in setOf("account", "addresses", "rewards", "pets") -> "me"
                        else -> ""
                    },
                    onHome = { navController.navigateTab("home") },
                    onBookings = { navController.navigateTab("bookings") },
                    onBook = { navController.navigate("book") },
                    onAlerts = { navController.navigateTab("payments") },
                    onMe = { navController.navigateTab("account") },
                )
            }
        },
    ) { padding ->
        NavHost(
            navController,
            startDestination = "home",
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 14 } },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(220)) { -it / 14 } },
            popExitTransition = { fadeOut(tween(160)) + slideOutHorizontally(tween(180)) { it / 14 } },
        ) {
            composable("home") {
                HomeScreen(
                    profile = profile,
                    onSearch = { query -> navController.navigate("services?q=${Uri.encode(query)}") },
                    onBook = { navController.navigate("book") },
                    onOpenService = { serviceId -> navController.navigate("book?serviceId=$serviceId") },
                    onOpenCategory = { categoryId -> navController.navigate("services?categoryId=$categoryId") },
                    onOpenAccount = { navController.navigateTab("account") },
                    onOpenRewards = { navController.navigate("rewards") },
                    onOpenSupport = { navController.navigate("account") },
                    onOpenBooking = { bookingId -> navController.navigate("booking/$bookingId") },
                    onPayBooking = { bookingId -> navController.navigate("booking/$bookingId?pay=1") },
                    onOpenMenu = { scope.launch { drawerState.open() } },
                )
            }
            composable("services") {
                CatalogueScreen(initialQuery = "", onBookService = { navController.navigate("book?serviceId=$it") })
            }
            composable(
                route = "services?q={q}",
                arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" }),
            ) { entry ->
                CatalogueScreen(
                    initialQuery = entry.arguments?.getString("q").orEmpty(),
                    onBookService = { navController.navigate("book?serviceId=$it") },
                )
            }
            composable(
                route = "services?categoryId={categoryId}",
                arguments = listOf(navArgument("categoryId") { type = NavType.StringType; defaultValue = "" }),
            ) { entry ->
                CatalogueScreen(
                    initialQuery = "",
                    initialCategoryId = entry.arguments?.getString("categoryId").orEmpty(),
                    onBookService = { navController.navigate("book?serviceId=$it") },
                )
            }
            composable("pets") { PetsScreen(profile.uid) }
            composable("bookings") {
                HistoryScreen(profile.uid, onOpenBooking = { navController.navigate("booking/$it") })
            }
            composable(
                route = "booking/{id}?pay={pay}",
                arguments = listOf(
                    navArgument("id") { type = NavType.StringType },
                    navArgument("pay") { type = NavType.StringType; defaultValue = "0" },
                ),
            ) { entry ->
                val bookingId = entry.arguments?.getString("id").orEmpty()
                BookingDetailScreen(
                    customerId = profile.uid,
                    bookingId = bookingId,
                    autoPay = entry.arguments?.getString("pay") == "1",
                    onOpenLiveMap = { navController.navigate("live-walk/$bookingId") },
                )
            }
            composable(
                route = "live-walk/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                CustomerLiveWalkScreen(
                    bookingId = entry.arguments?.getString("id").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }
            composable("book") {
                BookingFlow(profile.uid, "", navController)
            }
            composable(
                route = "book?serviceId={serviceId}",
                arguments = listOf(navArgument("serviceId") { type = NavType.StringType; defaultValue = "" }),
            ) { entry ->
                BookingFlow(profile.uid, entry.arguments?.getString("serviceId").orEmpty(), navController)
            }
            composable("addresses") { AddressesScreen(profile.uid) }
            composable("rewards") { CustomerRewardsScreen(profile.uid) }
            composable("payments") { CustomerPaymentsAndReviewsScreen(profile) }
            composable("account") {
                AccountScreen(
                    profile = profile,
                    onAddresses = { navController.navigate("addresses") },
                    onRewards = { navController.navigate("rewards") },
                    onPaymentsAndReviews = { navController.navigate("payments") },
                    onPets = { navController.navigate("pets") },
                    onSignOut = onSignOut,
                )
            }
        }
    }
    }
}

private fun androidx.navigation.NavHostController.navigateTab(route: String) {
    if (route == "home") {
        // Home is the start destination. Restoring saved tab state can reopen a nested
        // booking screen instead of the home page.
        val popped = popBackStack("home", inclusive = false)
        if (!popped) {
            navigate("home") {
                popUpTo(graph.findStartDestination().id) {
                    inclusive = false
                    saveState = false
                }
                launchSingleTop = true
                restoreState = false
            }
        }
        return
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun BookingFlow(customerId: String, serviceId: String, navController: androidx.navigation.NavHostController) {
    BookingScreen(
        customerId = customerId,
        preferredServiceId = serviceId,
        onOpenPets = { navController.navigate("pets") },
        onOpenAddresses = { navController.navigate("addresses") },
        onOpenBooking = { bookingId ->
            navController.navigate("booking/$bookingId") {
                popUpTo("home")
            }
        },
        onBack = { navController.popBackStack() },
    )
}
