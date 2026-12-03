package com.luma.core.common.result

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppResultTest {

    @Test
    fun `ok result reports success`() {
        val result: AppResult<Int> = AppResult.ok(42)

        assertTrue(result.isSuccess)
        assertFalse(result.isFailure)
        assertEquals(42, result.getOrNull())
        assertNull(result.errorOrNull())
    }

    @Test
    fun `failure result carries its error`() {
        val result: AppResult<Int> = AppResult.failure(AppError.UnsupportedCapability("blur"))

        assertTrue(result.isFailure)
        assertNull(result.getOrNull())
        assertEquals(AppError.UnsupportedCapability("blur"), result.errorOrNull())
    }

    @Test
    fun `map transforms only the success value`() {
        val ok: AppResult<Int> = AppResult.ok(2)
        val failure: AppResult<Int> = AppResult.failure(AppError.Io("boom"))

        assertEquals("4", (ok.map { (it * 2).toString() }).getOrNull())
        assertTrue(failure.map { it * 2 }.isFailure)
    }

    @Test
    fun `getOrDefault substitutes a value on failure`() {
        val failure: AppResult<Int> = AppResult.failure(AppError.Unknown("x"))

        assertEquals(7, failure.getOrDefault(7))
    }

    @Test
    fun `onSuccess and onFailure run only for their own case`() {
        var okSeen = false
        var failureSeen = false

        AppResult.ok(1).onSuccess { okSeen = true }.onFailure { failureSeen = true }
        assertTrue(okSeen)
        assertFalse(failureSeen)

        AppResult.failure(AppError.Unknown("x"))
            .onSuccess { okSeen = false }
            .onFailure { failureSeen = true }
        assertTrue(okSeen)
        assertTrue(failureSeen)
    }

    @Test
    fun `fold collapses both branches`() {
        val ok: AppResult<Int> = AppResult.ok(3)
        val failure: AppResult<Int> = AppResult.failure(AppError.PermissionDenied("camera"))

        assertEquals("ok:3", ok.fold({ "ok:$it" }, { "err:${it.code}" }))
        assertEquals("err:permission_denied", failure.fold({ "ok:$it" }, { "err:${it.code}" }))
    }

    @Test
    fun `unsupported helper produces an unsupported capability error`() {
        val result: AppResult<Unit> = AppResult.unsupported("cross-window blur")

        assertEquals("unsupported_capability", result.errorOrNull()?.code)
    }
}

class AppErrorCodeTest {

    @Test
    fun `every error kind has a distinct stable code`() {
        val codes = listOf(
            AppError.PermissionDenied("x").code,
            AppError.UnsupportedCapability("x").code,
            AppError.InvalidInput("field", "bad").code,
            AppError.Io("x").code,
            AppError.Unknown("x").code,
        )

        assertEquals(codes.size, codes.toSet().size)
    }

    @Test
    fun `invalid input keeps its custom message`() {
        val error = AppError.InvalidInput("hour", "Hour must be between 0 and 23")

        assertEquals("Hour must be between 0 and 23", error.message)
        assertEquals("invalid_input", error.code)
    }
}
