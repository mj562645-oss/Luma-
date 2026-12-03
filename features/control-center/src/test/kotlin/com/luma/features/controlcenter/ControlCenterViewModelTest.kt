package com.luma.features.controlcenter

import com.luma.core.common.coroutines.DispatcherProvider
import com.luma.core.database.controlcenter.ControlTileConfig
import com.luma.core.database.controlcenter.ControlTileRepository
import com.luma.core.permissions.PermissionId
import com.luma.features.controlcenter.model.TileDecision
import com.luma.features.controlcenter.model.ControlTilePolicy
import com.luma.integrations.android.ControlCapability
import com.luma.integrations.android.ControlKind
import com.luma.integrations.android.ControlOutcome
import com.luma.integrations.android.ControlState
import com.luma.integrations.android.SystemControls
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlinx.coroutines.CoroutineDispatcher

@OptIn(ExperimentalCoroutinesApi::class)
class ControlCenterViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `tiles reflect the device and the stored arrangement`() = runTest(dispatcher) {
        val controls = FakeControls().apply {
            states[ControlKind.WIFI] = ControlState(ControlKind.WIFI, ControlCapability.SETTINGS_ONLY, isOn = true, settingsAction = "panel")
            states[ControlKind.FLASHLIGHT] = ControlState(ControlKind.FLASHLIGHT, ControlCapability.TOGGLE, isOn = false, needsPermission = PermissionId.CAMERA)
        }
        val repo = FakeTileRepository(listOf(ControlTileConfig("WIFI", enabled = false, sortOrder = 0)))
        val viewModel = ControlCenterViewModel(controls, repo, TestDispatchers(dispatcher))
        advanceUntilIdle()

        val tiles = viewModel.state.value.tiles
        assertEquals(ControlTilePolicy.DEFAULT_ORDER, tiles.map { it.kind.name })
        assertTrue(tiles.first { it.kind == ControlKind.WIFI }.enabled.not())
        assertEquals("Needs Camera", tiles.first { it.kind == ControlKind.FLASHLIGHT }.description)
        assertTrue(viewModel.state.value.tiles.none { it.kind == ControlKind.WIFI && it.enabled })
    }

    @Test
    fun `tapping toggles when allowed and re-reads the state`() = runTest(dispatcher) {
        val controls = FakeControls()
        controls.states[ControlKind.DO_NOT_DISTURB] = ControlState(ControlKind.DO_NOT_DISTURB, ControlCapability.TOGGLE, isOn = false)
        val viewModel = ControlCenterViewModel(controls, FakeTileRepository(), TestDispatchers(dispatcher))
        advanceUntilIdle()

        assertNull(viewModel.tap(ControlKind.DO_NOT_DISTURB))
        assertEquals(listOf(ControlKind.DO_NOT_DISTURB to true), controls.setCalls)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.tiles.first { it.kind == ControlKind.DO_NOT_DISTURB }.state.isOn == true)
    }

    @Test
    fun `tapping surfaces the permission or settings screen Android demands`() = runTest(dispatcher) {
        val controls = FakeControls().apply {
            states[ControlKind.AIRPLANE_MODE] = ControlState(ControlKind.AIRPLANE_MODE, ControlCapability.SETTINGS_ONLY, isOn = false, settingsAction = "android.settings.AIRPLANE_MODE_SETTINGS")
            states[ControlKind.AUTO_ROTATE] = ControlState(ControlKind.AUTO_ROTATE, ControlCapability.TOGGLE, isOn = false, needsPermission = PermissionId.WRITE_SYSTEM_SETTINGS)
        }
        val viewModel = ControlCenterViewModel(controls, FakeTileRepository(), TestDispatchers(dispatcher))
        advanceUntilIdle()

        assertEquals(TileDecision.OpenSettings("android.settings.AIRPLANE_MODE_SETTINGS"), viewModel.tap(ControlKind.AIRPLANE_MODE))
        assertEquals(TileDecision.RequestPermission(PermissionId.WRITE_SYSTEM_SETTINGS), viewModel.tap(ControlKind.AUTO_ROTATE))
        assertTrue(controls.setCalls.isEmpty())
    }

    @Test
    fun `tapping Lock locks once when allowed and asks for device admin until then`() = runTest(dispatcher) {
        val controls = FakeControls()
        controls.states[ControlKind.LOCK_SCREEN] =
            ControlState(ControlKind.LOCK_SCREEN, ControlCapability.MOMENTARY, isOn = null, needsPermission = PermissionId.DEVICE_ADMIN)
        val viewModel = ControlCenterViewModel(controls, FakeTileRepository(), TestDispatchers(dispatcher))
        advanceUntilIdle()

        assertEquals(TileDecision.RequestPermission(PermissionId.DEVICE_ADMIN), viewModel.tap(ControlKind.LOCK_SCREEN))
        assertTrue(controls.setCalls.isEmpty()) // nothing is "toggled" while the grant is missing

        controls.states[ControlKind.LOCK_SCREEN] = ControlState(ControlKind.LOCK_SCREEN, ControlCapability.MOMENTARY, isOn = null)
        controls.outcomes[ControlKind.LOCK_SCREEN] = ControlOutcome.Performed
        viewModel.refresh()
        advanceUntilIdle()

        assertNull(viewModel.tap(ControlKind.LOCK_SCREEN))
        assertEquals(listOf(ControlKind.LOCK_SCREEN to true), controls.setCalls)
        assertNull(viewModel.state.value.notice)
    }

    @Test
    fun `hiding a tile is persisted and collapses the shown set`() = runTest(dispatcher) {
        val repo = FakeTileRepository()
        val viewModel = ControlCenterViewModel(FakeControls(), repo, TestDispatchers(dispatcher))
        advanceUntilIdle()

        viewModel.setTileEnabled(ControlKind.BATTERY_SAVER, false)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.visibleTiles.none { it.kind == ControlKind.BATTERY_SAVER })
        assertNotNull(repo.saved.singleOrNull { it.id == "BATTERY_SAVER" && !it.enabled })
        assertEquals(ControlTilePolicy.COLLAPSED_COUNT, viewModel.state.value.shownTiles.size)
        assertTrue(viewModel.state.value.collapsed)

        viewModel.setExpanded(true)
        assertEquals(ControlKind.entries.size - 1, viewModel.state.value.shownTiles.size)
    }

    @Test
    fun `brightness asks for the system-settings grant until it is given`() = runTest(dispatcher) {
        val controls = FakeControls()
        val viewModel = ControlCenterViewModel(controls, FakeTileRepository(), TestDispatchers(dispatcher))
        advanceUntilIdle()

        assertEquals(TileDecision.RequestPermission(PermissionId.WRITE_SYSTEM_SETTINGS), viewModel.setBrightness(0.5f))

        controls.canWrite = true
        viewModel.refresh()
        advanceUntilIdle()
        assertNull(viewModel.setBrightness(0.5f))
        assertEquals(0.5f, viewModel.state.value.brightness!!, 0.001f)
        assertEquals(listOf(0.5f), controls.brightnessWrites)
    }
}

private class TestDispatchers(private val dispatcher: CoroutineDispatcher) : DispatcherProvider {
    override val io = dispatcher
    override val default = dispatcher
    override val main = dispatcher
}

private class FakeTileRepository(initial: List<ControlTileConfig> = emptyList()) : ControlTileRepository {
    private val flow = MutableStateFlow(initial)
    var saved: List<ControlTileConfig> = emptyList()
    override val tiles: Flow<List<ControlTileConfig>> = flow
    override suspend fun saveAll(tiles: List<ControlTileConfig>) {
        saved = tiles
        flow.value = tiles
    }
}

private class FakeControls : SystemControls {
    val states = mutableMapOf<ControlKind, ControlState>()
    val setCalls = mutableListOf<Pair<ControlKind, Boolean>>()
    val brightnessWrites = mutableListOf<Float>()
    /** A fixed answer for one tile's `set` (momentary tiles never report Toggled). */
    val outcomes = mutableMapOf<ControlKind, ControlOutcome>()
    var canWrite = false

    override fun read(kind: ControlKind): ControlState = states.getOrPut(kind) { ControlState(kind, ControlCapability.SETTINGS_ONLY, isOn = null, settingsAction = "panel") }
    override fun readAll(): Map<ControlKind, ControlState> = ControlKind.entries.associateWith(::read)
    override fun set(kind: ControlKind, enabled: Boolean): ControlOutcome {
        setCalls += kind to enabled
        outcomes[kind]?.let { return it }
        states[kind] = read(kind).copy(isOn = enabled)
        return ControlOutcome.Toggled
    }
    override fun brightness(): Float? = 0.4f
    override fun setBrightness(fraction: Float): ControlOutcome {
        brightnessWrites += fraction
        return ControlOutcome.Toggled
    }
    override fun mediaVolume(): Float = 0.25f
    override fun setMediaVolume(fraction: Float) = Unit
    override fun canChangeSystemSettings(): Boolean = canWrite
}
