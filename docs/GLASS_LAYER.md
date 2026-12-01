# The Luma Glass Layer

The Glass Layer is the part of Luma OS that reaches *outside Luma's own UI*: what
happens when another app is in front. This document states what the layer does, what it
is allowed to do on an ordinary Android APK, and what it deliberately never does. It is
the reference for Phase 3 (`core:glass-layer`, `features:app-glass`,
`integrations:overlay`, the foreground tracker in `integrations:android`).

---

## 1. The honest capability model

Android gives one app no access to another app's view hierarchy, window contents or
input. Luma does not use an accessibility service, screen capture, `MediaProjection` or
any privileged hook to get around that. Everything the Glass Layer offers therefore
falls into exactly three tiers, and the scanner assigns them from **public
`PackageManager` data only**:

| Tier | Assigned when | What Luma actually does |
|---|---|---|
| `NATIVE_INTEGRATION` | the app declares `<meta-data android:name="com.luma.sdk.version" android:value="…"/>` | Nothing from outside. The app embeds `:core:glass` and renders Luma glass *in its own process*; Luma OS only learns that it does (and the SDK version). Luma cannot switch it off from outside, so exclusions are not offered for these apps. |
| `PARTIAL_COMPATIBILITY` | the app has a launcher activity and no SDK metadata | Luma may draw **its own floating controls** — a glass bubble that expands into a small panel of Luma actions — in a window *above* the app. The app's own UI is untouched. This is the only thing "partial compatibility" means. |
| `UNSUPPORTED` | no launcher activity and no SDK metadata | Nothing. There is no surface to attach to. |

The classification is `GlassLayerContract.classify(sdkVersion, isLaunchable)` in
`core:glass-layer`; the Android reader is `AndroidAppCompatibilityScanner`. Neither
parses an APK, loads another app's code or reads anything but manifest metadata and the
launcher-intent resolution list.

---

## 2. The floating controls

### Window

`FloatingControlsWindow` (`integrations/overlay`) adds exactly one window of type
`TYPE_APPLICATION_OVERLAY`:

- `WRAP_CONTENT` — the window is exactly the size of the controls (a 56 dp bubble, or a
  296 dp panel), never a full-screen layer;
- `FLAG_NOT_TOUCH_MODAL` — every touch outside the window goes straight to the app
  below;
- `FLAG_NOT_FOCUSABLE` — the app below keeps keyboard focus and the Back button;
- `PixelFormats.TRANSLUCENT`, `FLAG_LAYOUT_IN_SCREEN`, cutout mode `NEVER`;
- no service, no notification channel, no wakelock. The window lives in Luma's process
  and disappears with it.

The window hosts Compose through a `ComposeView` and supplies the two view-tree owners
Compose requires when there is no Activity (`OverlayViewTreeOwners`: a
`LifecycleOwner` and a `SavedStateRegistryOwner`; the saved-state registry is a real,
empty one — the controls hold no state worth saving). The composition is disposed on
every hide.

### Material

An overlay window cannot sample what is behind it — that is another app's window — so
the controls never use backdrop blur, not even on a device that could. This is enforced
in policy, not by trust: `OverlayMaterialPolicy.tuningFor()` forces `blur = 0` (the
material maths then yields `usesBackdrop = false`, the simulated-depth path) and caps
transparency at `0.30` so the tint stays legible over content Luma cannot see. The
overlay installs `FlatGlassRenderer` explicitly, so it cannot sample a backdrop even in
principle. The per-app preset override (if any) is applied on top; everything else —
intensity, edge highlights, refraction, dynamic colour, dark/light theme — follows the
user's settings as usual. `OverlayMaterialLegibilityTest` pins these claims at the
material maths for every preset × profile at the most hostile dials.

### Controls

The panel offers only actions that really do something, all Luma-owned:

| Control | Effect |
|---|---|
| **Open Luma** | Starts Luma's own launcher activity (`getLaunchIntentForPackage`, `NEW_TASK`). |
| **Prominent here** | Sets / clears a per-app `PROMINENT` preset override for the app in front (`setPerAppPreset`). The bubble's material changes live. |
| **Hide over this app** | Adds the app in front to the excluded set (`setExcludedPackages`); the visibility policy hides the controls immediately and they stay hidden over that app. |
| **Turn floating controls off** | `setFloatingControlsEnabled(false)` — the master switch, same as in settings. |
| **Collapse** (`×`) | Back to the bubble. |

The bubble is draggable anywhere on screen and snaps to the nearer vertical edge when
released; the panel anchors under the bubble (above it when there is no room) and is
kept fully on screen (`OverlayGeometry`, unit-tested in pixels).

The settings screen (Settings → App Glass → *Floating controls*) shows a **preview**
rendered with the same composable, the same overlay material and the same flat renderer
as the real window, with inert actions (`FloatingControlsActions.Preview`).

---

## 3. When the controls are shown

`OverlayVisibilityPolicy.decide()` is the single decision point. Inputs: the user's
settings (`OverlayConfig`, built from `AppGlassSettings`), two freshly read permission
checks, "is a Luma activity started?" (from `Application.ActivityLifecycleCallbacks`,
debounced 400 ms), and the app in front when known. Precedence:

1. floating controls switched off (or the App Glass master switch off) → **never**;
2. "Display over other apps" not granted → **never** — no workaround; the system would
   reject the window anyway, and `show()` re-checks `Settings.canDrawOverlays`;
3. Luma itself is in the foreground → hide (nothing to float over);
4. the app in front is Luma, a launcher or an input method → hide
   (`UnsupportedAppDetector`: the home screen belongs to the launcher, keyboards are
   never covered);
5. the app in front is excluded by the user → hide;
6. otherwise → show.

`OverlayVisibilityPolicy.explain()` turns the decision into the one-sentence status the
settings screen shows, so the UI can never say "shown over excluded apps" when it does
not know the foreground app.

### Knowing the foreground app

There is no listener for "which app is in front" on a normal device. The only documented
way is **Usage Stats**, which requires the user to grant *Usage access* (a special app
access, `PACKAGE_USAGE_STATS`). Without it the foreground is **unknown** — which is not
the same as "nothing excluded": the controls still show, the panel says it does not know
the app, and the two app-specific actions are disabled with that reason.

`AndroidForegroundAppTracker` (`integrations:android`) queries `queryEvents(begin, end)`
— deliberately **not** `queryEventsForSelf`, which returns only Luma's own events — over
a 15 s window and reduces `MOVE_TO_FOREGROUND` / `ACTIVITY_RESUMED` events to the newest
package (`ForegroundEventReducer`, pure). It reads event types and package names only;
no event details, no timestamps are stored, nothing leaves the device.

### Polling budget

`OverlayPollingPolicy` decides how often the question is asked: only while the controls
are **shown**, Usage access is granted, *and* the answer can change something (the user
has exclusions or per-app presets, or the panel is open) — then every 2 s, or 6 s under
battery saver. Otherwise the interval is `0`: the coordinator sleeps on a wake-up
signal and does no periodic work at all. All other inputs (settings, Luma foreground,
permissions) are event-driven; permissions are re-read on every evaluation because the
user can grant them in system Settings without touching Luma's document.

---

## 4. Lifecycle

- `LumaGraph.init` constructs `GlassLayerCoordinator` and calls `start()`. The
  coordinator observes settings for the life of the process; with floating controls
  off (the default) it does nothing but react to settings emissions.
- The window appears only when the decision becomes `Show` — which already requires
  the persisted user switch **and** the system permission — and disappears on the first
  `Hide`. Revoking "Display over other apps" while Luma runs force-stops the process
  (Android behaviour), so there is no stale window.
- There is no `Service`. If the process dies, the window dies with it; the next process
  start re-evaluates from persisted settings.

---

## 5. Settings

Persisted in the v3 settings document (`core:preferences`):

| Field | Default | Meaning |
|---|---|---|
| `appGlass.floatingControlsEnabled` | `false` | Master switch for the floating controls. |
| `appGlass.perAppPresets` | `{}` | `package → GlassPreset` override for the controls while over that app. Stored as `package=PRESET` entries; unparsable entries are dropped on read. |
| `appGlass.excludedPackages` | `{}` | Apps the controls never draw over (Phase 1 field, now enforced by the layer). |

The schema change is additive: a v1/v2 document reads as "floating controls off, no
per-app presets" and is rewritten as v3 on the next write.

---

## 6. Permissions

| Permission | Kind | Needed for | Without it |
|---|---|---|---|
| `SYSTEM_ALERT_WINDOW` ("Display over other apps") | special, Settings screen | the overlay window at all | controls never appear; status says "waiting for the permission" and offers the system screen |
| `PACKAGE_USAGE_STATS` ("Usage access") | special, Settings screen | hiding over excluded apps, per-app presets, the app's name in the panel | foreground unknown; status offers the system screen and says why |

Both are declared in `app/src/main/AndroidManifest.xml` with their rationale. Luma still
declares **no** `BIND_ACCESSIBILITY_SERVICE`, `RECORD_AUDIO`, `INTERNET`, `WAKE_LOCK` or
`FOREGROUND_SERVICE`.

The permission rationale already shown to users is honoured literally: *"Needed only for
Luma's own floating controls. Luma never covers another app's interactive controls and
never captures screen content."*

---

## 7. What is **not** in Phase 3

- Restyling another app's UI. Not possible without the app integrating the SDK; not
  attempted.
- Cross-window blur (blur of *another app's* content). Requires OEM-enabled
  `crossWindowBlurEnabled` and a privileged position; the controls use simulated depth
  regardless of device class.
- Any SystemUI / privileged integration (`integrations:system-ui`, Phase 7) — kept
  strictly separate from the ordinary APK.
- A foreground service to keep the controls alive across process death. Not needed for
  a window that is only useful while the device is in use, and deliberately absent.
- Media / flashlight / assistant actions in the panel. They need their own integrations
  and permissions (later phases); the panel ships nothing that would not work.
