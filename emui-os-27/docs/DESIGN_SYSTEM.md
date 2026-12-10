# Design system

## Direction

A Huawei-native theme with a Liquid Glass *visual vocabulary*: luminous material edges, layered tonal fields, rounded shapes and restrained chroma. This is not a runtime blur claim. Theme assets are static; clarity comes from controlled contrast and negative space rather than pretending a wallpaper can sample live content.

## Tokens

| Token | Light | Dark | Use |
|---|---|---|---|
| Canvas | `#EAF1FA` | `#07101F` | wallpaper, broad surfaces |
| Surface | `#F7FAFF` | `#111D30` | icon plate / card artwork |
| Highlight | `#FFFFFF` | `#DCEBFF` | narrow 1–2 px rim, never full white overlay |
| Accent | `#4E8DDB` | `#75B6FF` | restrained blue edge / primary glyph |
| Text | `#17243A` | `#F5F8FF` | high contrast labels |
| Secondary | `#52647D` | `#AAB9CF` | secondary text only when contrast passes |

Geometry: 24% icon corner radius; 1.5% canvas-width interior safe margin; 1 px highlight at 1×; icon glyph occupies 58–64% of its plate. Use Huawei system typography by default. Avoid bundled fonts so locale coverage, emoji, fallback and accessibility remain firmware-managed.

## Component styling

- **Lock screen:** art-only wallpaper; EMUI owns clock/date, status, notifications, unlock, biometric and charging UI. A quiet center supports variable native clock placement; no clock artwork is baked in.
- **Home/icons:** cohesive abstract glyphs on frosted-tonal plates; app labels and launch behavior remain stock. Use Theme Studio's icon module to map Huawei/system packages and user-selected apps, then verify every mapping on firmware.
- **Dock/folders/widgets:** artwork can provide tonal surfaces only where the launcher/theme engine exposes resources. Do not promise live blur or custom third-party widgets.
- **Notification shade/control panel:** only module assets exposed by EMUI 12 Theme Studio may be replaced. Keep controls recognizable; the theme cannot add iOS-style toggles, change system behavior, or guarantee translucent live backgrounds.
- **System apps:** theme-supported skins/resources only; never replace APKs or claim every app view is themed.

## Modes

Dark and light wallpapers are separate exports. Do not assume one HWT automatically switches all module assets with Android dark mode; Theme Studio / firmware behavior must be tested. If it cannot switch modes natively, publish separate named themes rather than hidden runtime logic.
