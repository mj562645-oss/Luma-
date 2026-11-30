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
        │  glass-capabilities · device · permissions     │  capability + policy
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
   persistence models (`core:preferences`) and the IPC contract (`assistant:contract`)
   avoid Compose types, so they are unit-testable on the JVM with no Android runtime.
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
dials) and `GlassTokens` (their legal bounds). `RenderingProfileRecommender` is the
policy that picks a default and explains it.

### `core:glass`
The Glass Engine: `GlassMaterial`, `GlassMaterialMath`, `GlassScene`, `GlassSurface`, the
`GlassRenderer` contract, `FlatGlassRenderer` (always-available fallback) and the
component library. See [`GLASS_ENGINE.md`](GLASS_ENGINE.md).

### `core:glass-renderer`
`RenderEffectGlassRenderer` — the Android 12+ backdrop-blur implementation, plus
`rememberLumaGlassRenderer(capabilities)` which chooses a renderer without ever
constructing the expensive path on a device that cannot use it.

### `core:database`
One Room database, 13 entities, three DAO groups (`CustomizationDao`, `HomeDao`,
`SystemDao`), a `MigrationPlanner` that validates the migration chain at test time, and
`LumaDatabaseProvider` as the single connection owner. Schemas are exported to
`core/database/schemas/` so future migrations are written against the real history.
Destructive migration is deliberately **not** enabled.

### `core:preferences`
`LumaSettings` is one aggregate document. `LumaSettingsMapper` is the only code that knows
the DataStore keys, and it degrades instead of throwing: unknown enum names fall back to
defaults, glass dials are clamped, and a future schema version is not misread as current.

### `core:permissions`
`PermissionId` enumerates every permission Luma may ask for, each with its grant mechanism
(`RUNTIME` dialog vs `SPECIAL_SETTINGS` screen), title and rationale. `PermissionStatus`
distinguishes `DENIED` from `UNAVAILABLE` — the latter means the UI must not offer a
control that cannot work. There is no accessibility entry, by design.

### `core:security`
`AndroidKeystoreSecretStore` (AES-256-GCM, key never leaves the Keystore) and
`PackageSignatureVerifier`, which underpins the assistant trust model.

### `core:actions`
`LumaAction` is a sealed interface — the allowlist. `ActionPolicy` assigns a sensitivity
to every action and refuses sensitive ones without an explicit confirmation, so the rule
is enforced in one place for every entry point (UI, assistant, future widgets).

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

---

## 4. Data flow for a settings change

```
GlassSlider (features:home)
   → onTuningChange(GlassTuning)                 [UI event]
   → LumaSettingsRepository.setTuning(tuning)    [core:preferences]
   → DataStore edit { }                          [persisted locally]
   → settings Flow emits
   → LumaRoot recomposes
   → effectiveTuning(settings)
   → GlassScene(tuning = …) resolves a new GlassMaterial
   → every GlassSurface in the subtree re-renders on the new material
```

No event bus, no global mutable state, no polling. The profile override travels the same
path and is clamped by `GlassCapabilities.clamp` before it reaches a renderer, so a stale
preference can never ask a device for blur it cannot do.

---

## 5. Testing strategy

| Layer | Test type | Example |
|---|---|---|
| Policy and maths (`core:glass-capabilities`, `core:glass`, `core:device`) | JVM unit | profile recommendation, material maths, device class |
| Persistence mapping (`core:preferences`, `core:database`) | JVM unit | settings round trip, migration chain |
| Contracts (`core:actions`, `assistant:contract`) | JVM unit | allowlist, confirmation, validation |
| Rendering (`core:glass`) | Instrumented | a glass scene lays out and a button is clickable |

Pure logic is kept out of Compose/Android types precisely so the interesting rules are
tested without Robolectric. Compose rendering is verified on a device, because that is
the only place it can be.

---

## 6. Performance rules the architecture enforces

- **Nothing renders while idle.** The backdrop is procedural and static; there is no
  animation loop and no `withFrameNanos` anywhere in the codebase.
- **The expensive path is opt-in by capability.** `RenderEffectGlassRenderer` is only
  constructed when `supportsBackdropBlur` is true, and it delegates to
  `FlatGlassRenderer` per-surface when the material resolves to no blur.
- **Cost is capped by profile.** `GlassProfileSpec.maxLiveSurfaces` is the documented
  budget for how many glass surfaces a layout should show at once.
- **Battery saver and low RAM de-rate immediately** — both force LITE.
- **No wakelocks, no foreground services, no network.**
