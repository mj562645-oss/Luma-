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

Phase 1 (Foundation) is implemented. Later phases are **scaffolded, not faked**: the
Gradle wiring, namespace and self-describing module descriptor exist, and nothing
pretends to work.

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
| Glass component library (card, button, bars, slider, switch, search, …) | ✅ Implemented |
| Demonstration screens (onboarding, Glass Playground, App Glass, About) | ✅ Implemented |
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
4. **Persists settings.** Every dial writes to DataStore; the profile override is clamped
   against real capabilities before it reaches a renderer.
5. **Talks to Luma Assistant.** `AssistantConnection` binds explicitly, queries
   capabilities, and reports "not installed" / "connected" / "version mismatch" honestly
   on the About screen.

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
│   ├── design/             # Shape / motion / spacing / palette tokens, backdrop
│   ├── glass-capabilities/ # Compose-free glass contracts: profiles, specs, tuning
│   ├── glass/              # Glass Engine: material model, GlassScene, GlassSurface, components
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
