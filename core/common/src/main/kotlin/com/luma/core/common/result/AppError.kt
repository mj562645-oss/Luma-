package com.luma.core.common.result

/**
 * Discriminated error type used across every Luma OS layer.
 *
 * Keeping errors as data (rather than exceptions) forces call sites to handle the
 * "the device cannot do this" case explicitly, which is what the product rules
 * require: a feature must never be reported as available when it is not.
 */
sealed class AppError(open val message: String) {

    /** The current user has not granted the permission this operation needs. */
    data class PermissionDenied(val permission: String) : AppError("Permission not granted: $permission")

    /** The device/OS cannot support the requested capability. */
    data class UnsupportedCapability(val feature: String) :
        AppError("Unsupported on this device: $feature")

    /** A caller supplied something the contract does not allow. */
    data class InvalidInput(val field: String, override val message: String) : AppError(message)

    /** A non-fatal failure, e.g. a package that is no longer installed. */
    data class Io(override val message: String, val cause: Throwable? = null) : AppError(message)

    data class Unknown(override val message: String, val cause: Throwable? = null) : AppError(message)

    /** Stable, machine readable identifier — safe to persist and to send over IPC. */
    val code: String
        get() = when (this) {
            is PermissionDenied -> "permission_denied"
            is UnsupportedCapability -> "unsupported_capability"
            is InvalidInput -> "invalid_input"
            is Io -> "io_error"
            is Unknown -> "unknown_error"
        }
}
