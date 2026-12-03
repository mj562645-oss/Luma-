package com.luma.core.common.result

/**
 * A minimal, allocation-light result type.
 *
 * Luma OS never throws across module boundaries for expected failures: platform
 * integrations return [AppResult] so presentation code can degrade gracefully
 * instead of crashing on an unprivileged device.
 */
sealed class AppResult<out T> {

    data class Ok<T>(val value: T) : AppResult<T>()
    data class Failure(val error: AppError) : AppResult<Nothing>()

    val isSuccess: Boolean get() = this is Ok
    val isFailure: Boolean get() = this is Failure

    fun getOrNull(): T? = (this as? Ok)?.value

    fun errorOrNull(): AppError? = (this as? Failure)?.error

    /** `@UnsafeVariance`: `T` is `out`, but a default of the success type is exactly what this takes (as `List.get` does). */
    fun getOrDefault(default: @UnsafeVariance T): T = getOrNull() ?: default

    fun <R> map(transform: (T) -> R): AppResult<R> = when (this) {
        is Ok -> Ok(transform(value))
        is Failure -> this
    }

    /** Runs [action] only on success; the original result is returned untouched. */
    fun onSuccess(action: (T) -> Unit): AppResult<T> {
        if (this is Ok) action(value)
        return this
    }

    /** Runs [action] only on failure; the original result is returned untouched. */
    fun onFailure(action: (AppError) -> Unit): AppResult<T> {
        if (this is Failure) action(error)
        return this
    }

    inline fun <R> fold(onOk: (T) -> R, onFailure: (AppError) -> R): R = when (this) {
        is Ok -> onOk(value)
        is Failure -> onFailure(error)
    }

    companion object {
        fun <T> ok(value: T): AppResult<T> = Ok(value)
        fun failure(error: AppError): AppResult<Nothing> = Failure(error)
        fun unsupported(feature: String): AppResult<Nothing> =
            Failure(AppError.UnsupportedCapability(feature))
    }
}
