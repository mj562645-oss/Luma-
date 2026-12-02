package com.luma.integrations.oem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OemRegistryTest {

    private val batteryId = "generic.battery-optimisation"

    @Test
    fun `manufacturers map to their profile, unknown ones to generic`() {
        assertEquals(OemProfile.Xiaomi, OemProfile.forManufacturer("xiaomi"))
        assertEquals(OemProfile.Xiaomi, OemProfile.forManufacturer("  Xiaomi "))
        assertEquals(OemProfile.Samsung, OemProfile.forManufacturer("samsung"))
        assertEquals(OemProfile.Generic, OemProfile.forManufacturer("some unknown oem"))
        assertEquals(OemProfile.Generic, OemProfile.forManufacturer(null))
        assertEquals(OemProfile.Generic, OemProfile.forManufacturer(""))
    }

    @Test
    fun `stock android claims nothing`() {
        assertTrue(OemRegistry.limitationsFor(OemProfile.Generic).isEmpty())
        assertTrue(OemRegistry.limitationsFor(OemProfile.Google).isEmpty())
    }

    @Test
    fun `every restricted oem gets the standard battery entry last, and every fix ends in a standard android screen`() {
        OemProfile.entries.filter { it.aggressiveBackgroundRestriction || it == OemProfile.OnePlus }.forEach { profile ->
            val limitations = OemRegistry.limitationsFor(profile)
            assertTrue("${profile.name} must list at least the battery entry", limitations.isNotEmpty())
            assertEquals(batteryId, limitations.last().id)
            limitations.forEach { limitation ->
                val fix = limitation.fix
                if (fix.isActionable) {
                    val fallback = fix.targets.lastOrNull()
                    assertTrue(
                        "${profile.name}/${limitation.id} must end in a standard Android screen",
                        fallback is OemFixTarget.Standard && fallback.action == OemRegistry.APP_DETAILS,
                    )
                    assertTrue("${limitation.id} needs a hand-written path", fix.instruction.contains("→"))
                } else {
                    // A note must not pretend to offer a button that cannot do anything.
                    assertNull("${limitation.id} is a note and must have no button label", fix.buttonLabel)
                    assertTrue("${limitation.id} is a note and must have no targets", fix.targets.isEmpty())
                }
                assertTrue("${limitation.id} must say what it affects", limitation.affects.isNotEmpty())
            }
        }
    }

    @Test
    fun `xiaomi gets autostart and the pop-up switch, huawei gets app launch`() {
        assertEquals(listOf("xiaomi.autostart", "xiaomi.popups", batteryId), OemRegistry.limitationsFor(OemProfile.Xiaomi).map { it.id })
        assertEquals(
            listOf("huawei.app-launch", "huawei.blur", batteryId),
            OemRegistry.limitationsFor(OemProfile.Huawei).map { it.id },
        )
        val popups = OemRegistry.limitationsFor(OemProfile.Xiaomi).first { it.id == "xiaomi.popups" }
        assertTrue(popups.fix.targets.first() is OemFixTarget.Component)
        assertTrue((popups.fix.targets.first() as OemFixTarget.Component).extraPackage)
    }

    @Test
    fun `ids are unique within a profile`() {
        OemProfile.entries.forEach { profile ->
            val ids = OemRegistry.limitationsFor(profile).map { it.id }
            assertEquals("$profile has duplicate ids", ids.size, ids.toSet().size)
        }
    }
}
