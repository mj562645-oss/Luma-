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
| Modules | 33 |

---

## Status: what is actually built

Phases 1 (Foundation) and 2 (Visual System) are implemented. Later phases are
**scaffolded, not faked**: the Gradle wiring, namespace and self-describing module
descriptor exist, and nothing pretends to work.

| Deliverable | State |
|---|---|
| Project + module architecture (33 modules) | ✅ Implemented |
| Gradle configuration, version catalog, wrapper | ✅ Implemented |
| Application + feature manifests | ✅ Implemented |
| Room database (13 entities, 4 DAO groups, migration planner) | ✅ Implemented |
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
| Demonstration screens (onboarding, Glass Playground, App Glass, About) — every control wired | ✅ Implemented |
| Unit tests (pure decision logic) | ✅ Implemented |
| Instrumentation test (on-device glass rendering) | ✅ Written — needs an emulator |
| GitHub Actions CI | ✅ Implemented |
| Luma Assistant IPC contract + separate APK | ✅ Contract implemented, service skeletoned |
| Launcher, Control Center, Notifications, Keyboard, Widgets, Gestures, Ambient | ⬜ Scaffolded (Phase 4–5) |
| Luma Glass Layer (App Glass compatibility + overlays) | ⬜ Scaffolded (Phase 3) — scanner + settings UI exist |
| Privileged SystemUI integration | ⬜ Scaffolded (Phase 7) |

Read [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for the layering rules and
[`docs/GLASS_ENGINE.md`](docs/GLASS_ENGINE.md) for how the material actually renders.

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

---

## Repository layout

```
LumaOS/
├── app/                    # Luma OS shell: composition root, navigation, assistant client
├── core/
│   ├── common/             # Result types, dispatchers, time, logging, module descriptors
│   ├── database/           # Room: 13 entities, DAOs, migrations, provider
│   ├── preferences/        # DataStore settings document + mapping
│   ├── security/           # Android Keystore secret store, signature verification
│   ├── device/             # Capability detection, power restrictions
│   ├── permissions/        # Permission catalog, statuses, checker
│   ├── design/             # Shape / spacing / palette tokens, backdrop, motion policy (MotionProfile)
│   ├── glass-capabilities/ # Compose-free glass contracts: profiles, specs, tuning, presets
│   ├── glass/              # Glass Engine: material model + animation, GlassScene, GlassSurface, all glass components
│   ├── glass-renderer/     # RenderEffect backdrop-blur renderer
│   ├── theme/              # Material 3 theme
│   └── actions/            # Allowlisted action model + confirmation policy
├── features/               # onboarding, home, customization (implemented) + 8 scaffolded
├── integrations/           # android (implemented) + 6 scaffolded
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
- **No screen capture or input interception** of other apps. The App Glass compatibility
  layer can only draw Luma's own floating controls and style apps that integrate the SDK.
- **No idle background work.** Nothing animates or re-renders while the user is not
  interacting; the backdrop is procedural and static.
- **No network access** in Phase 1. `app` and `LumaAssistant` declare no `INTERNET`
  permission.

---

## License

Proprietary — all rights reserved.
