package com.luma.features.customization

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassCard
import com.luma.core.glass.GlassSectionHeader
import com.luma.core.glass.GlassToolbar
import com.luma.core.glass.LocalGlassMaterial

/** One entry of the module inventory shown in About. */
data class ModuleInfo(
    val name: String,
    val phase: Int,
    val implemented: Boolean,
    val responsibilities: List<String>,
    /** Replaces the default "Phase N" / "Scaffolded · Phase N" label when a module is neither (e.g. an isolated boundary). */
    val status: String? = null,
)

/**
 * About → Modules.
 *
 * Luma OS is a modular monolith, so the honest way to answer "what is actually built?"
 * is to list the modules and say which phase each one lands in. Scaffolded modules are
 * shown as scaffolded rather than hidden — an empty module is a real fact about the
 * build, not something to paper over.
 */
@Composable
fun AboutScreen(
    appVersion: String,
    contractVersion: Int,
    modules: List<ModuleInfo>,
    modifier: Modifier = Modifier,
    /** Extra build facts (assistant state, OEM profile, …) shown under "Build". */
    extraRows: List<Pair<String, String>> = emptyList(),
) {
    val material = LocalGlassMaterial.current

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LumaSpacing.lg),
    ) {
        Spacer(Modifier.height(LumaSpacing.lg))

        GlassToolbar(title = "About Luma OS")

        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            GlassSectionHeader("Build")
            AboutRow("Version", appVersion)
            AboutRow("Assistant contract", "v$contractVersion")
            AboutRow("Modules", "${modules.size} (${modules.count { it.implemented }} implemented)")
            AboutRow("Rendering", "Liquid Glass · ULTRA / BALANCED / LITE")
            extraRows.forEach { (label, value) -> AboutRow(label, value) }
        }

        Spacer(Modifier.height(LumaSpacing.lg))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            GlassSectionHeader("Modules")
            modules.sortedWith(
                compareByDescending<ModuleInfo> { it.implemented }.thenBy { it.phase }.thenBy { it.name },
            ).forEach { module ->
                ModuleRow(module)
            }
        }

        Spacer(Modifier.height(LumaSpacing.xxl))
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    val material = LocalGlassMaterial.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = material.mutedContentColor,
        )
        Spacer(Modifier.padding(start = LumaSpacing.md))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = material.contentColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ModuleRow(module: ModuleInfo) {
    val material = LocalGlassMaterial.current
    Column(Modifier.fillMaxWidth().padding(vertical = LumaSpacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = module.name,
                style = MaterialTheme.typography.bodyMedium,
                color = material.contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = module.status ?: if (module.implemented) "Phase ${module.phase}" else "Scaffolded · Phase ${module.phase}",
                style = MaterialTheme.typography.labelSmall,
                color = if (module.implemented) material.accentColor else material.mutedContentColor,
                maxLines = 1,
            )
        }
        if (module.responsibilities.isNotEmpty()) {
            Text(
                text = module.responsibilities.joinToString(separator = " · "),
                style = MaterialTheme.typography.bodySmall,
                color = material.mutedContentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
