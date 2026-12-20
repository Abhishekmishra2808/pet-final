package studio.manjupets.staff

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dagger.hilt.android.AndroidEntryPoint
import studio.manjupets.auth.ui.AuthRoot
import studio.manjupets.model.AppRole
import studio.manjupets.staff.ui.StaffAppRoot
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
                    StaffAppRoot(
                        profile = profile,
                        onSignOut = viewModel::signOut,
                    )
                }
            }
        }
    }
}
