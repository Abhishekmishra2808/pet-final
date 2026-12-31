package studio.manjupets.customer.ui

sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Ready<T>(val value: T) : LoadState<T>
    data class Empty(val message: String) : LoadState<Nothing>
    data class Failed(val message: String) : LoadState<Nothing>
}

fun formatMinorUnits(amountMinorUnits: Long, currencyCode: String): String =
    studio.manjupets.ui.formatCurrencyMinorUnits(amountMinorUnits, currencyCode)
