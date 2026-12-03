package com.luma.core.common.coroutines

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Injection point for coroutine dispatchers.
 *
 * Production code depends on this interface instead of [Dispatchers] directly so
 * that unit tests can substitute a virtual-time dispatcher without touching
 * production behaviour.
 */
interface DispatcherProvider {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val main: CoroutineDispatcher
}

/** The production dispatcher set. Properties are read lazily to keep [Dispatchers.Main] safe. */
object DefaultDispatcherProvider : DispatcherProvider {
    override val io: CoroutineDispatcher get() = Dispatchers.IO
    override val default: CoroutineDispatcher get() = Dispatchers.Default
    override val main: CoroutineDispatcher get() = Dispatchers.Main
}
