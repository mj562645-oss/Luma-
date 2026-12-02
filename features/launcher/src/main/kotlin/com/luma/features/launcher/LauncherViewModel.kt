package com.luma.features.launcher

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.luma.core.common.coroutines.DispatcherProvider
import com.luma.core.common.log.LumaLog
import com.luma.core.glass.capabilities.GlassTuning
import com.luma.core.glass.capabilities.RenderingProfile
import com.luma.core.database.homelayout.HomeArrangement
import com.luma.core.database.homelayout.HomeLayoutRepository
import com.luma.core.database.homelayout.HomeLayoutSnapshot
import com.luma.core.preferences.LumaSettingsRepository
import com.luma.core.preferences.ThemeMode
import com.luma.core.preferences.WallpaperMode
import com.luma.integrations.android.AppCatalog
import com.luma.integrations.android.HomeRoleChecker
import com.luma.integrations.android.LauncherApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything the home screen draws, in one immutable snapshot. */
data class LauncherUiState(
    val layout: HomeLayoutSnapshot = HomeLayoutSnapshot(),
    val apps: List<LauncherApp> = emptyList(),
    val wallpaper: WallpaperMode = WallpaperMode.LUMA,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    /** Luma's glass dials, so the home panels match every other Luma surface. */
    val tuning: GlassTuning = GlassTuning.DEFAULT,
    /** The user's pinned rendering profile, if any; resolved against capabilities by the activity. */
    val profileOverride: RenderingProfile? = null,
    val isDefaultHome: Boolean = false,
    /** Android 10+ only: whether the system role dialog is available on this device. */
    val canRequestHomeRole: Boolean = false,
    /** False until DataStore has answered, so nothing is drawn from assumed defaults. */
    val settingsLoaded: Boolean = false,
)

/**
 * Glue between the repositories/integrations and [LauncherScreen].
 *
 * Collects the persisted layout and the settings document for the life of the ViewModel,
 * reads the app catalog on start and whenever the activity resumes (so installs and
 * uninstalls show up), and turns every screen callback into exactly one write. There is
 * no Android UI type here, so it is unit-testable with fakes.
 */
class LauncherViewModel(
    private val layoutRepository: HomeLayoutRepository,
    private val settings: LumaSettingsRepository,
    private val catalog: AppCatalog,
    private val homeRole: HomeRoleChecker,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {

    private val _state = MutableStateFlow(LauncherUiState())
    val state: StateFlow<LauncherUiState> = _state

    init {
        viewModelScope.launch {
            layoutRepository.layout.collect { snapshot -> _state.update { it.copy(layout = snapshot) } }
        }
        viewModelScope.launch {
            settings.settings.collect { document ->
                _state.update {
                    it.copy(
                        wallpaper = document.appearance.launcherWallpaper,
                        themeMode = document.appearance.themeMode,
                        dynamicColor = document.appearance.dynamicColor,
                        tuning = if (document.appGlass.enabled) document.appGlass.tuning else GlassTuning.DISABLED,
                        profileOverride = document.appGlass.profileOverride,
                        settingsLoaded = true,
                    )
                }
            }
        }
        refreshApps()
        refreshHomeRole()
    }

    /** Re-reads the catalog; call from `onResume` so the grid reflects installs/uninstalls. */
    fun refreshApps() {
        viewModelScope.launch {
            val apps = runCatching { catalog.launchableApps() }
                .onFailure { LumaLog.e(TAG, "App catalog unavailable", it) }
                .getOrDefault(emptyList())
            _state.update { it.copy(apps = apps) }
        }
    }

    /** Re-reads the HOME role; call from `onResume` so it reflects a grant made in Settings. */
    fun refreshHomeRole() {
        viewModelScope.launch {
            val status = withContext(dispatchers.io) { homeRole.status() }
            _state.update { it.copy(isDefaultHome = status.isDefaultHome, canRequestHomeRole = status.canRequestRole) }
        }
    }

    /** Persists a whole new arrangement (apps and folders); the layout flow then re-emits and the screen redraws. */
    fun replaceAll(arrangement: HomeArrangement) {
        viewModelScope.launch {
            runCatching { layoutRepository.replaceAll(arrangement) }
                .onFailure { LumaLog.e(TAG, "Could not save the home layout", it) }
        }
    }

    fun setWallpaper(mode: WallpaperMode) {
        viewModelScope.launch { settings.setLauncherWallpaper(mode) }
    }

    companion object {
        private const val TAG = "Launcher"

        fun factory(
            layoutRepository: HomeLayoutRepository,
            settings: LumaSettingsRepository,
            catalog: AppCatalog,
            homeRole: HomeRoleChecker,
            dispatchers: DispatcherProvider,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LauncherViewModel(layoutRepository, settings, catalog, homeRole, dispatchers)
            }
        }
    }
}
