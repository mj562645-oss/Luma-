import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.luma.os"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.luma.os"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            // Shrinking/obfuscation is deliberately off for the Phase 1 foundation.
            // Enabling it is a Phase 7 (release packaging) task that needs R8 keep
            // rules for the Room schemas and the assistant IPC contract.
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:database"))
    implementation(project(":core:preferences"))
    implementation(project(":core:security"))
    implementation(project(":core:device"))
    implementation(project(":core:permissions"))
    implementation(project(":core:design"))
    implementation(project(":core:glass-capabilities"))
    implementation(project(":core:glass-renderer"))
    implementation(project(":core:glass"))
    implementation(project(":core:glass-layer"))
    implementation(project(":core:theme"))
    implementation(project(":core:actions"))

    implementation(project(":features:onboarding"))
    implementation(project(":features:home"))
    implementation(project(":features:customization"))
    implementation(project(":integrations:android"))
    implementation(project(":features:launcher"))
    implementation(project(":features:app-glass"))
    implementation(project(":features:control-center"))
    implementation(project(":features:notifications"))
    implementation(project(":features:keyboard"))
    implementation(project(":features:widgets"))
    implementation(project(":features:gestures"))
    implementation(project(":features:ambient"))
    implementation(project(":features:lockscreen"))
    implementation(project(":integrations:notifications"))
    implementation(project(":integrations:overlay"))
    implementation(project(":integrations:media"))
    implementation(project(":integrations:alarms"))
    implementation(project(":integrations:oem"))
    implementation(project(":integrations:appwidget"))
    // Deliberately NOT a dependency: :integrations:system-ui is the privileged boundary and
    // stays off the ordinary APK's classpath (see docs/SYSTEMUI_CONTRACT.md).
    implementation(project(":assistant:contract"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
