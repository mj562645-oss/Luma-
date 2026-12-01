package com.luma.features.launcher.model

import com.luma.integrations.android.LauncherApp

/** Drawer search: label prefix matches first, then label contains, then package contains. */
object LauncherSearch {

    fun filter(apps: List<LauncherApp>, query: String): List<LauncherApp> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return apps
        val label = needle.lowercase()
        val starts = ArrayList<LauncherApp>()
        val contains = ArrayList<LauncherApp>()
        val byPackage = ArrayList<LauncherApp>()
        apps.forEach { app ->
            val appLabel = app.label.lowercase()
            when {
                appLabel.startsWith(label) -> starts += app
                appLabel.contains(label) -> contains += app
                app.packageName.lowercase().contains(label) -> byPackage += app
            }
        }
        return starts + contains + byPackage
    }
}
