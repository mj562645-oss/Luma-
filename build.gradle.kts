// Top-level build file for the Luma OS modular monolith.
//
// Plugin versions are resolved through gradle/libs.versions.toml so that every
// module applies exactly the same toolchain. `apply false` keeps the plugins
// out of the root project's classpath while still making them resolvable.

import java.time.Duration
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.api.tasks.testing.logging.TestLogEvent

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

// Unit tests: a test that never finishes must not hold the whole build (and CI job) hostage,
// and the log has to say which one it was — STARTED without PASSED/FAILED/SKIPPED is the tell
// the CI summary looks for. Three minutes is far beyond what any suite here needs.
subprojects {
    tasks.withType<Test>().configureEach {
        timeout.set(Duration.ofMinutes(3))
        testLogging {
            events(TestLogEvent.STARTED, TestLogEvent.PASSED, TestLogEvent.FAILED, TestLogEvent.SKIPPED)
            exceptionFormat = TestExceptionFormat.FULL
        }
    }
}
