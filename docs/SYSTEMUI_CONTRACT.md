# SystemUI integration — what it would take, and why it is not here

Luma OS is an ordinary APK. Everything it ships — launcher, glass components, Control
Center, notifications, keyboard, widgets, ambient clock, scheduled profile, assistant —
uses only public Android APIs and permissions a user can grant. This document records the
one integration that does **not** fit that rule, so it is never implied anywhere in the
product.

## What "SystemUI integration" means here

Changing surfaces that are drawn by `com.android.systemui`:

| Surface | What a privileged build could do | Public API today |
| --- | --- | --- |
| Notification shade background | Replace the scrim behind the shade with Luma's glass material | None. The shade is SystemUI's own view. |
| Status bar scrim | Match the status bar gradient/scrim to the app behind it | None. Apps can style their *own* window's bars (`WindowInsetsController` appearance flags, edge-to-edge) — which Luma does — but not the system's. |
| Navigation bar scrim | Same, for the navigation bar | Same. |
| Recents backdrop | Blur behind the overview cards | None. |

Luma already does everything the public APIs allow: edge-to-edge windows, transparent
system bars with light/dark appearance, and glass panels that blur **Luma's own**
backdrop. It never blurs *another app's* window — see `docs/GLASS_LAYER.md`.

## Why the ordinary APK cannot do it

There is no permission a user can grant that lets an app draw inside SystemUI. The two
ways it is done on real devices are:

1. **Platform signature.** An APK signed with the ROM's platform key can hold
   `INTERNAL_SYSTEM_WINDOW` and related signature permissions. Only the ROM author has
   that key. Luma does not ask anyone for it and does not ship a build that pretends to.
2. **Privileged-app whitelist.** ROMs such as LineageOS allow apps in `priv-app` (or
   signed with a recognised key) to hold `privileged` permissions. Again, only the ROM
   author can place an app there. Some "systemless" roots (Magisk modules) go further;
   Luma does not require or assume root.

Either path changes the trust model of the product: a privileged Luma could affect every
app on the device, so it must be a *separate* build with its own review — never the APK a
user installs from a store.

## The boundary in code

`integrations:system-ui` contains exactly one contract:

- `SystemUiHooks` — `available`, `capabilities`, `requestMaterialRefresh()`.
- `SystemUiCapability` — the four surfaces above, so docs and code cannot drift.
- `UnavailableSystemUiHooks` — the only implementation: `available = false`, no
  capabilities, every call a no-op. Unit-tested to stay that way.
- `SystemUiIntegration.USER_FACING_STATUS` — the one sentence any UI shows if it ever
  needs to mention the topic.

**The `:app` module does not depend on `:integrations:system-ui`.** The module compiles
(and tests) on its own, but no class in it is reachable from the shipped APK. This is the
"isolation from the ordinary APK" rule from the architecture, enforced by the dependency
graph rather than by good intentions.

## What a privileged variant would have to look like

If a ROM maintainer ever wants Luma's material in their SystemUI, the shape is already
decided by this codebase:

1. A **separate build** (`:systemui-bridge`, not `:app`) that depends on
   `:integrations:system-ui` and implements `SystemUiHooks` for real, inside SystemUI's
   process or a privileged companion.
2. A **versioned IPC contract** for the material handshake, modelled on
   `assistant:contract`: typed, allowlisted, validated, signature-checked on every message.
   The ordinary Luma OS APK would talk to it only through that contract and would show
   SystemUI capabilities as unavailable whenever the peer is missing — the same way the
   assistant's capabilities are shown.
3. **No new assumption in the ordinary APK.** Nothing in `:app` may call SystemUI hooks
   directly; the ordinary build keeps `UnavailableSystemUiHooks` semantics even if the
   bridge is installed.

Until all three exist, the status table in the README says "Not available", and that is
the truth.
