# EMUI OS 27 — Liquid Glass Edition (Huawei P30 / EMUI 12)

A stock-safe **Theme Studio source kit and visual specification**, not a finished or verified `.hwt` binary. The supplied wallpapers and generic icon artwork are original project assets. Huawei's proprietary theme exporter and on-device verification are required before an installable theme can be claimed.

## What this kit delivers now

- A design system, resource map, honest capability matrix, app-by-app customization plan and test checklist in [`docs/`](docs/).
- Two original 1080 × 2160 lock-screen/home-wallpaper sources and JPEG exports. The lock artwork stays abstract and keeps its central safe area quiet for EMUI's native clock and fingerprint UI.
- 12 original generic launcher glyph assets in SVG; no third-party logos are copied and no app internals are altered.
- A minimal regular-lock-screen Theme Studio handoff skeleton under `package-template/`.

## Not included / not claimed

- No generated `.hwt` is installable yet. A package built by Huawei Theme Studio, with a valid Huawei description/metadata and all version-specific module resources, is required.
- No system clock, status bar, notification shade, quick settings, fingerprint animation, arbitrary app interface or protected system app is replaced. EMUI's theme engine only exposes its documented modules; static lock wallpaper is the safe baseline.
- No root, bootloader unlock, accessibility overlay, background blur service or app modification is used.

## Handoff

1. Open Theme Studio and create a **large theme** targeting EMUI 12.0 (or a lock-screen theme for an isolated lock-screen test).
2. Import the artwork from this kit into the corresponding Theme Studio modules; use the generated project/template files only as references, not as a signed package.
3. Export `.hwt` from Theme Studio. Install via Huawei Themes on a Huawei device running the matching EMUI generation, following Huawei's supported import route.
4. Apply first on a non-primary test profile/device if available. Run [`docs/TESTING.md`](docs/TESTING.md), record the exact P30 model/firmware/build, and only then publish a compatibility claim.

The official EMUI 12 guide documents large themes, lock-screen themes, icon themes and lock-screen variants; its regular lock is wallpaper-led, with default system content. It specifies 1080 × 2160 JPG lock wallpapers and a 1 MB limit, and notes that wallpaper is magnified by 10%. See [Huawei's EMUI 12 theme specification](https://developer.huawei.com/consumer/en/doc/content/themes-specification-0000001160896163) and [Theme Studio tools](https://developer.huawei.com/consumer/en/doc/content/themes-design-tools-0000001054531194).
