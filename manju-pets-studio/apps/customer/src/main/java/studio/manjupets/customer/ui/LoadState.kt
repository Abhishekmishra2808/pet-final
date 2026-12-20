package studio.manjupets.customer.ui

sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Ready<T>(val value: T) : LoadState<T>
    data class Empty(val message: String) : LoadState<Nothing>
    data class Failed(val message: String) : LoadState<Nothing>
}

fun formatMinorUnits(amountMinorUnits: Long, currencyCode: String): String {
    val major = amountMinorUnits / 100
    val minor = (amountMinorUnits % 100).toString().padStart(2, '0')
    val currency = currencyCode.ifBlank { "currency missing" }
    return "$currency $major.$minor"
}
