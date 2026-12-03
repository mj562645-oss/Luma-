package com.luma.features.launcher

import com.luma.core.common.coroutines.DispatcherProvider
import com.luma.core.database.homelayout.HomeArea
import com.luma.core.database.homelayout.HomeArrangement
import com.luma.core.glass.capabilities.GlassPreset
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfile
import com.luma.core.database.homelayout.HomeItem
import com.luma.core.database.homelayout.HomeLayoutRepository
import com.luma.core.database.homelayout.HomeLayoutSnapshot
import com.luma.core.preferences.AppGlassSettings
import com.luma.core.preferences.AmbientBackground
import com.luma.core.preferences.AmbientSettings
import com.luma.core.preferences.AppearanceSettings
import com.luma.core.preferences.KeyboardSettings
import com.luma.core.preferences.LumaSettings
import com.luma.core.preferences.RenderingSchedule
import com.luma.core.preferences.LumaSettingsRepository
import com.luma.core.preferences.OnboardingState
import com.luma.core.preferences.ThemeMode
import com.luma.core.preferences.WallpaperMode
import com.luma.integrations.android.AppCatalog
import com.luma.integrations.android.HomeRoleChecker
import com.luma.integrations.android.HomeRoleStatus
import com.luma.integrations.android.LauncherApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlinx.coroutines.CoroutineDispatcher

@OptIn(ExperimentalCoroutinesApi::class)
class LauncherViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `state follows the persisted layout and the wallpaper setting`() = runTest(dispatcher) {
        val layouts = FakeLayoutRepository()
        val settings = FakeSettingsRepository()
        val viewModel = LauncherViewModel(layouts, settings, FakeCatalog(), FakeHomeRole(), TestDispatchers(dispatcher))

        advanceUntilIdle()
        assertTrue(viewModel.state.value.settingsLoaded)
        assertEquals(WallpaperMode.LUMA, viewModel.state.value.wallpaper)
        assertTrue(viewModel.state.value.layout.isEmpty)

        layouts.emit(listOf(item("a", HomeArea.PAGE, 0, 0)))
        advanceUntilIdle()
        assertEquals(listOf("a"), viewModel.state.value.layout.items.map { it.packageName })

        settings.setWallpaper(WallpaperMode.SYSTEM)
        advanceUntilIdle()
        assertEquals(WallpaperMode.SYSTEM, viewModel.state.value.wallpaper)
    }

    @Test
    fun `replaceAll writes the whole layout once`() = runTest(dispatcher) {
        val layouts = FakeLayoutRepository()
        val viewModel = LauncherViewModel(layouts, FakeSettingsRepository(), FakeCatalog(), FakeHomeRole(), TestDispatchers(dispatcher))
        advanceUntilIdle()

        val next = HomeArrangement(listOf(item("a", HomeArea.DOCK, 0, 0), item("b", HomeArea.PAGE, 0, 0)))
        viewModel.replaceAll(next)
        advanceUntilIdle()

        assertEquals(1, layouts.writes)
        assertEquals(next, layouts.written.single())
        assertEquals(next.items, viewModel.state.value.layout.items)
    }

    @Test
    fun `catalog and home role are read on start and on refresh`() = runTest(dispatcher) {
        val catalog = FakeCatalog().apply { apps = listOf(app("a"), app("b")) }
        val role = FakeHomeRole()
        val viewModel = LauncherViewModel(FakeLayoutRepository(), FakeSettingsRepository(), catalog, role, TestDispatchers(dispatcher))
        advanceUntilIdle()

        assertEquals(listOf("a", "b"), viewModel.state.value.apps.map { it.packageName })
        assertFalse(viewModel.state.value.isDefaultHome)
        assertFalse(viewModel.state.value.canRequestHomeRole)

        role.status = HomeRoleStatus(isDefaultHome = true, canRequestRole = true)
        catalog.apps = listOf(app("a"))
        viewModel.refreshHomeRole()
        viewModel.refreshApps()
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isDefaultHome)
        assertTrue(viewModel.state.value.canRequestHomeRole)
        assertEquals(listOf("a"), viewModel.state.value.apps.map { it.packageName })
        assertEquals(2, role.reads)
    }

    private fun item(pkg: String, area: HomeArea, page: Int, slot: Int) =
        HomeItem(packageName = pkg, area = area, page = page, slot = slot)

    private fun app(pkg: String) = LauncherApp(packageName = pkg, label = pkg, icon = null)
}

private class TestDispatchers(private val dispatcher: CoroutineDispatcher) : DispatcherProvider {
    override val io = dispatcher
    override val default = dispatcher
    override val main = dispatcher
}

private class FakeLayoutRepository : HomeLayoutRepository {
    private val flow = MutableStateFlow(HomeLayoutSnapshot())
    override val layout: Flow<HomeLayoutSnapshot> = flow
    var writes = 0
    var written: List<HomeArrangement> = emptyList()

    suspend fun emit(items: List<HomeItem>, initialised: Boolean = true) {
        flow.value = HomeLayoutSnapshot(items, initialised = initialised)
    }

    override suspend fun current(): HomeLayoutSnapshot = flow.first()

    override suspend fun replaceAll(arrangement: HomeArrangement) {
        writes++
        written = written + arrangement
        flow.value = HomeLayoutSnapshot(arrangement.items, arrangement.folders, initialised = true)
    }

    override suspend fun ensureLayout(columns: Int, rows: Int) = Unit
}

private class FakeSettingsRepository : LumaSettingsRepository {
    private val flow = MutableStateFlow(LumaSettings())
    override val settings: Flow<LumaSettings> = flow

    suspend fun setWallpaper(mode: WallpaperMode) {
        flow.value = flow.value.copy(appearance = AppearanceSettings(launcherWallpaper = mode))
    }

    override suspend fun current(): LumaSettings = flow.first()
    override suspend fun setLauncherWallpaper(mode: WallpaperMode) = setWallpaper(mode)

    // Not used by the launcher.
    override suspend fun updateAppGlass(transform: (AppGlassSettings) -> AppGlassSettings) = Unit
    override suspend fun updateAppearance(transform: (AppearanceSettings) -> AppearanceSettings) {
        flow.value = flow.value.copy(appearance = transform(flow.value.appearance))
    }
    override suspend fun updateOnboarding(transform: (OnboardingState) -> OnboardingState) = Unit
    override suspend fun setAppGlassEnabled(enabled: Boolean) = Unit
    override suspend fun setProfileOverride(profile: RenderingProfile?) = Unit
    override suspend fun setTuning(tuning: GlassTuning) = Unit
    override suspend fun setPreset(preset: GlassPreset) = Unit
    override suspend fun setExcludedPackages(packages: Set<String>) = Unit
    override suspend fun setFloatingControlsEnabled(enabled: Boolean) = Unit
    override suspend fun setPerAppPreset(packageName: String, preset: GlassPreset?) = Unit
    override suspend fun setThemeMode(mode: ThemeMode) = Unit
    override suspend fun setDynamicColor(enabled: Boolean) = Unit
    override suspend fun setOnboardingCompleted(completed: Boolean) = Unit
    override suspend fun updateAmbient(transform: (AmbientSettings) -> AmbientSettings) {
        flow.value = flow.value.copy(ambient = transform(flow.value.ambient))
    }
    override suspend fun setAmbientBackground(background: AmbientBackground) = updateAmbient { it.copy(background = background) }
    override suspend fun setAmbientKeepScreenOn(keepOn: Boolean) = updateAmbient { it.copy(keepScreenOn = keepOn) }
    override suspend fun setAmbientShowOverLock(show: Boolean) = updateAmbient { it.copy(showOverLock = show) }
    override suspend fun updateKeyboard(transform: (KeyboardSettings) -> KeyboardSettings) = Unit
    override suspend fun updateSchedule(transform: (RenderingSchedule) -> RenderingSchedule) = Unit
}

private class FakeCatalog : AppCatalog {
    var apps: List<LauncherApp> = emptyList()
    override suspend fun launchableApps(): List<LauncherApp> = apps
}

private class FakeHomeRole : HomeRoleChecker {
    var status = HomeRoleStatus(isDefaultHome = false, canRequestRole = false)
    var reads = 0
    override suspend fun status(): HomeRoleStatus {
        reads++
        return status
    }
}
