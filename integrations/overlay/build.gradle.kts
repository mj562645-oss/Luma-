import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.luma.integrations.overlay"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.lifecycle.runtime.compose)
    // setViewTreeLifecycleOwner (lifecycle-runtime) and setViewTreeSavedStateRegistryOwner
    // (savedstate) are called directly, so both artifacts are declared rather than borrowed.
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.savedstate)
    // The overlay window hosts Compose without an Activity, so it must supply its own
    // SavedStateRegistryOwner; Compose UI declares `androidx.savedstate` only as
    // `implementation`, so it is declared here (same lifecycle version as above).
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)

    implementation(project(":core:common"))
    implementation(project(":core:design"))
    implementation(project(":core:glass"))
    implementation(project(":core:glass-layer"))
    implementation(project(":core:preferences"))
    implementation(project(":core:permissions"))
    implementation(project(":core:theme"))

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
