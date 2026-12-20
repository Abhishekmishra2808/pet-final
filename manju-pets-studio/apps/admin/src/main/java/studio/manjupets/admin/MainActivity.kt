package studio.manjupets.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dagger.hilt.android.AndroidEntryPoint
import studio.manjupets.admin.ui.AdminAppRoot
import studio.manjupets.auth.ui.AuthRoot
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
                    expectedRole = AppRole.ADMIN,
                    allowCustomerSignUp = false,
                    allowStaffActivation = false,
                ) { profile, viewModel ->
                    AdminAppRoot(
                        profile = profile,
                        onSignOut = viewModel::signOut,
                    )
                }
            }
        }
    }
}
