package studio.manjupets.customer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dagger.hilt.android.AndroidEntryPoint
import studio.manjupets.auth.ui.AuthRoot
import studio.manjupets.customer.ui.CustomerAppRoot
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
                    expectedRole = AppRole.CUSTOMER,
                    allowCustomerSignUp = true,
                    allowStaffActivation = false,
                ) { profile, viewModel ->
                    CustomerAppRoot(profile = profile, onSignOut = viewModel::signOut)
                }
            }
        }
    }
}
