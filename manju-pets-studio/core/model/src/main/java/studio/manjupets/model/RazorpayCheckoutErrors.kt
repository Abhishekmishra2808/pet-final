package studio.manjupets.model

object RazorpayCheckoutErrors {
    const val NETWORK_ERROR = 0
    const val INVALID_OPTIONS = 1
    const val PAYMENT_CANCELED = 2
    const val TLS_ERROR = 3

    fun userMessage(code: Int, response: String?): String {
        val payload = response.orEmpty().trim()
        val reason = extractField(payload, "reason").lowercase()
        val description = extractField(payload, "description")

        if (code == PAYMENT_CANCELED || reason == "payment_cancelled" || payload.contains("cancelled", ignoreCase = true)) {
            return "Payment cancelled. You can try again when you are ready."
        }
        if (code == NETWORK_ERROR) {
            return "Network error. Check your connection and try again."
        }
        if (code == INVALID_OPTIONS) {
            return "Payment could not start. Please try again."
        }
        if (code == TLS_ERROR) {
            return "This device cannot complete a secure payment. Update the system and try again."
        }
        if (reason == "payment_failed" || reason == "payment_timed_out") {
            return "Payment failed. Please try again."
        }
        if (description.isNotBlank() && !description.startsWith("{")) {
            return description
        }
        if (payload.isNotBlank() && !payload.startsWith("{") && payload != "null") {
            return payload
        }
        return "Payment could not be completed. Please try again."
    }

    private fun extractField(payload: String, field: String): String {
        if (payload.isBlank()) return ""
        val pattern = Regex("\"$field\"\\s*:\\s*\"([^\"]+)\"")
        return pattern.find(payload)?.groupValues?.getOrNull(1).orEmpty().trim()
    }
}
