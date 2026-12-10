# Test and release checklist

## Build / package
- [ ] Create project in Huawei Theme Studio, target EMUI 12, export from Theme Studio (do not rename a zip to `.hwt`).
- [ ] Confirm project/package identifier and description/preview metadata generated successfully.
- [ ] Verify each wallpaper is 1080×2160 JPEG and below 1,000,000 bytes; verify crop after EMUI's documented 10% magnification.
- [ ] Verify module assets and all icon mappings using Theme Studio's target templates; no uncompiled 9-patch assets.

## On Huawei P30
- [ ] Record exact model, region, EMUI version/build, Themes app version, Theme Studio version and export date.
- [ ] Import using supported Huawei Themes workflow; apply, reboot, switch themes, then revert to stock.
- [ ] Test lock screen in bright/dark wallpaper locations, 12/24h clock, long date/locales, notification privacy, incoming call, charging, fingerprint and face-unlock states. Confirm every dynamic/system-owned control remains native and legible.
- [ ] Test launcher grid, dock, folders, icon labels, missing/unmapped apps, dark/light variants, rotation and accessibility font scaling.
- [ ] Test notification shade, quick settings, Settings, phone, contacts, messages and each included system app for contrast, clipping, broken icons and interaction regressions.
- [ ] Check battery/idle behavior; a static theme must add no service, polling, animation loop or runtime blur.
- [ ] Confirm app updates, login/authentication, notification actions, privacy and biometric behavior are unchanged.

## Release gate
A release can be called **P30 / EMUI 12 compatible** only after a successful Huawei Theme Studio export and the checks above on the target P30 firmware. Attach screenshots and export metadata; document any omitted module. Until then status remains **unverified source kit**.
