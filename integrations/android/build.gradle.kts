import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)

}

android {
    namespace = "com.luma.integrations.android"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    implementation(project(":core:common"))
    implementation(project(":core:device"))
    implementation(project(":core:permissions"))
    implementation(project(":integrations:alarms"))
    // The dispatcher implements ActionDispatcher and hands LumaAction to callers.
    api(project(":core:actions"))
    // The scanner's public signature exposes InstalledAppInfo, so consumers need it too.
    api(project(":core:glass-layer"))
    implementation(libs.androidx.core.ktx)
}
