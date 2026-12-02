pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "LumaOS"

include(":app")

// --- core ---
include(":core:common")
include(":core:database")
include(":core:preferences")
include(":core:security")
include(":core:device")
include(":core:permissions")
include(":core:design")
include(":core:glass-capabilities")
include(":core:glass-renderer")
include(":core:glass")
include(":core:glass-layer")
include(":core:theme")
include(":core:actions")

// --- features ---
include(":features:onboarding")
include(":features:home")
include(":features:launcher")
include(":features:app-glass")
include(":features:control-center")
include(":features:notifications")
include(":features:keyboard")
include(":features:widgets")
include(":features:gestures")
include(":features:ambient")
include(":features:lockscreen")
include(":features:customization")

// --- integrations ---
include(":integrations:android")
include(":integrations:notifications")
include(":integrations:overlay")
include(":integrations:media")
include(":integrations:alarms")
include(":integrations:oem")
include(":integrations:appwidget")
include(":integrations:system-ui")

// --- assistant ---
include(":assistant:contract")
include(":LumaAssistant")
