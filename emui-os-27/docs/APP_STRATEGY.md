# Application-specific styling strategy

| App family | Safe, supported scope | Out of scope |
|---|---|---|
| WhatsApp / Telegram | Original launcher icon; app's own theme settings; official widgets if offered | HWT changing chats, navigation, encryption, auth or data |
| Spotify / YouTube / Chrome / Google apps | Launcher icon; app-provided theme setting; official widgets | Injected glass bars, patched APK, private API overlays |
| Huawei Gallery / Music | Theme Studio resource skins only when the matching EMUI module exports them | Assume all screens / media controls / playback surfaces are skinnable |
| Settings / Phone / Contacts / Messages / Calendar / Clock / Calculator / Files | Theme Studio module assets, if included in target firmware/theme project | Replacing system packages, changing permissions or service behavior |

Keep icons recognizable by silhouette and accessible labels. App icons must not imply publisher endorsement. Theme Studio package IDs/mappings must be derived from its templates and tested on the target firmware; this source kit intentionally includes generic glyphs rather than copied brand logos.
