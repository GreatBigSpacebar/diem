package io.diem.app

import androidx.compose.runtime.Composable

sealed class RequestState<out T> {
    
    data object Idle : RequestState<Nothing>()
    data object Loading : RequestState<Nothing>()
    data class Success<T>(val result: T) : RequestState<T>()
    data class Error(val message: String) : RequestState<Nothing>()
    
    fun isIdle(): Boolean = this is Idle
    fun isLoading(): Boolean = this is Loading
    fun isSuccess(): Boolean = this is Success
    fun isError(): Boolean = this is Error
    fun getSuccessResult() = (this as Success).result
    fun getSuccessResultOrNull(): T? {
        return try {
            (this as Success).result
        }
        catch (e: Exception) {
            null
        }
    }
    
    fun getErrorMessage() = (this as Error).message
    fun getErrorMessageOrNull(): String? {
        return try {
            (this as Error).message
        }
        catch (e: Exception) {
            null
        }
    }
    @Composable
    fun DisplayResult(
        onIdle: (@Composable () -> Unit)? = null,
        onLoading: (@Composable () -> Unit),
        onSuccess: (@Composable () -> Unit),
        onError: (@Composable () -> Unit),
    ) {
        when (this) {
            is RequestState.Error   -> onIdle?.invoke()
            RequestState.Idle       -> onLoading()
            RequestState.Loading    -> onSuccess()
            is RequestState.Success -> onError()
        }
    }
}
