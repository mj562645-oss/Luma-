package com.luma.features.lockscreen

import com.luma.core.common.coroutines.DispatcherProvider
import com.luma.core.preferences.AmbientSettings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LockScreenViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = kotlinx.coroutines.Dispatchers.setMain(dispatcher)

    @After fun tearDown() = kotlinx.coroutines.Dispatchers.resetMain()

    @Test(timeout = 20_000)
    fun `the device is read on show and again on refresh`() = runTest(dispatcher) {
        var status = LockScreenStatus(deviceSecure = false, canLockNow = false, canShowOverLock = true)
        var reads = 0
        val viewModel = LockScreenViewModel(
            ambient = MutableStateFlow(AmbientSettings()),
            writeShowOverLock = {},
            readStatus = { reads++; status },
            dispatchers = TestDispatchers(dispatcher),
        )
        runCurrent()

        assertEquals(1, reads)
        assertFalse(viewModel.state.value.status.deviceSecure)
        assertTrue(viewModel.state.value.status.canShowOverLock)

        // The user came back from the system's activation screen: the answer is re-read, not assumed.
        status = LockScreenStatus(deviceSecure = true, canLockNow = true, canShowOverLock = true)
        viewModel.refresh()
        runCurrent()
        assertEquals(2, reads)
        assertTrue(viewModel.state.value.status.canLockNow)
        assertTrue(viewModel.state.value.status.deviceSecure)
    }

    @Test(timeout = 20_000)
    fun `the over-lock preference follows the settings document and writes through`() = runTest(dispatcher) {
        val ambient = MutableStateFlow(AmbientSettings(showOverLock = false))
        val writes = mutableListOf<Boolean>()
        val viewModel = LockScreenViewModel(
            ambient = ambient,
            writeShowOverLock = { writes += it },
            readStatus = { LockScreenStatus(canShowOverLock = true) },
            dispatchers = TestDispatchers(dispatcher),
        )
        runCurrent()
        assertFalse(viewModel.state.value.showOverLock)

        viewModel.setShowOverLock(true)
        runCurrent()
        assertEquals(listOf(true), writes)

        ambient.value = AmbientSettings(showOverLock = true)
        runCurrent()
        assertTrue(viewModel.state.value.showOverLock)
    }

    @Test(timeout = 20_000)
    fun `a notice is shown once`() = runTest(dispatcher) {
        val viewModel = LockScreenViewModel(
            ambient = MutableStateFlow(AmbientSettings()),
            writeShowOverLock = {},
            readStatus = { LockScreenStatus() },
            dispatchers = TestDispatchers(dispatcher),
        )
        runCurrent()
        viewModel.notify("Device admin was not granted")
        assertEquals("Device admin was not granted", viewModel.state.value.notice)
        viewModel.consumeNotice()
        assertEquals(null, viewModel.state.value.notice)
    }
}

private class TestDispatchers(dispatcher: CoroutineDispatcher) : DispatcherProvider {
    override val io = dispatcher
    override val default = dispatcher
    override val main = dispatcher
}
