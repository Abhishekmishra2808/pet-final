package studio.manjupets.staff.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import studio.manjupets.model.UserProfile

@Composable
fun StaffAppRoot(profile: UserProfile, onSignOut: () -> Unit) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route.orEmpty()
    val viewModel: StaffWorkspaceViewModel = hiltViewModel()
    val tabs = listOf(
        "schedule" to "Schedule",
        "history" to "History",
        "profile" to "Profile",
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
            startDestination = "schedule",
            modifier = Modifier.padding(padding),
        ) {
            composable("schedule") {
                StaffDashboardScreen(
                    staffUid = profile.uid,
                    viewModel = viewModel,
                    onOpenJob = { bookingId -> navController.navigate("job/$bookingId") },
                )
            }
            composable("history") {
                StaffHistoryScreen(
                    staffUid = profile.uid,
                    viewModel = viewModel,
                    onOpenJob = { bookingId -> navController.navigate("job/$bookingId") },
                )
            }
            composable(
                route = "job/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                StaffJobDetailScreen(
                    staffUid = profile.uid,
                    bookingId = entry.arguments?.getString("id").orEmpty(),
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("profile") {
                StaffProfileAndAlertsScreen(
                    staffUid = profile.uid,
                    viewModel = viewModel,
                    onSignOut = onSignOut,
                )
            }
        }
    }
}
