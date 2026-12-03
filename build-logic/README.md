# build-logic

Luma OS uses **explicit, per-module Gradle build files** driven by a single version
catalog (`gradle/libs.versions.toml`) instead of precompiled convention plugins.

## Why not convention plugins yet

Convention plugins (`includeBuild("build-logic")` with `luma.android.library.gradle.kts`
and friends) are the right destination once the module configuration has *stabilised*.
Introducing them during Phase 1 would have meant:

- writing Gradle API code against AGP internals that no one has compiled yet;
- a second place for the compileSdk/minSdk/JVM-17 contract to live, where it can drift;
- harder-to-review diffs when a single module needs a different configuration.

Every module currently carries the same ~20 explicit lines, generated from one template,
so the configuration is consistent *and* obvious in review. `settings.gradle.kts`,
`gradle/libs.versions.toml` and the module `build.gradle.kts` files are the only three
places that need to agree.

## When to switch

When the module count stops growing (after Phase 5) or when a second build flavour is
introduced, move the shared blocks here:

```
build-logic/
├── settings.gradle.kts
└── convention/
    └── src/main/kotlin/
        ├── LumaAndroidLibraryConventionPlugin.kt
        ├── LumaComposeConventionPlugin.kt
        └── LumaRoomConventionPlugin.kt
```

The invariant to preserve when migrating: **compileSdk 36, minSdk 26, Java 17 and
`jvmTarget = JVM_17` must be identical in every module**, and must come from one place.
