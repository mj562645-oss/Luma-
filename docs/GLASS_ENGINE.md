# The Luma Glass Engine

How Liquid Glass is actually rendered in Luma OS — including the parts that are
deliberately *not* done, and why.

---

## 1. The problem

Android gives a composable no access to pixels drawn by its siblings. A `GlassSurface`
cannot "blur what is behind it" the way a CSS `backdrop-filter` can, because there is no
compositor-level backdrop sampling API exposed to a normal app.

Three honest options exist:

| Approach | Verdict |
|---|---|
| Record the scene's backdrop once into a `GraphicsLayer`; each surface draws that layer, offset to align, then blurs it | **Chosen** — real blur, correct alignment, public APIs only; backdrop rasterised once per scene (Phase 2) |
| Re-draw the backdrop painter inside every surface (Phase 1 approach) | Worked, but cost grew with (surfaces × wallpaper complexity); superseded by the layer cache |
| Fake it with a translucent gradient and claim it is blur | Rejected — that is a lie the user can see |

---

## 2. The scene

```kotlin
GlassScene(
    capabilities = capabilities,
    profile = profile,
    tuning = tuning,
    backdrop = { AuroraBackdrop(it) },
) {
    GlassCard { … }        // samples the scene backdrop
    GlassButton { … }      // samples the scene backdrop
}
```

`GlassScene` does five things:

1. measures itself and publishes `GlassSceneMetrics` (size + `positionInRoot()`);
2. draws the backdrop painter — and, in the same draw, **records** it into one
   `GraphicsLayer` published through `LocalGlassBackdropLayer`. The recorder sits in
   its own `graphicsLayer()`, so content invalidating elsewhere in the scene (a slider
   moving) never re-records it; only a change to the backdrop itself does;
3. resolves **one** `GlassMaterial` from capabilities + dials (+ the material preset,
   applied by the caller) and provides it through `LocalGlassMaterial`, so every surface
   in the subtree shares an immutable material instead of resolving its own;
4. **animates** that material when it changes (`animateGlassMaterialAsState`): tint,
   blur radius, saturation, highlight, border, refraction, shadow and elevation glide on
   one Luma curve, and the discrete flags (`usesBackdrop`, layer count) are re-derived
   from the *animated* values — a material sliding to zero blur hands over to simulated
   depth exactly when the radius reaches zero;
5. resolves the **motion profile** (system animation scale × low-RAM × battery saver) and
   provides it through `LocalMotionProfile`, which every animated component reads.

---

## 3. Material resolution

```
GlassTuning (six dials, 0..1)      GlassCapabilities (device facts)
        │                                   │
        └──────────────┬────────────────────┘
                       ▼
        GlassProfileSpec.forProfile(profile)   ← the numeric envelope
                       ▼
            GlassMaterialMath.resolve()        ← pure, unit-tested
                       ▼
              GlassMaterialParams
   tintAlpha · blurRadiusPx · saturation · highlightAlpha
   borderAlpha · refraction · shadowOpacity · backdropLayers
   usesBackdrop · usesSimulatedDepth
                       ▼
              GlassMaterial  (+ colours, Compose-only)
```

`GlassMaterialParams.derive()` is the single place the *discrete* decisions
(`usesBackdrop`, `usesSimulatedDepth`, backdrop layer count) are taken from the
continuous values. Both `resolve()` and the material animator go through it, so the
hand-over between real blur and simulated depth cannot drift between the two.

`GlassMaterialMath` contains no Compose types, so every rule below is a unit test rather
than a device experiment:

- **Blur is only attempted when the platform can blur and the user asked for some.**
  `supportsBackdropBlur && maxBlurRadiusPx > 0`, and a zero blur dial yields
  `usesBackdrop == false`. The effective request (`blur × (0.45 + 0.55·intensity)`) maps
  onto the profile's `[minBlurRadiusPx, maxBlurRadiusPx]` range for any value above zero;
  exactly zero maps to radius 0, never to the profile's minimum.
- **Tint alpha is clamped into a legibility band** (`GlassTokens.MinTintAlpha …
  MaxTintAlpha`) across the *entire* dial space — glass can never become fully opaque or
  fully unreadable, whatever the user does.
- **Transparency lowers opacity, intensity raises it**, and the two compose
  multiplicatively.
- **Edge highlights at zero remove both the specular highlight and the hairline border**
  rather than leaving a faint remnant.
- **Refraction exists only for profiles that support it** (`LITE.supportsRefraction ==
  false`), so the dial is inert rather than misleading there.
- **Shadows are zeroed when `supportsShadows` is false** — no `0.dp` shadow hack.

### Material presets (Phase 2)

`GlassPreset` — `CLEAR`, `FROSTED`, `REGULAR`, `TINTED`, `PROMINENT` — is a set of
*role-based offsets* on the six dials, not absolute values. `preset.apply(tuning)` adds
the offset to each dial and clamps it back into `GlassTokens`, and that is what the
scene receives (`AppGlassSettings.effectiveTuning()`):

| Preset | intensity | blur | transparency | refraction | edge | dynamic tint | Intent |
|---|---|---|---|---|---|---|---|
| CLEAR | −0.18 | +0.12 | +0.30 | +0.15 | +0.10 | −0.10 | lightest glass Luma draws |
| FROSTED | +0.10 | +0.28 | −0.08 | −0.05 | +0.15 | 0 | thick material for busy wallpapers |
| REGULAR | 0 | 0 | 0 | 0 | 0 | 0 | the dials exactly as set |
| TINTED | +0.06 | 0 | −0.05 | 0 | +0.05 | +0.30 | more wallpaper colour in the surface |
| PROMINENT | +0.22 | −0.10 | −0.30 | −0.10 | +0.08 | 0 | most opaque; legible over anything |

Because presets are offsets, the settings screen stays truthful: the sliders show the
user's dials, the preset is a separate choice, and every preset still lands inside the
legibility band (`GlassPresetMaterialTest` pins this for all three profiles). When App
Glass is switched off, the preset is *not* applied — `DISABLED` is returned untouched, so
no offset can partially re-enable glass.

---

## 4. The three profiles

| | ULTRA | BALANCED | LITE |
|---|---|---|---|
| Blur radius | 12–64 px | 8–40 px | none |
| Saturation | 1.28× | 1.14× | 1.0× |
| Backdrop passes | 2 (refraction pass) | 1 | 0 |
| Depth | real | real | simulated gradients |
| Max live surfaces | 12 | 16 | 24 |
| Requires | API 31+, HW accel, HIGH device class, cross-window blur | API 31+, HW accel | anything |

**Recommendation is a capability decision, not a preference.**
`RenderingProfileRecommender.recommend()` returns the highest profile the device honestly
supports, and de-rates to LITE when battery saver is on or the device reports low RAM. A
user may pin a profile, but `GlassCapabilities.clamp()` silently caps it at
`maxSupportedProfile` — and the UI shows the disabled option with a reason instead of
hiding it.

---

## 5. Rendering

### `RenderEffectGlassRenderer` (API 31+, BALANCED and ULTRA)

```
┌─ outer Box ──────────────────────────────────── ┐
│ shadow(elevation, shape, clip = false)          │
│ clip(shape)                                     │
│  ├─ backdrop layer 1: scene-sized, offset,      │
│  │   blur(r, Unbounded), saturation(s)          │
│  ├─ backdrop layer 2 (ULTRA only): 1.6× blur,  │
│  │   scaled 1.035× from the top-left, α 0.55    │
│  ├─ tint layer  (matchParentSize)               │
│  ├─ chrome layer (matchParentSize):             │
│  │     specular highlight, hairline border      │
│  └─ content                                     │
└─────────────────────────────────────────────────┘
```

**Alignment.** The backdrop layer is measured at *scene* size and placed at
`(sceneOrigin − surfaceOrigin)`, so it lands exactly on top of the real backdrop. The
parent clip cuts it to the surface shape. This is what makes the blur read as refraction
rather than as a frosted sticker.

**Backdrop cache.** What each surface draws is not the painter but the scene's recorded
`GraphicsLayer` (`drawLayer`), so the backdrop is rasterised **once per scene**, not
once per surface per draw. The painter is only re-recorded when the backdrop itself
changes — size, theme, wallpaper — never when a sibling surface redraws. Per surface the
remaining cost is one layer draw plus the blur passes, independent of how complex the
wallpaper is. The `hasContent` guard (`layer.size > 0`) is read at draw time because the
first surface may draw in the same frame the backdrop is first recorded.

**Layout safety.** The backdrop node reports a `0 × 0` measured size through
`Modifier.layout { … }`, so it can never stretch the surface it decorates — only
`content` decides how big a `GlassSurface` is. The surface Box uses
`propagateMinConstraints = true` so `Modifier.fillMaxWidth()` centres a button label the
same way a Material button does.

**Refraction.** The second pass magnifies the backdrop away from the top-left corner and
composites it at 55% alpha. The sampled region shifts, which is what a convex glass edge
does to what is behind it. It is a *simulation*, labelled as one in the UI.

### `FlatGlassRenderer` (LITE, API < 31, and the universal fallback)

Translucent gradient tint, a gradient that fakes internal depth, the same specular
highlight and hairline border, and a soft shadow when the device can render one. No
backdrop sampling, no extra draws. This is the default `LocalGlassRenderer`, so a
`GlassSurface` is never broken just because a scene forgot to install a renderer.

### Shared chrome

`Modifier.glassSurfaceChrome()` draws the specular top highlight, the hairline border and
(optionally) the simulated-depth shade. It is built with `drawWithCache`, so the gradient
brushes are created once per size change rather than per frame, and both renderers use it
— which is why LITE glass and ULTRA glass look like the same design language.

---

## 6. What is not implemented, or approximate (honestly)

- **No cross-window blur.** `WindowManager.isCrossWindowBlurEnabled()` is *detected* and
  reported, but blurring another app's window requires that OEM opt-in plus, in practice,
  a privileged integration. Luma reports it as "not enabled" rather than pretending.
- **No app-internal restyling.** Luma cannot reach into another app's view hierarchy. The
  App Glass compatibility layer offers Luma's *own* floating controls and styles apps that
  integrate the Luma SDK; the Settings screen says exactly that.
- **Dialog and sheet backdrop sampling is an approximation outside Luma's own shell.**
  `GlassDialog` / `GlassBottomSheet` run in a separate window and re-record the same
  backdrop painter into a fresh layer at *that window's* size and origin (nothing is
  painted — the window stays transparent). This is pixel-identical to the activity's
  backdrop only while the activity is edge-to-edge with a full-size window and the
  painter is deterministic for a given size. Both hold for Luma's shell and
  `AuroraBackdrop`; a letterboxed host or an animated wallpaper would make the blur
  slightly misaligned, not wrong by a crash. See `GlassWindowBackdrop`.
- **Exit transitions are time-boxed, not observed.** The overlay window stays composed
  for exactly the exit duration (`motion.duration(DurationMedium)`) after `visible`
  flips to false. Compose's own system-scale multiplier can shorten the real exit below
  that, leaving a few idle frames; with animations disabled the window closes at once.
- **Motion profile is read once per composition.** `rememberMotionProfile` reads
  `ANIMATOR_DURATION_SCALE` when the scene is created. If the user changes that setting
  while Luma is in the foreground, Compose's built-in `MotionDurationScale` still applies
  to every `AnimationSpec` immediately; only Luma's *own* reductions (low RAM, battery
  saver) and the "Motion" read-out on the playground lag until the next composition.
  A stale read can never re-enable an animation the OS disabled.
- **Refraction is a simulation** (a magnified second backdrop pass on ULTRA), labelled as
  such in the UI. There is no real normal-map displacement.

---

## 7. Cost model

| Profile | Extra draws per visible surface | Idle cost |
|---|---|---|
| ULTRA | 2 × (`drawLayer` + blur pass) + tint + chrome | zero — nothing invalidates |
| BALANCED | 1 × (`drawLayer` + blur pass) + tint + chrome | zero |
| LITE | tint + chrome | zero |

The backdrop itself is one recording per scene, re-done only when it changes.

There is no per-frame work anywhere in the engine at idle. The only sustained per-frame
cost is a material animation in flight (a dial being dragged, a preset or profile being
switched), and that exists only while a target value is changing — it is shortened by
the active motion profile and skipped entirely when animations are disabled system-wide,
in which case every material spec is `snap()`.

---

## 8. Motion

Luma has one motion policy and every animated component reads it from
`LocalMotionProfile`, provided by `GlassScene`:

```
Settings.Global.ANIMATOR_DURATION_SCALE ≤ 0   → MotionProfile.Disabled   (everything snaps)
else device is low-RAM or in battery saver   → MotionProfile.Reduced    (0.6× durations)
else                                         → MotionProfile.Full       (1× durations)
```

`MotionProfile.spec(baseMillis)` is the only way components build an `AnimationSpec`:
`tween(duration × scale, LumaMotion.Standard)` or `snap()` when disabled. Press
feedback, the navigation lens, the segmented-control fill, the switch thumb, dialog and
sheet enter/exit, notification enter/exit and the material transition itself all go
through it, so "how long does a press take?" has a single answer and a user who removed
animations gets none — not 0ms tweens, actual `snap()`s.

Compose already scales every `AnimationSpec` by the system animator duration scale; the
profile sits on top of that to add the two reductions Compose does not know about
(low RAM, battery saver) and to expose `isAnimationEnabled` for work Compose's scaling
cannot reach (whether to keep an overlay window composed for an exit at all). Nothing in
Luma runs a custom frame loop; there is no `withFrameNanos` anywhere outside the
`delay` that keeps a closing overlay window alive for its exit.
