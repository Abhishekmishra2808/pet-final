package studio.manjupets.admin.ui

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Storefront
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
import studio.manjupets.ui.StudioBottomBar
import studio.manjupets.ui.StudioTab

@Composable
fun AdminAppRoot(profile: UserProfile, onSignOut: () -> Unit) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route.orEmpty()
    val tabs = listOf(
        StudioTab("dashboard", "Home", Icons.Outlined.Dashboard),
        StudioTab("bookings", "Bookings", Icons.Outlined.EventNote),
        StudioTab("catalogue", "Catalogue", Icons.Outlined.Inventory2),
        StudioTab("people", "People", Icons.Outlined.Groups),
        StudioTab("studio", "Studio", Icons.Outlined.Storefront),
    )

    Scaffold(
        bottomBar = {
            StudioBottomBar(
                tabs = tabs,
                isSelected = { tab ->
                    route == tab.route || route.startsWith("${tab.route}/") || (tab.route == "dashboard" && route == "growth")
                },
                onSelect = { tabRoute -> navController.navigateAdminTab(tabRoute) },
            )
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
                    onOpenBookings = { navController.navigateAdminTab("bookings") },
                    onOpenCatalogue = { navController.navigateAdminTab("catalogue") },
                    onOpenPeople = { navController.navigateAdminTab("people") },
                    onOpenGrowth = { navController.navigate("growth") },
                    onOpenBooking = { bookingId -> navController.navigate("bookings/$bookingId") },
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

private fun androidx.navigation.NavHostController.navigateAdminTab(route: String) {
    if (route == "dashboard") {
        // Home is the start destination. Restoring saved tab state can reopen Catalogue
        // or another nested screen instead of the dashboard.
        val popped = popBackStack("dashboard", inclusive = false)
        if (!popped) {
            navigate("dashboard") {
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
