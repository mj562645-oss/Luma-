// Top-level build file for the Luma OS modular monolith.
//
// Plugin versions are resolved through gradle/libs.versions.toml so that every
// module applies exactly the same toolchain. `apply false` keeps the plugins
// out of the root project's classpath while still making them resolvable.

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}

tasks.register<Delete>("clean") {
    delete(rootProject.layout.buildDirectory)
}
