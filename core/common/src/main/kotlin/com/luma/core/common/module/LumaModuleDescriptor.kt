package com.luma.core.common.module

/**
 * Self-description of a Luma OS module.
 *
 * Every module in the build exposes one of these so the About screen can report what is
 * actually implemented versus merely scaffolded — straight from the build, with no
 * hand-maintained list that could drift.
 */
interface LumaModuleDescriptor {
    /** Gradle module path, for example `features:launcher`. */
    val name: String

    /** The delivery phase in which this module becomes functional. */
    val plannedPhase: Int

    /** What the module owns. */
    val responsibilities: List<String>
}
