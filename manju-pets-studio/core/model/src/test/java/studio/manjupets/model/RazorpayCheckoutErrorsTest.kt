package studio.manjupets.model

import org.junit.Assert.assertEquals
import org.junit.Test

class RazorpayCheckoutErrorsTest {
    @Test
    fun cancelledCheckoutShowsClearMessageInsteadOfJson() {
        val json = """{"error":{"code":"BAD_REQUEST_ERROR","description":"Payment processing cancelled by user","reason":"payment_cancelled"}}"""
        assertEquals(
            "Payment cancelled. You can try again when you are ready.",
            RazorpayCheckoutErrors.userMessage(RazorpayCheckoutErrors.PAYMENT_CANCELED, json),
        )
    }

    @Test
    fun failedPaymentUsesReadableDescription() {
        val json = """{"error":{"description":"Your payment did not go through as it was declined by the bank.","reason":"card_declined"}}"""
        assertEquals(
            "Your payment did not go through as it was declined by the bank.",
            RazorpayCheckoutErrors.userMessage(4, json),
        )
    }
}
