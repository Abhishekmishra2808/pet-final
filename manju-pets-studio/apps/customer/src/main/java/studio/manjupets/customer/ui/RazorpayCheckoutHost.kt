package studio.manjupets.customer.ui

import android.app.Activity
import com.razorpay.Checkout
import com.razorpay.PaymentData
import org.json.JSONObject
import studio.manjupets.model.RazorpayCheckoutErrors
import studio.manjupets.model.RazorpayCheckoutOrder

object RazorpayCheckoutHost {
    var activity: Activity? = null
    var onVerifiedNeeded: ((orderId: String, paymentId: String, signature: String) -> Unit)? = null
    var onFailed: ((String) -> Unit)? = null

    fun open(order: RazorpayCheckoutOrder, preferredMethod: String) {
        val current = activity ?: run {
            onFailed?.invoke("Payment screen is not ready.")
            return
        }
        if (order.razorpayKeyId.isBlank() || order.razorpayOrderId.isBlank() || order.amountMinorUnits < 100) {
            onFailed?.invoke("Payment could not start. Please try again.")
            return
        }
        val checkout = Checkout()
        checkout.setKeyID(order.razorpayKeyId)
        val options = JSONObject()
            .put("name", "Manju Pets Studio")
            .put("description", "Booking ${order.bookingId.takeLast(8)}")
            .put("order_id", order.razorpayOrderId)
            .put("currency", order.currencyCode.ifBlank { "INR" })
            .put("amount", order.amountMinorUnits)
            .put("theme.color", "#FF7A1A")
            .put("retry", JSONObject().put("enabled", true).put("max_count", 4))
        val prefill = JSONObject()
        if (order.prefillEmail.isNotBlank()) prefill.put("email", order.prefillEmail)
        if (order.prefillPhone.isNotBlank()) prefill.put("contact", order.prefillPhone)
        if (prefill.length() > 0) options.put("prefill", prefill)
        val method = preferredMethod.trim().lowercase()
        if ((method == "upi" || method == "card") &&
            order.prefillEmail.isNotBlank() &&
            order.prefillPhone.isNotBlank()
        ) {
            options.put("method", method)
        }
        options.put("notes", JSONObject().put("preferredMethod", preferredMethod))
        checkout.open(current, options)
    }

    fun onSuccess(paymentId: String?, data: PaymentData?) {
        val orderId = data?.orderId.orEmpty()
        val signature = data?.signature.orEmpty()
        val resolvedPaymentId = paymentId ?: data?.paymentId.orEmpty()
        if (orderId.isBlank() || resolvedPaymentId.isBlank() || signature.isBlank()) {
            onFailed?.invoke("Payment could not be verified. Please try again.")
            return
        }
        onVerifiedNeeded?.invoke(orderId, resolvedPaymentId, signature)
    }

    fun onError(code: Int, response: String?) {
        onFailed?.invoke(RazorpayCheckoutErrors.userMessage(code, response))
    }
}
