package studio.manjupets.admin.ui

sealed interface AdminLoadState<out T> {
    data object Loading : AdminLoadState<Nothing>
    data class Ready<T>(val value: T) : AdminLoadState<T>
    data class Empty(val message: String) : AdminLoadState<Nothing>
    data class Failed(val message: String) : AdminLoadState<Nothing>
}
