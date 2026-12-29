package studio.manjupets.customer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import dagger.hilt.android.AndroidEntryPoint
import studio.manjupets.auth.ui.AuthRoot
import studio.manjupets.customer.ui.CustomerAppRoot
import studio.manjupets.customer.ui.RazorpayCheckoutHost
import studio.manjupets.model.AppRole
import studio.manjupets.ui.theme.ManjuPetsTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity(), PaymentResultWithDataListener {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RazorpayCheckoutHost.activity = this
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

    override fun onDestroy() {
        if (RazorpayCheckoutHost.activity === this) {
            RazorpayCheckoutHost.activity = null
        }
        super.onDestroy()
    }

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        RazorpayCheckoutHost.onSuccess(razorpayPaymentId, paymentData)
    }

    override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
        RazorpayCheckoutHost.onError(response ?: "Payment cancelled.")
    }
}
