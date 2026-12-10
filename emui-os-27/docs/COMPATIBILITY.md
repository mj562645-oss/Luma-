# Huawei P30 / EMUI 12 compatibility report

**Status: source-kit only; device verification pending.** No P30 or Theme Studio export is available in this workspace. Firmware builds vary by region/carrier; model name alone is not a compatibility test.

| Surface | Theme-engine feasibility | Honest behavior / constraint |
|---|---|---|
| Regular lock | Supported wallpaper customization | Native clock, date, notifications, unlock flow, biometrics and charging remain firmware-owned. Static wallpaper only; no oversized adaptive clock is promised. |
| Dynamic lock | Theme Studio supports dynamic lock themes | Optional future Theme Studio project; animation and unlock interactions require its script/runtime and direct device tests. Not part of this static kit. |
| Home wallpaper | Theme resource | Static image; no live parallax/depth or wallpaper-aware blur guaranteed. |
| App icons | Supported icon theme module | Replaces only mapped icons; unsupported/unmapped apps retain their original icons. App-specific icon mappings need Theme Studio and device checks. |
| Settings/Phone/Contacts/Messages/Gallery/Music/Calendar/Clock/Calculator/Files | Large-theme modules may expose resources | Coverage differs by app/module/firmware. Only Theme Studio-exposed assets can be changed. Never replace protected system APKs. |
| Notifications / quick settings | Large theme documentation includes messaging/control panel/phone settings/calling modules | Skin assets only where exposed. Behavior, text, notification privacy, toggles, order, and system interactions remain EMUI-owned. Live frosted blur/transparency is not assured. |
| Third-party apps | Not themeable by generic HWT | WhatsApp, Telegram, Spotify, Chrome, YouTube and Google app screens retain their own UI. Only launcher icon and possibly app-provided widgets can be styled. No overlays, injection or patching. |
| Fingerprint / status bar / SystemUI | Protected firmware surfaces | Do not claim redesign. EMUI provides its own biometric/status treatment. No root or privileged signing assumed. |

## Asset constraints

Huawei's EMUI 12 guide describes large, small, lock-screen and icon themes. For regular lock screens it documents `unlock/theme.xml` using the slide style and `wallpaper/unlock_wallpaper_0.jpg`; wallpapers are 1080 × 2160 JPG and at most 1 MB, are magnified by 10%, and regular-lockscreen content otherwise uses the default effect. The guide says large-theme packaging omits some top-level modules (`preview`, `unlock`, `wallpaper`, `description.xml`) while other module folders are packaged separately. Exact Theme Studio output is authoritative; this repository's skeleton is not a substitute.

## Third-party strategy

Permitted: create an original matching launcher icon; use that app's own supported theme settings; use widgets published by the app. Not permitted/attempted: modifying APKs, hooking private APIs, changing auth/encryption/storage, or overlaying controls on other apps. Styling arbitrary app navigation/toolbars requires the app publisher to implement it.
