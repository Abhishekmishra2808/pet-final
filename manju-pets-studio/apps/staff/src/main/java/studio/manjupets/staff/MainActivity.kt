package studio.manjupets.staff

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dagger.hilt.android.AndroidEntryPoint
import studio.manjupets.auth.ui.AuthRoot
import studio.manjupets.auth.ui.RoleHomeScreen
import studio.manjupets.model.AppRole
import studio.manjupets.ui.theme.ManjuPetsTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ManjuPetsTheme {
                AuthRoot(
                    appName = getString(R.string.app_name),
                    expectedRole = AppRole.STAFF,
                    allowCustomerSignUp = false,
                    allowStaffActivation = true,
                ) { profile, viewModel ->
                    RoleHomeScreen(
                        title = "Staff",
                        profile = profile,
                        detail = "You are signed in as invited staff. Assigned jobs arrive in a later phase.",
                        onSignOut = viewModel::signOut,
                    )
                }
            }
        }
    }
}
