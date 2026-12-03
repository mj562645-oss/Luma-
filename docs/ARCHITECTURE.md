# Luma OS architecture

Luma OS is a **modular monolith**: one deployable ecosystem APK assembled from 31 library
modules, plus a second, separately installable assistant APK. Modules are independently
maintained and independently testable, but they ship together and share one process.

---

## 1. Layering

```
                 ┌──────────────────────────────────────────────┐
   composition   │  app (com.luma.os)        LumaAssistant      │
                 │  LumaGraph · LumaRoot · AssistantConnection  │
                 └───────────────┬──────────────────────────────┘
                                 │ depends on
        ┌────────────────────────┼────────────────────────┐
        │                        │                        │
   features/*              integrations/*           assistant/contract
   (presentation +          (platform adapters —      (typed wire models,
    feature state)           Android/OEM/overlay)      validator, codec)
        │                        │                        │
        └────────────┬───────────┴────────────────────────┘
                     │ depends on
                  core/*
        ┌────────────┴───────────────────────────────────┐
        │  glass · glass-renderer · theme · design       │  presentation infrastructure
        │  glass-layer · glass-capabilities · device ·   │  capability + policy
        │  permissions                                  │
        │  database · preferences · security · actions   │  data + contracts
        │  common                                         │  shared kernel
        └────────────────────────────────────────────────┘
```

### The rules

1. **Dependencies point inward only.** `features/*` may depend on `core/*` and
   `integrations/*`; never on another feature module. `core/*` never depends on
   `features/*`. `app` is the only module allowed to depend on everything.
2. **`core:common` depends on nothing.** It holds the result type, dispatcher provider,
   clock, logging facade and the `LumaModuleDescriptor` interface.
3. **Compose-free where possible.** Capability policy (`core:glass-capabilities`),
   Glass Layer policy (`core:glass-layer`), persistence models (`core:preferences`) and
   the IPC contract (`assistant:contract`) avoid Compose types, so they are unit-testable
   on the JVM with no Android runtime.
4. **Platform adapters isolate Android.** Anything that touches `PackageManager`,
   `Settings`, `AlarmManager`, OEM quirks or window flags lives in `integrations/*`, so a
   feature module describes *what* it wants and an adapter decides *whether Android
   allows it*.

---

## 2. Module responsibilities

### `core:common`
`AppResult` / `AppError` — failures are values, so an unsupported capability is a return
value rather than an exception. `DispatcherProvider` and `TimeProvider` are injection
points for testability. `LumaLog` is a sink-based facade: with no sink installed it is a
no-op, which keeps unit tests silent and means nothing is logged before `LumaGraph` runs.

### `core:device`
`AndroidDeviceCapabilityDetector` reads the device once. `DeviceCapabilities` is a plain
value object — no Android types — so every downstream decision is unit-testable.
`PowerRestrictions` answers the narrow questions Luma actually acts on.

### `core:glass-capabilities`
The Compose-free glass contracts: `RenderingProfile` (ULTRA/BALANCED/LITE),
`GlassProfileSpec` (the numeric envelope each profile may spend), `GlassCapabilities`
(resolved booleans + `supports(profile)` + `clamp(profile)`), `GlassTuning` (the six user
dials), `GlassTokens` (their legal bounds) and `GlassPreset` (the five named materials as
clamped offsets on the dials). `RenderingProfileRecommender` is the policy that picks a
default and explains it.

### `core:design`
Shape, spacing, colour and motion tokens, plus the motion *policy*: `MotionProfile`
(Full / Reduced / Minimal / Disabled), the pure `MotionProfileResolver` ladder and
`rememberMotionProfile`, which reads the system animator scale. It depends on no other
Luma module.

### `core:glass`
The Glass Engine: `GlassMaterial`, `GlassMaterialMath` (+ `GlassMaterialParams.derive`),
`GlassMaterialAnimation` (animated material transition), `GlassScene` (records the
backdrop into one `GraphicsLayer`, provides material + motion profile), `GlassSurface`,
`GlassWindow` (what dialog/sheet windows need to sample the backdrop), the `GlassRenderer`
contract, `FlatGlassRenderer` (always-available fallback) and the component library:
`GlassCard`, `GlassButton`, `GlassTextButton`, `GlassIconButton`, `GlassIconContainer`,
`GlassToolbar`, `GlassNavigationBar`, `GlassSlider`, `GlassSwitch`/`GlassSwitchRow`,
`GlassSearchBar`, `GlassSegmentedControl`, `GlassChoiceGroup`, `GlassDialog`,
`GlassBottomSheet`, `GlassNotification`, `GlassWidget`/`GlassWidgetStat`. See
[`GLASS_ENGINE.md`](GLASS_ENGINE.md).

### `core:glass-layer`
Compose-free and Android-free contracts and policies for everything Luma draws *outside
its own UI*: the support tiers (`AppGlassSupport`, `InstalledAppInfo`, the
`GlassLayerContract` SDK-metadata key), `OverlayVisibilityPolicy` (the one decision
whether the floating controls may be on screen, and the sentence explaining it),
`OverlayMaterialPolicy` (no blur, capped transparency), `OverlayPollingPolicy` (poll only
when the answer can change something), `ForegroundEventReducer` (usage events → the app
in front), and the two interfaces the Android side implements (`ForegroundAppTracker`,
`GlassLayerController`). Every rule is a JVM unit test.

### `core:glass-renderer`
`RenderEffectGlassRenderer` — the Android 12+ backdrop-blur implementation (draws the
scene's recorded backdrop layer, offset to align, under a `RenderEffect` blur), plus
`rememberLumaGlassRenderer(capabilities)` which chooses a renderer without ever
constructing the expensive path on a device that cannot use it.

### `core:database`
One Room database, 14 entities, three DAO groups (`CustomizationDao`, `HomeDao`,
`SystemDao`), a `MigrationPlanner` that validates the migration chain at test time, and
`LumaDatabaseProvider` as the single connection owner. Schemas are exported to
`core/database/schemas/` so future migrations are written against the real history.
Destructive migration is deliberately **not** enabled. Schema version is **2**: the first
real migration (`MIGRATION_1_2`, Phase 8) adds the `home_folders` table; its SQL is
hand-written to match the entity and must be validated against the exported schema on the
first build.

`homelayout/` is the Launcher's persistence: `HomeLayoutRepository` (one `Flow` of the
whole `HomeLayoutSnapshot`, whole-layout writes of a `HomeArrangement` — items *and*
folders), `RoomHomeLayoutRepository` (three observed tables → one snapshot,
`withTransaction`, a default layout row that `ensureLayout` / `replaceAll` keep in
place), `HomeLayoutMapper` (storage convention: dock items are stored with
`positionX = -1`, the domain model uses `HomeArea.DOCK`; a folder is one `home_folders`
row with its members as a comma-separated list, because package names cannot contain
commas and writes are whole-layout anyway) and `HomeLayoutDefaults` (the first-run
layout generator). The domain types `HomeFolder`, `HomeCell` (app | folder, what the
grid draws) and `HomeKey` (the identity of anything draggable) live here so both the
database and the launcher's pure ops speak the same language.

### `core:preferences`
`LumaSettings` is one aggregate document. `LumaSettingsMapper` is the only code that knows
the DataStore keys, and it degrades instead of throwing: unknown enum names fall back to
defaults, glass dials are clamped, and a future schema version is not misread as current.
Schema v4 (Phase 4) adds `appearance.launcherWallpaper` (`LUMA` | `SYSTEM`, additive);
v8 (Phase 10) adds `ambient.showOverLock` (additive; a v7 document reads as off).

### `core:permissions`
`PermissionId` enumerates every permission Luma may ask for, each with its grant mechanism
(`RUNTIME` dialog vs `SPECIAL_SETTINGS` screen), title and rationale. `PermissionStatus`
distinguishes `DENIED` from `UNAVAILABLE` — the latter means the UI must not offer a
control that cannot work. There is no accessibility entry, by design.

Phase 10 adds `DEVICE_ADMIN` (`SPECIAL_SETTINGS`, screen `ACTION_ADD_DEVICE_ADMIN`): the
only thing Android lets an app do about the lock screen. The checker is handed the admin
`ComponentName` by the composition root (`LumaGraph`) because the receiver class lives in
`:integrations:android`; `null` reads as not granted. `BIND_DEVICE_ADMIN` is never
requested — it is the permission that guards the receiver, and only the system holds it.

### `core:security`
`AndroidKeystoreSecretStore` (AES-256-GCM, key never leaves the Keystore) and
`PackageSignatureVerifier`, which underpins the assistant trust model.

### `core:actions`
`LumaAction` is a sealed interface — the allowlist. `ActionPolicy` assigns a sensitivity
to every action and refuses sensitive ones without an explicit confirmation, so the rule
is enforced in one place for every entry point (UI, assistant, future widgets). Phase 10
adds `LockScreen` (no payload, `NORMAL`: locking harms nothing, and a gesture must be able
to fire it); the dispatcher refuses honestly while Luma is not an active device admin.

### `features:launcher`
Luma's home screen (Phase 4; folders in Phase 8). `model/` is pure and unit-tested:
`HomeLayoutOps` (the only code that changes a layout — move / add / remove / fold /
removeFromFolder / renameFolder / unpackFolder / fitDock / prune, with flowing pages and
dock eviction; a folder is one cell identified by `HomeKey.Folder`), `DropTargetResolver`
+ `DropZones` (pointer and measured rectangles → grid slot *with a zone*: outer quarters
insert before / after, the centre drops onto the occupant → folder; dock slot; remove),
`LauncherSearch`. `LauncherViewModel` is the
plain state holder (layout flow + settings + catalog + HOME role; every callback is one
repository write). `LauncherScreen` and its pieces (`HomeGridPage` with the folder tile
`FolderGlyph`, `HomeDock`, `AppDrawerSheet`, `HomeFolderSheet`, `HomeSettingsSheet`,
`DragController`) are Compose and know nothing
about Android — the activity in `:app` hands them data and callbacks. The exported
`LauncherActivity` lives in `:app` because it needs the composition root.

### `features:app-glass`
The App Glass feature: `AppGlassRegistry` (scanner facts + settings + permission → one
`AppGlassMode` per installed app, pure) and the Settings → App Glass screen built from
it — floating controls switch, live Glass Layer status, permission shortcuts, a preview
rendered with the overlay material, per-app exclusions and per-app preset overrides.

### `integrations:android`
Platform adapters that need no window: `OemProfile`, `SystemIntents` (opens the real
Settings screen that can grant a permission, or Luma's own Home via
`com.luma.os.action.HOME`), `AndroidAppCompatibilityScanner` (`PackageManager` → support
tiers via `GlassLayerContract`), `AndroidForegroundAppTracker` (Usage Stats
`queryEvents` → `ForegroundApp`, `null` when unknown), and the Phase 4 launcher adapters:
`AppCatalog` / `AndroidAppCatalog` (MAIN/LAUNCHER apps with labels and icons, Luma
itself excluded, read on IO), `AndroidAppLauncher` (`getLaunchIntentForPackage` → boolean,
never throws) and `HomeRoleChecker` / `AndroidHomeRole` (`RoleManager` on Android 10+,
HOME-intent resolution before). Reads only public package data and usage event types +
package names.

Phase 10 adds the lock-screen boundary: `ScreenLock` / `AndroidScreenLock`
(`KeyguardManager.isDeviceSecure`, `DevicePolicyManager.isAdminActive` + `lockNow()`,
the admin setup intent, `canShowOverLockScreen()` = Android 8.1+), `LumaDeviceAdmin`
(the receiver `ComponentName` and the `ACTION_ADD_DEVICE_ADMIN` intent with the
`EXTRA_DEVICE_ADMIN` / `EXTRA_ADD_EXPLANATION` extras), `LumaDeviceAdminReceiver`
(declared in this module's manifest with `BIND_DEVICE_ADMIN` and the
`luma_device_admin` policy file — `force-lock` only; callbacks log, nothing more) and
`securitySettingsIntent()`. `SystemControls` gains `ControlKind.LOCK_SCREEN`, a
`MOMENTARY` capability and a `Performed` outcome (a button, not a switch), and
`SystemIntents.permissionScreenIntent` returns the grant screen as an intent so hosts can
launch it for a result and re-read the device on return.

### `integrations:overlay`
The Glass Layer's Android side. `FloatingControlsWindow` owns the single
`TYPE_APPLICATION_OVERLAY` window (`WRAP_CONTENT`, `FLAG_NOT_TOUCH_MODAL`,
`FLAG_NOT_FOCUSABLE`) and its Compose host (`OverlayViewTreeOwners` supplies the
lifecycle and saved-state owners Compose needs without an Activity). `FloatingGlassControls`
is the bubble/panel composable (also used, inert, as the settings preview).
`UnsupportedAppDetector` resolves the packages never floated over (Luma, launchers,
keyboards). `GlassLayerCoordinator` implements `GlassLayerController`: it observes
settings, re-reads permissions, tracks Luma's own foreground state, polls the foreground
app only per `OverlayPollingPolicy`, and drives the window from
`OverlayVisibilityPolicy`. No service, no wakelock, no notification channel.

### `integrations:oem`
Vendor knowledge as data. `OemProfile` (detected from `Build.MANUFACTURER`) carries the flags the glass layer and launcher already consume (`aggressiveBackgroundRestriction`, `blurQuirks`, `customisedSystemUi`). `OemRegistry` maps a profile to `OemLimitation`s — title, what happens, what it affects in Luma, a hand-written path, and `OemFixTarget`s (vendor component names, or a standard Android action as the guaranteed fallback). `OemGuidance` is the only class that touches `Context`: it resolves each target through `PackageManager` before it is offered and opens it with `startActivity`. Rules: no target is shown unless it resolves; the last target of every fix is always `ACTION_APPLICATION_DETAILS_SETTINGS`; Luma never changes a vendor setting itself. The card lives in `features:app-glass` ("On this device"), which is the only feature module allowed to depend on this integration.

### `integrations:system-ui`
The privileged boundary — see `docs/SYSTEMUI_CONTRACT.md`. Contains `SystemUiHooks`, `SystemUiCapability` and `UnavailableSystemUiHooks`, nothing else. **`:app` does not depend on it**; the module is compiled and unit-tested on its own so the seam is real, but it is unreachable from the ordinary APK. A privileged variant (platform-signed or `priv-app`) would implement the interface in a separate build and expose it over a versioned IPC contract; the ordinary APK would then discover it the way it discovers Luma Assistant, and keep showing "unavailable" when it is absent.

### `assistant:contract`
The versioned IPC contract: `AssistantContract` (constants), `AssistantRequest` /
`AssistantResponse` / `AssistantCapabilities` (typed models), `AssistantRequestValidator`
(rules both APKs run) and `AssistantContractCodec` (Bundle ⇄ models, primitives only).

### `LumaAssistant`
A separate APK. `LumaAssistantService` is a `Messenger`-based bound service protected by a
`signature`-level permission and a second, independent bind-time certificate check.

---

## 3. Composition root

There is no DI framework. `LumaGraph` is an explicit, idempotent object graph initialised
once from `LumaApplication`. Every dependency is visible in one file, nothing is
reflectively discovered, and feature modules receive what they need rather than reaching
for a global.

When to revisit: if the graph grows past ~15 collaborators, or a second build flavour
appears, move to constructor injection with a generated graph. Until then the explicit
root is easier to review than a framework.

Phase 4 adds the database (`LumaDatabaseProvider.get`), `RoomHomeLayoutRepository`, the
app catalog, the app launcher, the HOME-role reader and the `DispatcherProvider`, plus
`launcherViewModelFactory()` — the one place the Launcher's `ViewModel` is constructed.

---

### Phase 5 feature modules

| Module | Responsibility | Depends on |
| --- | --- | --- |
| `features:control-center` | Quick tiles, brightness / volume sliders, media card; policy for which controls are real toggles vs. system panels | `core:*`, `integrations:android`, `integrations:media` |
| `features:gestures` | Gesture → target catalog (incl. Phase 10's "Lock screen", gated on `DEVICE_ADMIN`), binding persistence, permission-aware routing | `core:*`, `integrations:android` |
| `features:ambient` | Clock formatting, minute tick, battery summary, background choice, "over lock screen" pill (Phase 10; the activity applies `setShowWhenLocked`) | `core:*`, `integrations:android` |
| `features:notifications` | Grouping by app, per-app show-in-Luma, history, authorisation card | `core:*`, `integrations:notifications` |
| `features:keyboard` | `InputMethodService` host, Compose key layouts, `KeyboardController` (pure), learned-word suggestions | `core:common`, `core:preferences` |
| `features:widgets` | Clock / Calendar / Battery / Media widgets, per-page placement, `WidgetsViewModel` (reads only while Home is resumed); a `hosted` slot in the strip and a "From other apps" section in the picker for widgets hosted through `integrations:appwidget` (Phase 9) | `core:*`, `integrations:android`, `integrations:media`, `integrations:appwidget` |
| `features:lockscreen` (Phase 10) | The Lock screen page: screen-lock status, Lock now / device-admin status, the "Ambient over lock screen" switch (settings v8); states what is impossible (no lock-screen replacement, no lock-screen notifications, no always-on display). `LockScreenViewModel` takes the settings flow, the write and a status reader as parameters — no Context, no repository | `core:*`, `integrations:android` |

| Integration module | Responsibility |
| --- | --- |
| `integrations:notifications` | `NotificationListenerService` + `NotificationFeed` (process-wide `StateFlow`, PendingIntents kept inside), snapshot mapping |
| `integrations:media` | `MediaSessionController` over `MediaSessionManager`; visible only with notification access |
| `integrations:alarms` | `AlarmClockIntents` (alarm/timer/show → clock app), `ExactAlarmAccess` + pure `ExactAlarmPolicy`, `AndroidActionScheduler` → non-exported `ScheduledActionReceiver` → `ScheduledActionHandler` (installed by the app with the `ActionDispatcher`), `RenderingSchedulePlanner` (pure), `ScheduleCoordinator` |
| `integrations:android` (extended) | `SystemControls` (quick settings; Phase 10 adds the momentary `LOCK_SCREEN` tile), `ScreenLock` + `LumaDeviceAdmin` + `LumaDeviceAdminReceiver` (Phase 10), `BatteryStatus`, `CalendarReader` (`CalendarContract.Instances`, read-only, empty without READ_CALENDAR), `AndroidActionDispatcher`, `GestureRouter` collaborators |
| `integrations:appwidget` (Phase 9) | `AppWidgetHosting` boundary + `AndroidAppWidgetHosting` over a real `AppWidgetHost`: offers (`getInstalledProviders`, `<queries>` APPWIDGET_UPDATE), allocate / `bindAppWidgetIdIfAllowed` → else `ACTION_APPWIDGET_BIND` for the system dialog, `ACTION_APPWIDGET_CONFIGURE` when the widget has a setup screen, `HostedAppWidgetView` (long-press reaches the host), size options, listening only while Home is resumed; pure `HostedWidgetOptions` codec, `HostedWidgetSizing` (provider px → dp), `AppWidgetOffers.group` |

`features:launcher` exposes two slots the app fills — `widgetStrip(page)` (composed above the pager; its measured height is subtracted from the grid's row count, and `HomeLayoutOps.fitPages` reflows apps onto later pages so nothing is hidden) and `onOpenWidgets(page)` (long-press menu → picker). The launcher never depends on `features:widgets`.

`core:database` gained `WidgetConfigurationRepository` over the existing `widget_configurations` table; the entity has no page column, so the Home page is stored in the options map under the reserved key `page`.

Timed actions (`integrations:alarms`, Phase 6): only the closed `ScheduledAction` set (`SetRenderingProfile`, `OpenSettings`) can be armed; it is encoded to intent primitives by `ScheduledActionCodec`, fired by a non-exported receiver, and dispatched through the same `ActionDispatcher`/`ActionPolicy` as a tap. `ScheduleCoordinator` re-arms from the settings flow (and the app calls `LumaGraph.refreshSchedules()` on resume, after a possible "Alarms & reminders" grant). No boot receiver: the schedule is re-armed whenever the process starts.

Settings schema v5 added `ambient.*`; v6 added `keyboard.*`; v7 added `schedule.*` (rendering schedule, off by default); v8 added `ambient.showOverLock` (Phase 10, off by default) (height, haptics, sound, learn-words, clipboard key — all additive, missing keys read as defaults, learning off by default).

The IME composes into a window with no Activity. Like the overlay in Phase 3 it installs its own `LifecycleOwner`/`SavedStateRegistryOwner` (`KeyboardHost`), and it reads settings through a `KeyboardSettingsSource` that the app's composition root installs at startup (`LumaGraph`); the DataStore file is process-wide, so app and IME see the same document.

### Luma Assistant (Phase 6.2)

The assistant APK is an *executor*: Luma OS binds it (same-signature permission + bind-time certificate check) and sends typed, allowlisted `AssistantRequest`s. A typed line is an `ASSISTANT_QUERY` whose `queryText` the assistant parses with `AssistantGrammar` (pure, verb-anchored, unit-tested) into a `ParsedCommand`; `AssistantExecutor` performs it through public Android APIs or refuses with a reason. Its capability set is only what it can do from its own process (flashlight, alarm, system settings, dial, launch app) — rendering profile, app glass and media stay with Luma OS and are reported `UNSUPPORTED`. Sensitive outcomes (a call) come back `REQUIRES_CONFIRMATION`; Luma OS shows the question and re-sends with `confirmed = true` only after the user accepts. `AssistantConnection.execute` correlates replies by request id (`CompletableDeferred`, bounded timeout; no reply → failure, never a guess). The dispatcher's `AssistantQuery` goes through `AssistantQueryHandler`, so gestures and the Playground card share one path.

### Phase 10 — lock screen boundary
An ordinary app cannot replace the keyguard, so the boundary is drawn honestly: `features:lockscreen` states it and offers only what the platform allows. `LumaGraph` creates `screenLock = AndroidScreenLock(appContext)`, hands `LumaDeviceAdmin.component(appContext)` to `AndroidPermissionChecker` (so `PermissionId.DEVICE_ADMIN` means "our receiver is active") and `screenLock` to `AndroidSystemControls` (the Lock tile) and `AndroidActionDispatcher` (the `LockScreen` action behind the gesture target). Every surface reads the device when shown — the Control Center re-reads after any grant screen returns (launched for a result), the Lock screen page re-reads on resume and after its two system screens, the permissions tab re-reads on resume — and "granted" is never inferred from the user having visited a screen. `AmbientActivity` applies `setShowWhenLocked` from `ambient.showOverLock` (8.1+) while it is composed and clears it on dispose. No service, receiver logic or background work is involved beyond the system's device-admin callbacks, which only log.

### Phase 7 — OEM guidance
`LumaGraph.oemGuidance` (`OemGuidance(appContext)`) is created next to `oem`; `LumaRoot` passes `limitations()`, `availableTargets(fix)` and `open(fix)` into `AppGlassScreen` as three optional parameters, so the feature module never holds a `Context`. The module inventory lists `:integrations:oem` as implemented and `:integrations:system-ui` as `implemented = false` with the reason ("privileged boundary; not on this APK's classpath").

## 4. Data flow for a settings change

```
GlassSlider (features:home)
   → onTuningChange(GlassTuning)                 [UI event]
   → LumaSettingsRepository.setTuning(tuning)    [core:preferences]
   → DataStore edit { }                          [persisted locally]
   → settings Flow emits
   → LumaRoot recomposes
   → settings.appGlass.effectiveTuning()         [preset applied, or DISABLED]
   → GlassScene(tuning = …) resolves a target GlassMaterial
   → animateGlassMaterialAsState(target) glides to it (or snaps) under MotionProfile
   → every GlassSurface in the subtree re-renders on the animated material
```

### Glass Layer: the floating-controls decision

```
inputs (any order)                          where it is read
  settings document (DataStore Flow)   →  GlassLayerCoordinator.start()
  Luma foreground (activity callbacks) →  onLumaForegroundChanged()   (400 ms debounce)
  foreground app (Usage Stats poll)    →  pollLoop(), only per OverlayPollingPolicy
  permissions (canDrawOverlays, usage) →  re-read on every evaluation
        │
        ▼
  OverlayVisibilityPolicy.decide(config, lumaInForeground, foregroundPackage)
        │
   Show ─┴─ Hide
    │       └─ FloatingControlsWindow.hide()  (composition disposed)
    ├─ OverlayMaterialPolicy.tuningFor(config, overPackage)   (blur 0, transparency ≤ 0.30)
    ├─ FloatingControlsUi → Compose in the overlay window (FlatGlassRenderer)
    └─ GlassLayerStatus → Settings → App Glass ("Status: …")
```

See `docs/GLASS_LAYER.md` for the capability model, the window flags and what is
deliberately not attempted.

Choosing a material preset travels the identical path (`setPreset(preset)`); the preset is
applied inside `AppGlassSettings.effectiveTuning()`, a pure function, so "what does this
setting render?" is a unit test. No event bus, no global mutable state, no polling. The
profile override travels the same path and is clamped by `GlassCapabilities.clamp` before
it reaches a renderer, so a stale preference can never ask a device for blur it cannot do.

---

## 5. Testing strategy

| Layer | Test type | Example |
|---|---|---|
| Policy and maths (`core:glass-capabilities`, `core:glass`, `core:device`) | JVM unit | profile recommendation, material maths, device class |
| Persistence mapping (`core:preferences`, `core:database`) | JVM unit | settings round trip, migration chain |
| Contracts (`core:actions`, `assistant:contract`) | JVM unit | allowlist, confirmation, validation |
| Glass Layer policy (`core:glass-layer`, `features:app-glass`, overlay rules) | JVM unit | visibility precedence and explanations, no-blur/capped-transparency material at the maths, polling budget, foreground reduction, per-app mode, hidden-package rule, window geometry |
| Rendering (`core:glass`) | Instrumented | a glass scene lays out and a button is clickable |

Pure logic is kept out of Compose/Android types precisely so the interesting rules are
tested without Robolectric. Compose rendering is verified on a device, because that is
the only place it can be.

---

## 6. Performance rules the architecture enforces

- **Nothing renders while idle.** The backdrop is procedural and static; there is no
  animation loop and no `withFrameNanos` anywhere in the codebase. Every animation is a
  Compose `AnimationSpec` that exists only while a target value is in flight.
- **The expensive path is opt-in by capability.** `RenderEffectGlassRenderer` is only
  constructed when `supportsBackdropBlur` is true, and it delegates to
  `FlatGlassRenderer` per-surface when the material resolves to no blur.
- **The backdrop is rasterised once per scene.** Surfaces draw the recorded
  `GraphicsLayer`; sibling invalidation never re-records it.
- **Motion is a capability too.** `MotionProfileResolver` disables animation when the OS
  does and reduces it on low-RAM or battery-saver devices; components skip transitions
  outright when `isAnimationEnabled` is false rather than running 0ms ones.
- **Cost is capped by profile.** `GlassProfileSpec.maxLiveSurfaces` is the documented
  budget for how many glass surfaces a layout should show at once.
- **Battery saver and low RAM de-rate immediately** — both force LITE.
- **The overlay never samples a backdrop.** The floating-controls window uses the
  simulated-depth path by policy (`OverlayMaterialPolicy` forces blur to 0) and installs
  `FlatGlassRenderer` explicitly, so it costs no blur passes regardless of device class.
- **The overlay polls only when the answer matters.** The foreground-app question is a
  Usage Stats query; `OverlayPollingPolicy` returns `0` (no periodic work) unless the
  controls are on screen, Usage access is granted and an exclusion / per-app preset /
  open panel makes the answer consequential; battery saver triples the interval.
- **No wakelocks, no foreground services, no network.** The Glass Layer is a window, not
  a service; it disappears with the process.
