package studio.manjupets.staff

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import dagger.hilt.android.AndroidEntryPoint
import studio.manjupets.auth.ui.AuthRoot
import studio.manjupets.model.AppRole
import studio.manjupets.staff.ui.StaffAppRoot
import studio.manjupets.staff.ui.StaffRazorpayCheckoutHost
import studio.manjupets.staff.ui.WalkerOnboardingRoot
import studio.manjupets.ui.theme.ManjuPetsTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity(), PaymentResultWithDataListener {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        StaffRazorpayCheckoutHost.activity = this
        setContent {
            ManjuPetsTheme {
                AuthRoot(
                    appName = getString(R.string.app_name),
                    expectedRole = AppRole.STAFF,
                    allowCustomerSignUp = false,
                    allowStaffActivation = true,
                ) { profile, viewModel ->
                    if (profile.role == AppRole.STAFF) {
                        StaffAppRoot(
                            profile = profile,
                            onSignOut = viewModel::signOut,
                        )
                    } else {
                        WalkerOnboardingRoot(
                            profile = profile,
                            onActivated = viewModel::reload,
                            onSignOut = viewModel::signOut,
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (StaffRazorpayCheckoutHost.activity === this) {
            StaffRazorpayCheckoutHost.activity = null
        }
        super.onDestroy()
    }

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        StaffRazorpayCheckoutHost.onSuccess(razorpayPaymentId, paymentData)
    }

    override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
        StaffRazorpayCheckoutHost.onError(response ?: "Payment cancelled.")
    }
}
