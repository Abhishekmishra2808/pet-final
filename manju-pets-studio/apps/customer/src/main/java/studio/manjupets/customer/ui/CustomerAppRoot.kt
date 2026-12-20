package studio.manjupets.customer.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import android.net.Uri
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
    val tabs = listOf("home" to "Home", "services" to "Services", "pets" to "Pets", "bookings" to "Bookings", "account" to "Account")
    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { (tabRoute, label) ->
                    NavigationBarItem(
                        selected = route == tabRoute || (tabRoute == "services" && route.startsWith("services")),
                        onClick = {
                            navController.navigate(tabRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Text(label.take(1)) },
                        label = { Text(label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(navController, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") {
                HomeScreen(
                    profile = profile,
                    onSearch = { query -> navController.navigate("services?q=${Uri.encode(query)}") },
                    onBook = { navController.navigate("book") },
                    onOpenService = { serviceId -> navController.navigate("book?serviceId=$serviceId") },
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
            composable("pets") { PetsScreen(profile.uid) }
            composable("bookings") {
                HistoryScreen(profile.uid, onOpenBooking = { navController.navigate("booking/$it") })
            }
            composable(
                route = "booking/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                BookingDetailScreen(profile.uid, entry.arguments?.getString("id").orEmpty())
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
            composable("account") {
                AccountScreen(
                    profile = profile,
                    onAddresses = { navController.navigate("addresses") },
                    onSignOut = onSignOut,
                )
            }
        }
    }
}

@Composable
private fun BookingFlow(customerId: String, serviceId: String, navController: androidx.navigation.NavHostController) {
    BookingScreen(
        customerId = customerId,
        preferredServiceId = serviceId,
        onOpenPets = { navController.navigate("pets") },
        onOpenAddresses = { navController.navigate("addresses") },
        onOpenBooking = { navController.navigate("booking/$it") },
    )
}
