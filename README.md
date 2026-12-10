# Luma OS

A modular Android customisation ecosystem built around an Apple-inspired **Liquid Glass**
design language — implemented with real Android APIs, not a WebView and not a static
prototype.

Luma OS is a *modular monolith*: one APK for the customisation ecosystem
(`com.luma.os`) plus a separate assistant APK (`com.luma.assistant`) that talks to it
over a versioned, allowlisted IPC contract.

| | |
|---|---|
| Language | Kotlin |
| UI | Native Android + Jetpack Compose (Material 3) |
| minSdk | 26 (Android 8.0) |
| compileSdk / targetSdk | 36 |
| JDK | 17 |
| Build | Gradle Kotlin DSL, version catalog, Gradle 8.14.3 wrapper |
| Persistence | Room (structured) + DataStore (preferences) + Android Keystore (secrets) |
| Modules | 36 (incl. the separate LumaAssistant APK and the isolated `integrations:system-ui` boundary) |

---

## Status: what is actually built

Phases 1 (Foundation), 2 (Visual System), 3 (Glass Layer), 4 (Launcher), 5 (Control
Center / Gestures / Ambient, Notifications / Media, Keyboard, Widgets), 6 (Alarms and the
scheduled profile, Luma Assistant), 7 (OEM registry, SystemUI boundary), 8 (Launcher
folders), 9 (other apps' widgets) and 10 (lock screen boundary) are implemented. Nothing is **faked**: where the platform forbids something, the status table
says so, and the one module that cannot ship in an ordinary APK (`integrations:system-ui`)
is kept off its classpath rather than stubbed.

### Phase 11 — EMUI OS 27 theme source kit

An isolated Huawei P30 / EMUI 12 theme design and Theme Studio handoff is in
[`emui-os-27/`](emui-os-27/). It contains two custom static wallpaper exports, original
generic icon artwork, a resource inventory, test plan and a compatibility report. It is
**not** an installable `.hwt` yet: Huawei Theme Studio must generate the proprietary
package, and a physical P30 / matching firmware is required before compatibility can be
claimed. Third-party app UIs, SystemUI and protected lock-screen controls are explicitly
out of scope unless Huawei exposes the relevant theme resources.

> **Verification status:** nothing in this repository has been compiled yet — the
> environment the code was written in has no JDK and cannot reach Gradle's repositories,
> and GitHub Actions is disabled on the repository. The code is written against the
> pinned AndroidX / Compose versions and checked structurally, but the first
> `./gradlew assembleDebug` on a real machine is still the real test. Please run it (or
> enable Actions) and report what it finds.

| Deliverable | State |
|---|---|
| Project + module architecture (34 modules) | ✅ Implemented |
| Gradle configuration, version catalog, wrapper | ✅ Implemented |
| Application + feature manifests | ✅ Implemented |
| Room database (14 entities, 3 DAO groups, migration planner; schema v2 with migration 1 → 2) | ✅ Implemented |
| DataStore preferences | ✅ Implemented |
| Device capability detection | ✅ Implemented |
| Permission management architecture | ✅ Implemented |
| Glass Engine interfaces + material model | ✅ Implemented |
| Three rendering profiles (ULTRA / BALANCED / LITE) | ✅ Implemented |
| `GlassSurface` — functional reusable glass component | ✅ Implemented |
| Glass component library (card, button, bars, slider, search, segmented control, choice group, …) | ✅ Implemented |
| **Phase 2** — material presets (clear / frosted / regular / tinted / prominent), persisted | ✅ Implemented |
| **Phase 2** — motion system respecting the system animation scale, battery saver and low RAM | ✅ Implemented |
| **Phase 2** — `GlassDialog`, `GlassBottomSheet`, `GlassSwitch`, `GlassNotification`, `GlassWidget` | ✅ Implemented |
| **Phase 2** — animated material transition (dials, presets, profile changes glide; snaps when animations are off) | ✅ Implemented |
| **Phase 2** — backdrop recorded once per scene into a `GraphicsLayer` (was: re-drawn per surface) | ✅ Implemented |
| **Phase 3** — Glass Layer policy (`core:glass-layer`): visibility precedence, overlay material, polling budget — pure, unit-tested | ✅ Implemented |
| **Phase 3** — compatibility registry + per-app mode, App Glass settings screen with live status, permission shortcuts and a faithful preview (`features:app-glass`) | ✅ Implemented |
| **Phase 3** — Luma's own floating glass controls in a `TYPE_APPLICATION_OVERLAY` window: draggable bubble → panel, Luma-owned actions only, never touch-modal or focusable (`integrations:overlay`) | ✅ Implemented — needs "Display over other apps"; Usage access optional |
| **Phase 3** — foreground-app tracker via Usage Stats, hidden over Luma / launchers / keyboards / excluded apps (`integrations:android`, `integrations:overlay`) | ✅ Implemented |
| **Phase 3** — settings v3: floating-controls switch (off by default) + per-app preset overrides (`core:preferences`) | ✅ Implemented |
| **Phase 3** — fix: blur dial at 0 now yields no backdrop pass (was floored to the profile minimum) | ✅ Implemented |
| Demonstration screens (onboarding, Glass Playground, App Glass, About) — every control wired | ✅ Implemented |
| Unit tests (pure decision logic) | ✅ Implemented |
| Instrumentation test (on-device glass rendering) | ✅ Written — needs an emulator |
| GitHub Actions CI | ✅ Implemented |
| Luma Assistant IPC contract + separate APK | ✅ Contract, bound service, trust model; **Phase 6.2** executes allowlisted actions |
| **Phase 4** — Launcher (`features:launcher`): paged adaptive app grid, glass dock, app drawer with search, long-press drag between grid / dock / remove, first-run layout, all persisted in Room (`core:database` `homelayout`) | ✅ Implemented |
| **Phase 4** — exported HOME activity (`app` `LauncherActivity`): MAIN/HOME/DEFAULT + `com.luma.os.action.HOME`, HOME role via `RoleManager` on Android 10+ with the system Home settings as the pre-10 fallback (`integrations:android`) | ✅ Implemented — Android shows Luma as a Home choice only after the user picks it |
| **Phase 4** — Home settings: wallpaper source (Luma Aurora, blurred · or device live wallpaper, which an app cannot blur — said so), reset layout with confirmation, default Home | ✅ Implemented |
| **Phase 4** — settings v4: `launcherWallpaper` (`core:preferences`) | ✅ Implemented |
| **Phase 5.1** (5.4 fix) — the flashlight's `CAMERA` permission is now declared in the manifest (it was requested but undeclared, which Android auto-denies) | ✅ Implemented |
| **Phase 5.1** — Control Center (`features:control-center`): glass sheet with 4+ quick tiles (flashlight / DND / auto-rotate really toggle; Wi-Fi / Bluetooth / airplane / battery saver open their system panels on Android 10+), brightness (needs Modify system settings) and media volume; tiles persisted in Room (`core:database` `control_tiles`) | ✅ Implemented |
| **Phase 5.1** — Gestures (`features:gestures`): swipe-down / double-tap on Luma's Home bound to Control Center / Notifications / Ambient / Luma settings / default Home, permission-aware, persisted (`gesture_bindings`) | ✅ Implemented |
| **Phase 5.1** — Ambient (`features:ambient`, `app` `AmbientActivity`): low-power clock for a device on a desk, one update per minute, plain / dim-gradient background, optional keep-screen-on only while shown; **not** an always-on display | ✅ Implemented |
| **Phase 5.2** — Notifications (`integrations:notifications`, `features:notifications`): real `NotificationListenerService` bound only after notification access; glass cards grouped by app newest-first; per-app show-in-Luma (`notification_preferences`); bounded clearable on-device history of dismissed items; open/dismiss through the system; no reply or sound claims | ✅ Implemented — needs notification access |
| **Phase 5.2** — Media (`integrations:media`): other apps' sessions via `MediaSessionManager` (needs the same grant), now-playing + transport in the Control Center, `MediaCommand` action wired | ✅ Implemented — needs notification access |
| **Phase 5.3** — Keyboard (`features:keyboard`): real `InputMethodService`, Compose keys (letters / symbols / emoji / clipboard), one-shot shift, editor-aware Enter, opt-in learned-word suggestions (bounded file, on-device, clearable), haptics / sound / height from settings v6 | ✅ Implemented — user enables it in system settings |
| **Phase 5.4** — Widgets (`features:widgets`): Clock / Calendar / Battery / Media widgets drawn by Luma from device data, placed per Home page above the app grid, width and page persisted (`widget_configurations`); the grid reflows so no app is hidden; data read only while Home is in front | ✅ Implemented — Calendar widget needs calendar access, Media needs notification access |
| **Phase 6.1** — Alarms (`integrations:alarms`): AlarmClock contract (set alarm / timer / show alarms, clock app confirms), exact-alarm gating with honest inexact fallback, one-shot scheduled actions to a non-exported receiver; first consumer: scheduled rendering profile (LITE every evening, BALANCED by day) in the Playground's performance card; settings v7 | ✅ Implemented — exact times need "Alarms & reminders" on Android 12+, otherwise a few minutes late (stated) |
| **Phase 6.1** (fix) — `SET_ALARM` declared: the `CreateAlarm` action has used the AlarmClock contract since Phase 1 without the permission Android requires | ✅ Implemented |
| **Phase 6.2** — Luma Assistant APK: typed commands parsed on-device by a small deterministic grammar (`flashlight off`, `alarm 7:30 pm gym`, `open display settings`, `call 0777…`, `open WhatsApp`, `help`) into allowlisted actions it performs from its own process (torch via CameraManager with Camera permission requested in its own screen; alarms via the AlarmClock contract; system settings screens; dialer with confirmation; app launch by label) — never guessing, refusing what it cannot do; Luma OS side: `AssistantConnection.execute`, `AssistantQuery` through the dispatcher, an "Ask Luma Assistant" card with a confirmation dialog for sensitive replies; bound only while a Luma screen is in front | ✅ Implemented — needs the assistant APK installed and signed to pair |
| **Phase 9** — Other apps' widgets (`integrations:appwidget`, `features:widgets`): the picker lists every home-screen widget other apps publish (grouped by app); adding one goes through Android's `AppWidgetHost` — `bindAppWidgetIdIfAllowed`, else the system's own bind dialog, then the widget's own setup screen if it has one — and the widget is drawn by its own app in an `AppWidgetHostView`, full width at its minimum height, size fed back to the provider, updates only while Home is in front. Long-press or the picker removes it (and releases the Android id). A widget Android no longer knows is drawn as an honest placeholder | ✅ Implemented — needs an app that publishes a widget to try it |
| **Phase 10** — Lock screen boundary (`features:lockscreen`, `integrations:android` `ScreenLock`, `core:permissions` `DEVICE_ADMIN`): no lock-screen replacement is claimed (it needs the maker's signature). What Android allows is done for real — **Lock now** as a Control Center tile and a Home gesture target, through `DevicePolicyManager.lockNow()` as a device admin with the single `force-lock` policy (the system's own activation screen; state read back, never assumed); the **Ambient clock over the lock screen** (`setShowWhenLocked`, Android 8.1+, settings v8, off by default); and whether a **screen lock is set** (`isDeviceSecure`) with the system Security screen one tap away | ✅ Implemented — Lock now needs the user to accept the system's device-admin screen |
| **Phase 8** — Launcher folders (`features:launcher`, `core:database` v2): drop an app squarely on another app to make a folder (2 × 2 preview tile), drop on a folder to join it, folder on folder merges; a folder is one cell that flows with the page; folders stay off the dock. Open → glass sheet: launch, rename, take out, unpack, remove (confirmed). Edge quarters of a cell still reorder. First real Room migration (1 → 2, `home_folders`); uninstalled apps are pruned out of folders too | ✅ Implemented — schema 2 JSON exports on first build; migration SQL is hand-written and unverified until then |
| **Phase 7.1** — OEM registry (`integrations:oem`): per-manufacturer limitation registry (Samsung, Xiaomi, Huawei, Oppo, Vivo; OnePlus battery; stock Android claims nothing) with hand-written fix paths and vendor screens resolved at runtime — the app's own system page is always the fallback. Shown under App Glass → "On this device"; Luma never flips a vendor switch itself | ✅ Implemented |
| **Phase 7.2** — SystemUI boundary (`integrations:system-ui`): the contract a *privileged* build would implement (`SystemUiHooks`, four named surfaces) and an implementation that answers "unavailable" to everything. **Not** on the ordinary APK's classpath (no `:app` dependency) — enforced by the build. See `docs/SYSTEMUI_CONTRACT.md` | ✅ Boundary implemented — no SystemUI change is possible or claimed in this APK |
| Privileged SystemUI integration (blurring *other apps'* windows, SystemUI hooks) | ⬜ Needs a platform-signed or privileged-app build; the boundary exists (7.2), the integration does not. Never claimed as available |
| Restyling a third-party app's own UI | — | Not possible without that app integrating the Luma SDK; never claimed. See `docs/GLASS_LAYER.md` |

Read [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for the layering rules,
[`docs/GLASS_ENGINE.md`](docs/GLASS_ENGINE.md) for how the material actually renders,
and [`docs/GLASS_LAYER.md`](docs/GLASS_LAYER.md) for what the Glass Layer can and cannot
do on an ordinary APK.

---

## Build

```bash
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleDebug          # also builds LumaAssistant-debug.apk
./gradlew testDebugUnitTest      # JVM unit tests (no device needed)
./gradlew lintDebug              # Android Lint across all modules
./gradlew connectedDebugAndroidTest   # instrumentation tests (device/emulator)
```

Requirements: JDK 17 and an Android SDK with platform 36. Android Studio will offer to
install both on first open.

Both APKs must be **signed with the same certificate** for the assistant IPC to work —
that is the point of the `signature`-level permission. Debug builds from the same
machine satisfy this automatically.

---

## What the Phase 1 build does

1. **Measures the device.** `AndroidDeviceCapabilityDetector` reads SDK level, RAM
   class, low-RAM flag, hardware acceleration, GLES version, GPU strings, density,
   screen class, battery-optimisation exemption and `isCrossWindowBlurEnabled`.
2. **Resolves glass capabilities.** `GlassCapabilityResolver` turns those facts into
   booleans, and `RenderingProfileRecommender` picks the highest profile the device can
   honestly sustain — de-rating to LITE under battery saver or low RAM.
3. **Renders real glass.** `GlassScene` publishes its backdrop; each `GlassSurface`
   re-draws that backdrop at scene size, offsets it so it lines up pixel-for-pixel with
   what is really behind it, blurs it with `RenderEffect`, then layers tint, specular
   highlight and a hairline border. Below Android 12 (or on LITE) it degrades to
   simulated depth with gradients — same visual language, no blur cost.
4. **Persists settings.** Every dial and the material preset write to DataStore; the
   profile override is clamped against real capabilities before it reaches a renderer.
5. **Talks to Luma Assistant.** `AssistantConnection` binds explicitly, queries
   capabilities, and reports "not installed" / "connected" / "version mismatch" honestly
   on the About screen.

### What the Phase 2 build adds

1. **Material presets.** `GlassPreset` applies role-based offsets to the six dials and
   clamps them to the legibility range; `AppGlassSettings.effectiveTuning()` is the single
   pure function that decides what a setting renders (preset applied, or a flat panel when
   App Glass is off). Chosen in Settings → App Glass and in the Playground's bottom sheet.
2. **A motion policy, not scattered durations.** `MotionProfile` (Full / Reduced / Minimal
   / Disabled) is resolved from the system animator scale, low-RAM flag and battery saver,
   provided by `GlassScene`, and read by every animated component through
   `MotionProfile.spec()`. Animations off in the OS → every transition is a real `snap()`.
3. **The remaining components.** `GlassDialog` and `GlassBottomSheet` (own window, real
   drag-to-dismiss, backdrop re-recorded for the window), standalone `GlassSwitch` (48dp
   target, `Role.Switch`, no ripple), `GlassNotification` (in-app component — it does
   **not** post to the system shade), `GlassWidget` frame + `GlassWidgetStat`.
4. **Animated material.** `animateGlassMaterialAsState` glides tint, blur, saturation,
   highlight, border, refraction, shadow and elevation together; discrete flags are
   re-derived from the animated values. Off when the OS has animations off.
5. **Backdrop cached per scene.** `GlassScene` records the backdrop once into a
   `GraphicsLayer`; surfaces `drawLayer` it. Cost per surface no longer scales with
   wallpaper complexity, and nothing re-records because a sibling redrew.

### What the Phase 3 build adds

1. **A Glass Layer that tells the truth.** Three support tiers assigned from public
   `PackageManager` data only (`GlassLayerContract`): apps that embed the Luma glass
   components (`NATIVE_INTEGRATION`), apps with a launcher activity
   (`PARTIAL_COMPATIBILITY` — meaning *only* "Luma's own floating controls may appear
   over it"), and everything else (`UNSUPPORTED`). No app's UI is restyled, read or
   intercepted; the settings screen says so.
2. **Luma's own floating glass controls.** One `TYPE_APPLICATION_OVERLAY` window,
   exactly the size of a 56 dp bubble that expands into a 296 dp panel: Open Luma,
   Prominent here (per-app preset), Hide over this app, Turn off. `WRAP_CONTENT`,
   `FLAG_NOT_TOUCH_MODAL`, `FLAG_NOT_FOCUSABLE` — touches outside it pass through, the
   app below keeps focus and Back. Compose in that window gets its lifecycle and
   saved-state owners from `OverlayViewTreeOwners`. No service, no wakelock.
3. **Policy before Android.** `OverlayVisibilityPolicy` (switch → permission → Luma in
   front → launcher/keyboard → excluded → show), `OverlayMaterialPolicy` (blur forced
   to 0, transparency capped, `FlatGlassRenderer`), `OverlayPollingPolicy` (foreground
   polled only while shown *and* consequential: 2 s, 6 s on battery saver, otherwise
   none) are pure and unit-tested; `GlassLayerCoordinator` only feeds them inputs.
4. **Honest foreground detection.** `PACKAGE_USAGE_STATS` (Usage access) is optional and
   explained; without it the panel says it does not know the app and disables the two
   app-specific actions. `queryEvents` (not `queryEventsForSelf`, which returns only
   Luma's own events) reduced by `ForegroundEventReducer` to the newest foreground
   package in a 15 s window. Event types and package names only.
5. **Settings v3.** `floatingControlsEnabled` (default off) and `perAppPresets`
   (`package → preset`, malformed entries dropped on read); a v1/v2 document reads as
   off/empty and is rewritten as v3. The App Glass screen moved to `features:app-glass`
   (feature modules never depend on each other) and shows the live status sentence from
   the policy, the permission shortcuts, a preview rendered with the real overlay
   material, and one mode chip per app from `AppGlassRegistry`.
6. **Glass Engine fix.** A blur dial at exactly 0 now produces *no* backdrop pass —
   previously `blurRadiusFor(0)` floored to the profile minimum (8 px on BALANCED),
   contradicting the documented rule; `GlassMaterialMathTest` pins both zero and the
   `[min, max]` range for non-zero requests.

### What the Phase 5 build adds

Phase 5 is being delivered in sub-phases, one feature set at a time; each is committed and documented as it lands.

**5.1 — Control Center, Gestures, Ambient.** Luma's Control Center is honest about what an app may do on a ordinary device: flashlight, Do Not Disturb and auto-rotate really toggle; Wi-Fi, Bluetooth, airplane mode and battery saver open their system panels (Android 10+); brightness needs "Modify system settings" and falls back to the Display panel; media volume always works. Tiles persist in Room. Luma's Home gets two bindable gestures (swipe down, double tap) and an Ambient clock screen that redraws once a minute and never takes a wake lock.

**5.2 — Notifications and media.** A real `NotificationListenerService`, bound by Android only after the user grants notification access, feeds a glass list grouped by app. Each app can be hidden in Luma without touching the system shade; items Luma saw dismissed go into a bounded, clearable, on-device history. Opening uses the notification's own `PendingIntent`, dismissing uses the listener API, and Luma says plainly that it cannot reply or change another app's sounds. The same grant lets `MediaSessionManager` show now-playing and transport in the Control Center and serve `MediaCommand` gestures.

**10 — Lock screen: what Android allows, done for real.** No app can replace Android's lock screen — that takes the phone maker's signature — and Luma says so on its Lock screen page rather than drawing a fake one. What the platform *does* allow is implemented through the system's own doors. **Lock now**: a "Lock" tile in the Control Center and a "Lock screen" gesture target lock through `DevicePolicyManager.lockNow()`, which Android permits only to an active device admin; until the user accepts the system's *Activate device admin* screen (Luma asks for one policy, lock-the-screen, nothing else), both ask for that instead of pretending, and the granted state is read back from the device every time a surface is shown. The page also says what device admin means in practice (withdraw it in Settings → Security; Android asks you to before uninstalling). **Ambient over the lock screen**: a persisted switch (settings v8) makes the Ambient clock ask to stay on top of the keyguard (`setShowWhenLocked`, Android 8.1+) while it is open — the keyguard underneath stays the system's and unlocking stays Android's step. **Screen lock status**: `isDeviceSecure` — with no PIN/pattern/password, the page says that Lock now only puts the device to sleep, and offers the system Security screen that sets one. A new `LumaAction.LockScreen` (normal sensitivity — locking harms nothing) goes through the same allowlisted dispatcher as every other action. Not possible and not claimed: replacing the lock screen or its notifications, reading the keyguard, or an always-on display.

**9 — Other apps' widgets, for real.** The widget picker now has a "From other apps" section: every home-screen widget installed apps publish, grouped by app, read from `AppWidgetManager`. Adding one is Android's own flow, not an imitation of it. Luma reserves an id from its `AppWidgetHost` and asks to bind (`bindAppWidgetIdIfAllowed`); if the host has not been allowed before, the **system's** confirmation dialog appears, and if the widget has a setup screen (a weather location, a calendar to show) that app's activity runs next. Only after both say yes is the widget recorded on the page — a decline releases the id and nothing is claimed. The widget is then drawn by *its own app* in a real `AppWidgetHostView`, full width at the provider's minimum height for this device; the size the layout gives it is reported back so responsive widgets adapt, and the host listens for updates only between Home's resume and pause, so nothing runs in the background. Long-press a hosted widget (or use the picker) to remove it, which also hands the id back to Android. If Android no longer knows a widget — its app was uninstalled, or the binding was lost — the cell says so and opens the picker, rather than drawing an empty box. Nothing is emulated and no data is read: the widget's app draws what it chooses to show.

**8 — Launcher folders.** Drop an app onto another app and Luma makes a folder — the app under your finger first, the one you dropped second — shown as a glass tile with a 2 × 2 preview of its first four apps and its name underneath. Drop on a folder to add to it; drop a folder on a folder to merge them. A folder is *one cell*: it takes a slot, moves and overflows with the page like any app, and it never goes in the dock (a dock slot is one tap, a folder is two). The outer quarters of a cell still mean "insert before / after", so reordering works exactly as before; only a drop squarely on another app folds. Tap a folder for a glass sheet: tap an app to open it, long-press to take it out (it lands on the folder's page), rename it (blank = "Folder"), **Unpack** to put every app back on the page in place of the folder, or **Remove** — after a confirmation — to take it off Home (nothing is uninstalled). Everything is still one pure `HomeLayoutOps` operation per gesture persisted as a whole-layout write; uninstalling an app also removes it from any folder, and a folder left empty goes. Storage is the project's first real Room migration (1 → 2: a new `home_folders` table, nothing existing touched); the `MigrationPlanner` test now has a chain to check. The migration's SQL is written to match Room's generated schema exactly, but the schema JSON only exists once KSP has run — the first build is the real test of it.

**7.1 — OEM limitations.** Every vendor's Android kills background work differently, and Luma now says which ones do it on *your* device instead of failing silently. `integrations:oem` holds a registry keyed by `Build.MANUFACTURER`: Samsung (sleeping apps), Xiaomi (autostart + "show pop-up windows while running in the background"), Huawei (app launch management + the EMUI blur note), Oppo and Vivo (background start-up), OnePlus (battery optimisation only). Each entry names what happens, what it affects in Luma, the hand-written path through the vendor's UI, and one or more **component targets** — because these screens are renamed between OS versions, every target is resolved through `PackageManager` before it is offered, and the app's own system details page (`ACTION_APPLICATION_DETAILS_SETTINGS`) is always the last fallback. The card appears under App Glass → "On this device" only when there is something to say; stock Android and Pixel show nothing. Luma opens the vendor's screen and lets you flip the switch — it never claims to have changed a vendor setting it cannot reach.

**7.2 — SystemUI, honestly.** The one thing Luma cannot do as an ordinary APK is change what `com.android.systemui` draws: the notification shade, the status and navigation bar scrims, the Recents backdrop. No permission a user can grant reaches them; it takes the ROM's platform key or a privileged-app slot. So Phase 7.2 ships the *boundary*, not a fake: `integrations:system-ui` defines `SystemUiHooks` (available / capabilities / material refresh), names the four surfaces in an enum so docs and code cannot drift, and provides `UnavailableSystemUiHooks` — the only implementation, unit-tested to stay `available = false`. The module compiles and tests on its own but **is not a dependency of `:app`**, so nothing in the shipped APK can even name a SystemUI capability. What a privileged variant would need (separate build, versioned IPC like `assistant:contract`, no new assumptions in the ordinary APK) is written down in `docs/SYSTEMUI_CONTRACT.md`. Until then the status table says "not available", and that is the truth.

**6.2 — Luma Assistant.** The separate assistant APK now does things: a small, deterministic on-device grammar turns a typed line into one of the contract's allowlisted actions, and the assistant performs it from its own process — flashlight (torch; it asks for Camera in its own screen because Android requires it for the LED), alarm (handed to the clock app, which confirms), a system settings screen, a call (the OS side asks you first; only your confirmation re-sends the request), or an app by name (resolved against installed launchable apps; ambiguous names are refused, not guessed). Anything else is refused with what it *can* do. There is no model, no network and no microphone: the assistant has no `INTERNET` or `RECORD_AUDIO` permission at all. On the OS side, the Playground gets an "Ask Luma Assistant" card that says plainly when the APK is missing or unpaired, and `AssistantQuery` gestures go through the same dispatcher as everything else. The binder exists only while a Luma screen is in front.

**6.1 — Alarms and the scheduled profile.** Luma has no alarm engine and says so: "set an alarm" hands the request to the device's clock app through the public `AlarmClock` contract, and the clock app confirms on its own screen (Luma never sets `SKIP_UI`). For its own timed needs Luma arms one-shot alarms through `AlarmManager`: exact while the user has granted "Alarms & reminders" (Android 12+), otherwise inexact — and the settings card says which applies and links to the grant. The first consumer is "Switch automatically": LITE glass from the evening, BALANCED from the morning, two alarms at most, cancelled when the switch is off, re-armed whenever Luma next runs after a restart. Only a rendering-profile switch or an in-app settings screen may be scheduled — nothing that dials, spends or opens another app unattended.

**5.4 — Widgets.** Luma's own widgets — Clock, Calendar, Battery, Media — sit in a row above the app grid on any Home page, added from the long-press menu ("Widgets on this page"). Each is a real view of device data: the clock ticks once a minute and only while Home is in front; the Calendar widget reads the next 24 hours from the calendar provider and, until calendar access is granted, says so instead of showing invented events; Media shows what is playing with play/pause and skip (notification access). The launcher measures the strip and shrinks its grid accordingly, reflowing apps onto the next page rather than hiding the last row. Hosting *other apps'* widgets is not in this build.

**5.3 — Keyboard.** A real `InputMethodService` with Compose-rendered keys: QWERTY letters with one-shot shift, a symbols layout, a curated emoji panel and a clipboard panel; Enter follows the editor's action. Suggestions come only from words the user has committed, only after switching learning on, kept in a bounded file on-device, clearable from the Keyboard settings. Height, haptics and sound follow Luma's settings (schema v6). Android binds the keyboard only after the user enables "Luma Keyboard" and selects it; Luma never switches the IME itself.



1. **A launcher that is a real Home.** `LauncherActivity` (`:app`) is an exported
   `MAIN`/`HOME`/`DEFAULT` activity with `singleTask` + `stateNotNeeded`, plus the
   explicit `com.luma.os.action.HOME` action that other Luma screens use to open Home.
   `QUERY_ALL_PACKAGES` is declared in `:features:launcher` with its rationale — a home
   screen must list every installed app — and Luma has no network permission.
2. **Default Home, honestly.** `AndroidHomeRole` asks `RoleManager.isRoleHeld(ROLE_HOME)`
   on Android 10+ and uses `createRequestRoleIntent` for the system confirmation dialog;
   before 10 it resolves the HOME intent and links to the system Home settings. Nothing
   sets itself as default silently.
3. **Layout as data, not state.** `HomeLayoutSnapshot` is one immutable value; every
   gesture goes through the pure `HomeLayoutOps` (move / add / remove / fitDock / prune,
   with flowing pages and a dock that evicts to page 0) and is persisted as one
   whole-layout transaction. `DropTargetResolver` turns the pointer and the measured
   zones into a target (remove wins over everything). The snapshot also knows whether it
   has *ever* been initialised, so a user who removes every app keeps an empty Home.
4. **First run.** `HomeLayoutDefaults.populate` fills the dock from the usual suspects
   (dialer, messaging, browser, camera, settings) and the pages alphabetically.
5. **Two wallpapers, one truth.** With *Luma Aurora* the activity paints its own
   backdrop and the glass blurs it. With the *device wallpaper* the window is transparent
   (`windowShowWallpaper`), and because Android gives an app no access to the pixels
   behind its window, the material is flattened (blur 0, transparency ≤ 0.30) — the
   settings sheet states this instead of pretending to blur.
6. **Settings v4.** `appearance.launcherWallpaper`; v3 documents read as LUMA.

---

## Repository layout

```
LumaOS/
├── app/                    # Luma OS shell: composition root, navigation, assistant client
├── core/
│   ├── common/             # Result types, dispatchers, time, logging, module descriptors
│   ├── database/           # Room: 14 entities, DAOs, migrations (v2), provider
│   ├── preferences/        # DataStore settings document + mapping
│   ├── security/           # Android Keystore secret store, signature verification
│   ├── device/             # Capability detection, power restrictions
│   ├── permissions/        # Permission catalog, statuses, checker
│   ├── design/             # Shape / spacing / palette tokens, backdrop, motion policy (MotionProfile)
│   ├── glass-capabilities/ # Compose-free glass contracts: profiles, specs, tuning, presets
│   ├── glass/              # Glass Engine: material model + animation, GlassScene, GlassSurface, all glass components
│   ├── glass-layer/        # Glass Layer policy: support tiers, overlay visibility / material / polling, foreground reducer
│   ├── glass-renderer/     # RenderEffect backdrop-blur renderer
│   ├── theme/              # Material 3 theme
│   └── actions/            # Allowlisted action model + confirmation policy
├── features/               # onboarding, home, customization, app-glass, launcher, control-center, gestures, ambient, lockscreen, notifications, keyboard, widgets (all implemented)
├── integrations/           # android, overlay, media, notifications, alarms, oem, appwidget (implemented); system-ui = isolated privileged boundary, not on the APK's classpath
├── assistant/contract/     # Versioned IPC contract, validator, codec
├── LumaAssistant/          # Separate assistant APK
├── build-logic/            # Reserved for convention plugins (see its README)
└── gradle/                 # libs.versions.toml + wrapper
```

---

## Non-negotiables this codebase follows

- **No WebView anywhere.**
- **No fabricated capabilities.** A feature is only offered when the device supports it;
  unsupported options are rendered disabled *with a reason*, never hidden.
- **No permission bypass.** Where Android forbids an operation, Luma opens the real
  system Settings screen that can grant it.
- **No accessibility-service exploitation.** `PermissionId` contains no accessibility
  entry at all, and a unit test asserts that stays true.
- **No screen capture or input interception** of other apps. The Glass Layer can only
  draw Luma's own floating controls (a touch-modal-free, focus-free window exactly their
  size) and recognise apps that integrate the SDK. `SYSTEM_ALERT_WINDOW` is declared for
  exactly that window and `PACKAGE_USAGE_STATS` (optional) for "which app is in front?";
  nothing else was added — still no accessibility service, `INTERNET`, `WAKE_LOCK` or
  `FOREGROUND_SERVICE`.
- **No idle background work.** Nothing animates or re-renders while the user is not
  interacting; the backdrop is procedural and static.
- **No network access** in Phase 1. `app` and `LumaAssistant` declare no `INTERNET`
  permission.

---

## License

Proprietary — all rights reserved.
