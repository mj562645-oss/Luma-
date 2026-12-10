# Resource inventory and Theme Studio handoff

| Asset | Source | Intended module | State |
|---|---|---|---|
| `wallpaper/light-lock.svg`, `wallpaper/dark-lock.svg` | Original vector master | Lock + home wallpaper | Source; raster exports below |
| `wallpaper/unlock_wallpaper_0_light.jpg`, `_dark.jpg` | Derived 1080×2160 JPEG | Regular lock | Ready for Theme Studio import; under Huawei 1 MB limit |
| `icons/*.svg` | Original generic symbols | Icon module | Source glyphs; map and export via Theme Studio |
| `package-template/unlock/theme.xml` | Huawei documented regular lock style | Regular lock | Reference fragment only |
| Preview, description metadata, module skins, icon package mapping | Theme Studio-generated | Theme package | Pending Theme Studio |

The package must use an English-only package name. Do not hand-zip this directory and call it `.hwt`: Huawei package metadata, compiled resources (including compiled 9-patch where applicable), module layout and export format are tool/version specific. Keep the original editable SVG sources; export PNG/JPG at Theme Studio's actual required sizes and color mode. Wallpaper JPEGs are already exported and size-checked by `check_assets.py`.
