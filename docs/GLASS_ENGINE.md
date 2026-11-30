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
| Re-draw the scene's backdrop inside the surface, offset to align, then blur it | **Chosen** — real blur, correct alignment, public APIs only |
| Blur a pre-captured bitmap of the backdrop | Correct but needs a capture step; planned Phase 2 optimisation |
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

`GlassScene` does three things:

1. measures itself and publishes `GlassSceneMetrics` (size + `positionInRoot()`);
2. provides the backdrop painter through `LocalGlassBackdrop`;
3. resolves **one** `GlassMaterial` from capabilities + dials and provides it through
   `LocalGlassMaterial`, so every surface in the subtree shares an immutable material
   instead of resolving its own.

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

`GlassMaterialMath` contains no Compose types, so every rule below is a unit test rather
than a device experiment:

- **Blur is only attempted when the platform can blur and the user asked for some.**
  `supportsBackdropBlur && maxBlurRadiusPx > 0`, and a zero blur dial yields
  `usesBackdrop == false`.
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

## 6. What is not implemented (honestly)

- **No backdrop bitmap cache.** Every glass surface re-draws the backdrop painter. With
  the procedural `AuroraBackdrop` that is a handful of gradient draws; with a real
  wallpaper bitmap it is one extra bitmap draw per surface. Caching it into a
  `GraphicsLayer` is the first Phase 2 optimisation. Until then the cost is bounded by
  `maxLiveSurfaces` and by the LITE profile.
- **No cross-window blur.** `WindowManager.isCrossWindowBlurEnabled()` is *detected* and
  reported, but blurring another app's window requires that OEM opt-in plus, in practice,
  a privileged integration. Luma reports it as "not enabled" rather than pretending.
- **No app-internal restyling.** Luma cannot reach into another app's view hierarchy. The
  App Glass compatibility layer offers Luma's *own* floating controls and styles apps that
  integrate the Luma SDK; the Settings screen says exactly that.
- **No animation of the material.** Dials update the material immediately; animating
  between materials is a Phase 2 refinement and will be gated on the same capability
  checks as everything else.

---

## 7. Cost model

| Profile | Extra draws per visible surface | Idle cost |
|---|---|---|
| ULTRA | 2 backdrop + tint + chrome | zero — nothing invalidates |
| BALANCED | 1 backdrop + tint + chrome | zero |
| LITE | tint + chrome | zero |

There is no per-frame work anywhere in the engine. Nothing animates while the user is not
touching the screen, so a glass UI costs nothing while idle regardless of profile.
