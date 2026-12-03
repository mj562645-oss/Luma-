package com.luma.integrations.oem

import android.os.Build

/**
 * Vendor/OEM quirks Luma OS has to know about.
 *
 * Only documented, observable differences are recorded here — never a guess based on a
 * device name. An unknown manufacturer maps to [OemProfile.Generic] and behaves normally.
 * The user-facing consequences and fixes live in [OemRegistry]; this enum is the key.
 */
enum class OemProfile(
    val manufacturer: String,
    val displayName: String,
    /** Blur-related rendering is known to behave differently on this OEM. */
    val blurQuirks: Boolean,
    /** This OEM restricts background work more aggressively than stock Android. */
    val aggressiveBackgroundRestriction: Boolean,
    /** The OEM ships a heavily customised SystemUI that Luma must not assume it can reach. */
    val customisedSystemUi: Boolean,
) {
    Generic("generic", "Android", blurQuirks = false, aggressiveBackgroundRestriction = false, customisedSystemUi = false),
    Samsung("samsung", "Samsung One UI", blurQuirks = false, aggressiveBackgroundRestriction = true, customisedSystemUi = true),
    Xiaomi("xiaomi", "Xiaomi MIUI / HyperOS", blurQuirks = false, aggressiveBackgroundRestriction = true, customisedSystemUi = true),
    Huawei("huawei", "Huawei EMUI / HarmonyOS", blurQuirks = true, aggressiveBackgroundRestriction = true, customisedSystemUi = true),
    Oppo("oppo", "OPPO ColorOS", blurQuirks = false, aggressiveBackgroundRestriction = true, customisedSystemUi = true),
    Vivo("vivo", "vivo Funtouch OS / OriginOS", blurQuirks = false, aggressiveBackgroundRestriction = true, customisedSystemUi = true),
    OnePlus("oneplus", "OnePlus OxygenOS", blurQuirks = false, aggressiveBackgroundRestriction = false, customisedSystemUi = true),
    Google("google", "Google Pixel", blurQuirks = false, aggressiveBackgroundRestriction = false, customisedSystemUi = false),
    ;

    companion object {
        fun forManufacturer(manufacturer: String?): OemProfile {
            val normalised = manufacturer?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.manufacturer == normalised } ?: Generic
        }

        fun detect(): OemProfile = forManufacturer(Build.MANUFACTURER)
    }
}
