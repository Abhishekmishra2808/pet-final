package studio.manjupets.customer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import studio.manjupets.firebase.FirebaseStatus
import studio.manjupets.ui.FoundationScreen
import studio.manjupets.ui.theme.ManjuPetsTheme
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var firebaseStatus: FirebaseStatus

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ManjuPetsTheme {
                val navController = rememberNavController()
                NavHost(navController = navController, startDestination = "foundation") {
                    composable("foundation") {
                        FoundationScreen(
                            appName = getString(R.string.app_name),
                            roleLabel = "Customer app",
                            firebaseReady = firebaseStatus.isConfigured(),
                        )
                    }
                }
            }
        }
    }
}
