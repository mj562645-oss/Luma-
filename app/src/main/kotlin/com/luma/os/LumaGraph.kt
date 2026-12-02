package com.luma.os

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import com.luma.core.common.coroutines.DefaultDispatcherProvider
import com.luma.core.common.coroutines.DispatcherProvider
import com.luma.core.common.log.AndroidLogSink
import com.luma.core.common.log.LumaLog
import com.luma.core.database.LumaDatabase
import com.luma.core.database.LumaDatabaseProvider
import com.luma.core.preferences.RenderingSchedule
import com.luma.core.database.homelayout.HomeLayoutRepository
import com.luma.core.database.homelayout.RoomHomeLayoutRepository
import com.luma.core.glass.layer.ForegroundAppTracker
import com.luma.core.glass.layer.GlassLayerController
import com.luma.core.device.AndroidDeviceCapabilityDetector
import com.luma.core.device.DeviceCapabilities
import com.luma.core.glass.capabilities.GlassCapabilities
import com.luma.core.glass.capabilities.GlassCapabilityResolver
import com.luma.core.permissions.AndroidPermissionChecker
import com.luma.core.permissions.PermissionChecker
import com.luma.core.permissions.PermissionId
import com.luma.core.preferences.DataStoreLumaSettingsRepository
import com.luma.core.preferences.LumaSettingsRepository
import com.luma.core.actions.ActionDispatcher
import com.luma.core.actions.ActionResult
import com.luma.core.actions.MediaCommandKind
import com.luma.core.database.controlcenter.ControlTileRepository
import com.luma.core.database.controlcenter.RoomControlTileRepository
import com.luma.core.database.gestures.GestureBindingRepository
import com.luma.core.database.gestures.RoomGestureBindingRepository
import com.luma.core.database.notifications.NotificationPreferenceRepository
import com.luma.core.database.notifications.RoomNotificationPreferenceRepository
import com.luma.core.database.widgets.RoomWidgetConfigurationRepository
import com.luma.core.database.widgets.WidgetConfigurationRepository
import com.luma.assistant.contract.AssistantActionType
import com.luma.assistant.contract.AssistantParameters
import com.luma.assistant.contract.AssistantRequest
import com.luma.assistant.contract.AssistantResponse
import com.luma.features.notifications.NotificationsViewModel
import com.luma.features.widgets.WidgetsViewModel
import com.luma.integrations.android.AndroidCalendarReader
import com.luma.integrations.alarms.AndroidActionScheduler
import com.luma.integrations.alarms.ExactAlarmAccess
import com.luma.integrations.alarms.ScheduleCoordinator
import com.luma.integrations.alarms.ScheduledActionReceiver
import com.luma.integrations.android.CalendarReader
import com.luma.features.keyboard.KeyboardSettingsSource
import com.luma.features.keyboard.LumaKeyboardSettingsSource
import java.io.File
import com.luma.integrations.media.AndroidMediaSessionController
import com.luma.integrations.media.MediaSessionController
import com.luma.integrations.notifications.LumaNotificationListener
import com.luma.integrations.appwidget.AndroidAppWidgetHosting
import com.luma.integrations.appwidget.AppWidgetHosting
import com.luma.integrations.oem.OemGuidance
import com.luma.integrations.oem.OemProfile
import com.luma.os.assistant.AssistantConnection
import com.luma.features.controlcenter.ControlCenterViewModel
import com.luma.features.gestures.GesturesViewModel
import com.luma.features.launcher.LauncherViewModel
import com.luma.features.lockscreen.LockScreenStatus
import com.luma.features.lockscreen.LockScreenViewModel
import com.luma.integrations.android.AndroidActionDispatcher
import com.luma.integrations.android.AssistantQueryHandler
import com.luma.integrations.android.AndroidAppCatalog
import com.luma.integrations.android.BatteryStatus
import com.luma.integrations.android.AndroidAppCompatibilityScanner
import com.luma.integrations.android.AndroidAppLauncher
import com.luma.integrations.android.AndroidForegroundAppTracker
import com.luma.integrations.android.AndroidHomeRole
import com.luma.integrations.android.AndroidScreenLock
import com.luma.integrations.android.AndroidSystemControls
import com.luma.integrations.android.LumaDeviceAdmin
import com.luma.integrations.android.ScreenLock
import com.luma.integrations.android.AppCompatibilityScanner
import com.luma.integrations.android.SettingsActionHandler
import com.luma.integrations.android.SystemControls
import com.luma.integrations.overlay.GlassLayerCoordinator
import com.luma.integrations.overlay.UnsupportedAppDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Luma OS's composition root.
 *
 * The object graph is wired by hand in one explicit place rather than pulling in a DI
 * framework: the graph is small, every dependency is visible, and nothing is
 * reflectively discovered. `init` is idempotent and called once from
 * [LumaApplication]; a feature module never constructs these itself, it receives them.
 *
 * Phase 3 adds the Glass Layer: the foreground-app tracker (`integrations:android`) and
 * the coordinator (`integrations:overlay`) that owns Luma's floating-controls window.
 * The coordinator is started here so the persisted "floating controls" switch takes
 * effect from process start; it only ever draws while the visibility policy says so.
 *
 * Phase 4 adds the Launcher: the Room database (home layout), the app catalog and
 * launcher (`integrations:android`) and the HOME-role reader. The Launcher's own state
 * lives in [LauncherViewModel], built from these through [launcherViewModelFactory].
 *
 * Phase 5 adds the Control Center (quick settings over public APIs, tile arrangement in
 * Room), Gestures (binding table + [ActionDispatcher]) and the settings hub routes.
 *
 * Phase 10 adds the lock-screen boundary: [screenLock] (`integrations:android`) powers the
 * Control Center's Lock tile, the LockScreen gesture target and the Lock screen page; the
 * permission checker is told which device-admin component "Device admin" refers to.
 */
object LumaGraph {

    /** Application context, for the few call sites that need one (intents, binding). */
    lateinit var appContext: Context
        private set

    lateinit var device: DeviceCapabilities
        private set

    lateinit var glassCapabilities: GlassCapabilities
        private set

    lateinit var settings: LumaSettingsRepository
        private set

    lateinit var permissions: PermissionChecker
        private set

    lateinit var appCompatibility: AppCompatibilityScanner
        private set

    lateinit var oem: OemProfile

    /** Phase 7. What this OEM's software gets in the way of, and how to open its screens. */
    lateinit var oemGuidance: OemGuidance
        private set

    /** Phase 9. Hosting the widgets other apps publish, through Android's AppWidgetHost. */
    lateinit var appWidgets: AppWidgetHosting
        private set

    /** Phase 10. What Android lets Luma do about the lock screen; reads the device, never assumes. */
    lateinit var screenLock: ScreenLock
        private set

    /** Process-wide main-thread scope for long-lived observers (Glass Layer). */
    lateinit var applicationScope: CoroutineScope
        private set

    lateinit var foregroundApps: ForegroundAppTracker
        private set

    /** The Glass Layer as the rest of Luma sees it: status + start/stop. */
    lateinit var glassLayer: GlassLayerController
        private set

    lateinit var database: LumaDatabase
        private set

    lateinit var homeLayout: HomeLayoutRepository
        private set

    lateinit var appCatalog: AndroidAppCatalog
        private set

    /** Opens another app by package; the launcher's only way to launch anything. */
    lateinit var appLauncher: AndroidAppLauncher
        private set

    lateinit var homeRole: AndroidHomeRole
        private set

    lateinit var dispatchers: DispatcherProvider
        private set

    /** Phase 5. Quick settings as the device allows them; never guesses a toggle. */
    lateinit var controls: SystemControls
        private set

    lateinit var controlTiles: ControlTileRepository
        private set

    lateinit var gestureBindings: GestureBindingRepository
        private set

    /** Phase 5. Executes allowlisted actions for gestures (and later the assistant). */
    lateinit var actionDispatcher: ActionDispatcher
        private set

    /** In-app routes for the action dispatcher; knows which surface is in front. */
    lateinit var inAppRouter: LumaInAppRouter
        private set

    lateinit var settingsActions: SettingsActionHandler
        private set

    /** Phase 5. Per-app "show in Luma" preferences for notifications. */
    lateinit var notificationPreferences: NotificationPreferenceRepository
        private set

    /** Phase 5. Other apps' media sessions — visible only with notification access. */
    lateinit var media: MediaSessionController
        private set

    /** Phase 5. The IME's view of the keyboard settings, installed for the same-process service. */
    lateinit var keyboardSettings: LumaKeyboardSettingsSource
        private set

    /** Phase 5.4. Which widgets sit on which Home page. */
    lateinit var widgetConfigurations: WidgetConfigurationRepository
        private set

    /** Phase 5.4. The device calendar, for the Calendar widget (needs READ_CALENDAR). */
    lateinit var calendar: CalendarReader
        private set

    /** Phase 6. Whether Android lets Luma arm exact alarms right now. */
    lateinit var exactAlarms: ExactAlarmAccess
        private set

    /** Phase 6. Luma's own one-shot timed actions (the scheduled rendering profile). */
    lateinit var actionScheduler: AndroidActionScheduler
        private set

    lateinit var scheduleCoordinator: ScheduleCoordinator
        private set

    @Volatile
    private var latestSchedule: RenderingSchedule = RenderingSchedule()

    /** Phase 6.2. The process-wide connection to the separate Luma Assistant APK (bound only while Luma's UI is up). */
    lateinit var assistant: AssistantConnection
        private set

    @Volatile
    private var initialised = false

    fun init(context: Context) {
        if (initialised) return
        synchronized(this) {
            if (initialised) return
            val appContext = context.applicationContext
            this.appContext = appContext

            LumaLog.sink = AndroidLogSink

            device = AndroidDeviceCapabilityDetector(appContext).detect()
            glassCapabilities = GlassCapabilityResolver.resolve(device)
            settings = DataStoreLumaSettingsRepository(appContext)
            // Phase 10: the checker learns which receiver "Device admin" means from the graph.
            permissions = AndroidPermissionChecker(appContext, LumaDeviceAdmin.component(appContext))
            appCompatibility = AndroidAppCompatibilityScanner(appContext)
            oemGuidance = OemGuidance(appContext)
            oem = oemGuidance.profile()
            appWidgets = AndroidAppWidgetHosting(appContext)
            dispatchers = DefaultDispatcherProvider
            applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            database = LumaDatabaseProvider.get(appContext)
            homeLayout = RoomHomeLayoutRepository(database)
            appCatalog = AndroidAppCatalog(appContext, dispatchers)
            appLauncher = AndroidAppLauncher(appContext)
            homeRole = AndroidHomeRole(appContext)
            screenLock = AndroidScreenLock(appContext)
            controls = AndroidSystemControls(appContext, permissions, screenLock)
            controlTiles = RoomControlTileRepository(database)
            gestureBindings = RoomGestureBindingRepository(database)
            notificationPreferences = RoomNotificationPreferenceRepository(database)
            widgetConfigurations = RoomWidgetConfigurationRepository(database)
            calendar = AndroidCalendarReader(appContext)
            keyboardSettings = LumaKeyboardSettingsSource(
                settings,
                File(appContext.filesDir, "keyboard/learned_words.txt"),
            )
            KeyboardSettingsSource.installed = keyboardSettings
            media = AndroidMediaSessionController(
                context = appContext,
                listenerComponent = android.content.ComponentName(appContext, LumaNotificationListener::class.java),
                listenerEnabled = { LumaNotificationListener.isAuthorised(appContext) },
            )
            inAppRouter = LumaInAppRouter(appContext)
            settingsActions = LumaSettingsActionHandler(settings)
            // Phase 6.2: the assistant connection exists for the process; binding happens
            // only while Luma's UI is up (LumaRoot connects and disconnects).
            assistant = AssistantConnection(appContext)
            actionDispatcher = AndroidActionDispatcher(
                context = appContext,
                inApp = inAppRouter,
                settings = settingsActions,
                controls = controls,
                media = MediaCommandAdapter(media),
                assistant = AssistantQueryAdapter { text, confirmed -> askAssistant(text, confirmed).toActionResult() },
                screenLock = screenLock,
            )
            foregroundApps = AndroidForegroundAppTracker(appContext)
            glassLayer = GlassLayerCoordinator(
                context = appContext,
                settings = settings,
                permissions = permissions,
                foregroundApps = foregroundApps,
                capabilities = glassCapabilities,
                hiddenPackages = { UnsupportedAppDetector.Resolver(appContext).hiddenPackages() },
                scope = applicationScope,
            )
            glassLayer.start()

            // Phase 6: timed actions. The handler is what a fired alarm runs; the
            // coordinator re-arms whenever the stored schedule changes. No wake lock,
            // no polling — two one-shot alarms at most, cancelled when the switch is off.
            exactAlarms = ExactAlarmAccess(appContext)
            actionScheduler = AndroidActionScheduler(appContext) { exactAlarms.capability() }
            scheduleCoordinator = ScheduleCoordinator(actionScheduler)
            ScheduledActionReceiver.install { action -> actionDispatcher.dispatch(action) }
            applicationScope.launch {
                settings.settings.map { it.schedule }.collect { schedule ->
                    latestSchedule = schedule
                    scheduleCoordinator.rearm(schedule)
                }
            }

            initialised = true
            LumaLog.i(
                TAG,
                "Luma OS ready · API ${device.sdkInt} · ${device.deviceClass} · " +
                    "max profile ${glassCapabilities.maxSupportedProfile}",
            )
        }
    }

    /** Factory for the Launcher's ViewModel; the activity asks for it by type. */
    fun launcherViewModelFactory(): ViewModelProvider.Factory = LauncherViewModel.factory(
        layoutRepository = homeLayout,
        settings = settings,
        catalog = appCatalog,
        homeRole = homeRole,
        dispatchers = dispatchers,
    )

    fun controlCenterViewModelFactory(): ViewModelProvider.Factory =
        ControlCenterViewModel.factory(controls, controlTiles, dispatchers, media)

    fun notificationsViewModelFactory(): ViewModelProvider.Factory =
        NotificationsViewModel.factory(notificationPreferences) { LumaNotificationListener.isAuthorised(appContext) }

    fun gesturesViewModelFactory(): ViewModelProvider.Factory = GesturesViewModel.factory(gestureBindings, permissions)

    /** Phase 10. The Lock screen page reads the device through [screenLock]; the one preference it owns is the Ambient over-lock choice. */
    fun lockScreenViewModelFactory(): ViewModelProvider.Factory = LockScreenViewModel.factory(
        ambient = settings.settings.map { it.ambient },
        setShowOverLock = { show -> settings.setAmbientShowOverLock(show) },
        readStatus = {
            LockScreenStatus(
                deviceSecure = screenLock.isDeviceSecure(),
                canLockNow = screenLock.canLockNow(),
                canShowOverLock = screenLock.canShowOverLockScreen(),
            )
        },
        dispatchers = dispatchers,
    )

    /**
     * One typed request to the assistant. `confirmed` is only ever `true` after the UI
     * showed the assistant's own REQUIRES_CONFIRMATION reply and the user accepted.
     * `null` → not bound / no reply; callers show that, never a made-up answer.
     */
    suspend fun askAssistant(text: String, confirmed: Boolean): AssistantResponse? =
        assistant.execute(
            AssistantRequest(
                requestId = java.util.UUID.randomUUID().toString(),
                action = AssistantActionType.ASSISTANT_QUERY,
                parameters = AssistantParameters(queryText = text),
                confirmed = confirmed,
            ),
        )

    /**
     * Re-arms the schedule from what was last read — call when Luma comes back to the
     * front, because the user may have granted "Alarms & reminders" in system Settings
     * since the alarms were set inexact.
     */
    fun refreshSchedules() {
        if (initialised) scheduleCoordinator.rearm(latestSchedule)
    }

    fun widgetsViewModelFactory(): ViewModelProvider.Factory = WidgetsViewModel.factory(
        configurations = widgetConfigurations,
        readBattery = { BatteryStatus.read(appContext) },
        calendar = calendar,
        calendarAccess = { permissions.check(PermissionId.CALENDAR).isGranted },
        media = media,
        is24Hour = { android.text.format.DateFormat.is24HourFormat(appContext) },
        dispatchers = dispatchers,
    )

    private const val TAG = "LumaGraph"
}

/** Transport commands for the action dispatcher, over the media session controller. */
private class MediaCommandAdapter(private val media: MediaSessionController) : MediaCommandHandler {
    override suspend fun command(kind: MediaCommandKind): ActionResult {
        if (!media.available) {
            return ActionResult.Failed("Grant notification access to let Luma see what is playing")
        }
        val playing = media.nowPlaying()?.isPlaying == true
        val ok = when (kind) {
            MediaCommandKind.PLAY -> if (playing) true else media.toggle()
            MediaCommandKind.PAUSE -> if (playing) media.toggle() else true
            MediaCommandKind.TOGGLE -> media.toggle()
            MediaCommandKind.NEXT -> media.next()
            MediaCommandKind.PREVIOUS -> media.previous()
        }
        return if (ok) ActionResult.Success() else ActionResult.Failed("Nothing is playing")
    }
}

/** `AssistantQuery` actions (gestures, the dispatcher) reach the assistant through here. */
private class AssistantQueryAdapter(
    private val ask: suspend (String, Boolean) -> com.luma.core.actions.ActionResult,
) : AssistantQueryHandler {
    override suspend fun query(text: String, confirmed: Boolean): com.luma.core.actions.ActionResult = ask(text, confirmed)
}

/** The assistant's reply, in the dispatcher's terms. `null` (no reply) is a failure, never a success. */
private fun AssistantResponse?.toActionResult(): com.luma.core.actions.ActionResult = when (this) {
    null -> com.luma.core.actions.ActionResult.Failed("Luma Assistant is not reachable right now — not installed, not paired, or it did not answer")
    status == com.luma.assistant.contract.AssistantStatus.OK -> com.luma.core.actions.ActionResult.Success(message)
    status == com.luma.assistant.contract.AssistantStatus.REQUIRES_CONFIRMATION -> com.luma.core.actions.ActionResult.RequiresConfirmation
    status == com.luma.assistant.contract.AssistantStatus.REJECTED -> com.luma.core.actions.ActionResult.Rejected(message ?: "The assistant refused")
    status == com.luma.assistant.contract.AssistantStatus.UNSUPPORTED_VERSION ->
        com.luma.core.actions.ActionResult.Failed("Luma Assistant speaks a different contract version; update it")
    status == com.luma.assistant.contract.AssistantStatus.UNAUTHORISED ->
        com.luma.core.actions.ActionResult.Failed("Luma Assistant refused this build")
    else -> com.luma.core.actions.ActionResult.Failed(message ?: "The assistant could not do that")
}
