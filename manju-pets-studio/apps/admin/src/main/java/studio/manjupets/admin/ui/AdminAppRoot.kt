package studio.manjupets.admin.ui

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
fun AdminAppRoot(profile: UserProfile, onSignOut: () -> Unit) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route.orEmpty()
    val tabs = listOf(
        "dashboard" to "Dashboard",
        "bookings" to "Bookings",
        "catalogue" to "Catalogue",
        "people" to "People",
        "studio" to "Studio",
    )

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { (tabRoute, label) ->
                    NavigationBarItem(
                        selected = route == tabRoute || route.startsWith("$tabRoute/"),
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
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier.padding(padding),
        ) {
            composable("dashboard") {
                AdminDashboardScreen(
                    profile = profile,
                    onOpenBookings = { navController.navigate("bookings") },
                    onOpenCatalogue = { navController.navigate("catalogue") },
                    onOpenPeople = { navController.navigate("people") },
                    onOpenGrowth = { navController.navigate("growth") },
                )
            }
            composable("growth") {
                AdminGrowthScreen(onBack = { navController.popBackStack() })
            }
            composable("bookings") {
                AdminBookingsScreen(
                    onOpenBooking = { bookingId -> navController.navigate("bookings/$bookingId") },
                )
            }
            composable(
                route = "bookings/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                AdminBookingDetailScreen(
                    bookingId = entry.arguments?.getString("id").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }
            composable("catalogue") {
                AdminCatalogueScreen()
            }
            composable("people") {
                AdminPeopleScreen(
                    onOpenCustomer = { uid -> navController.navigate("people/customer/$uid") },
                    onOpenStaffAssignments = { uid, name ->
                        navController.navigate("people/staff/$uid?name=${Uri.encode(name)}")
                    },
                )
            }
            composable(
                route = "people/customer/{uid}",
                arguments = listOf(navArgument("uid") { type = NavType.StringType }),
            ) { entry ->
                AdminCustomerDetailScreen(
                    customerId = entry.arguments?.getString("uid").orEmpty(),
                    onBack = { navController.popBackStack() },
                    onOpenBooking = { bookingId -> navController.navigate("bookings/$bookingId") },
                )
            }
            composable(
                route = "people/staff/{uid}?name={name}",
                arguments = listOf(
                    navArgument("uid") { type = NavType.StringType },
                    navArgument("name") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                AdminStaffAssignmentsScreen(
                    staffUid = entry.arguments?.getString("uid").orEmpty(),
                    staffName = entry.arguments?.getString("name").orEmpty(),
                    onBack = { navController.popBackStack() },
                    onOpenBooking = { bookingId -> navController.navigate("bookings/$bookingId") },
                )
            }
            composable("studio") {
                AdminStudioScreen(profile = profile, onSignOut = onSignOut)
            }
        }
    }
}
