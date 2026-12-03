package com.notevora.notely.core.common

/**
 * Typed result wrapper used across domain use cases and repositories.
 */
sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(val error: AppError) : AppResult<Nothing>
}

sealed class AppError(
    open val message: String,
    open val cause: Throwable? = null,
) {
    data class EncryptionError(
        override val message: String = "Encryption or decryption failed",
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class AuthenticationError(
        override val message: String = "Authentication failed",
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class StorageError(
        override val message: String = "Storage operation failed",
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class NetworkError(
        override val message: String = "Network operation failed",
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class ValidationError(
        override val message: String,
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class NotFoundError(
        override val message: String = "Requested item not found",
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class UnknownError(
        override val message: String = "Unexpected error",
        override val cause: Throwable? = null,
    ) : AppError(message, cause)
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Error -> this
}

inline fun <T> AppResult<T>.getOrNull(): T? = (this as? AppResult.Success)?.data
