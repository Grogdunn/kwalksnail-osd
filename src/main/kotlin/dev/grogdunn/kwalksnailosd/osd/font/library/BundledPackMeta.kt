package dev.grogdunn.kwalksnailosd.osd.font.library

import dev.grogdunn.kwalksnailosd.osd.FcFirmware

internal data class BundledPackMeta(val id: String, val name: String, val fcFirmware: FcFirmware?)

private val VERSION_SUFFIX = Regex("""[_-][vV]\d+(?:\.\d+)*[a-zA-Z]?$""")

private val SPECIAL = mapOf(
    "AP_Default" to BundledPackMeta("sneaky-fpv-ap-default", "Default (ArduPilot, SNEAKY_FPV)", FcFirmware.ARDUPILOT),
    "Betaflight_Original_WS_Font" to BundledPackMeta("sneaky-fpv-bf-original", "Original (Betaflight, SNEAKY_FPV)", FcFirmware.BETAFLIGHT),
    "INAV_default" to BundledPackMeta("sneaky-fpv-inav-default", "Default (INAV, SNEAKY_FPV)", FcFirmware.INAV),
    "NS_50" to BundledPackMeta("sneaky-fpv-inav6-nightstalker-50", "NightStalker 50 (INAV 6, SNEAKY_FPV)", FcFirmware.INAV),
    "NS_75" to BundledPackMeta("sneaky-fpv-inav6-nightstalker-75", "NightStalker 75 (INAV 6, SNEAKY_FPV)", FcFirmware.INAV),
    "SNEAKY_FPV_ARDU_WS_Europa_Embed" to BundledPackMeta("sneaky-fpv-ardu-europa-embed", "Europa Embed (ArduPilot, SNEAKY_FPV)", FcFirmware.ARDUPILOT),
    "SNEAKY_FPV_WS_AP_BonafidePirate" to BundledPackMeta("sneaky-fpv-ap-bonafide-pirate", "Bonafide Pirate (ArduPilot, SNEAKY_FPV)", FcFirmware.ARDUPILOT),
    "SNEAKY_FPV_WS_INAV9_Lr_Nexus_4k_Lr" to BundledPackMeta("sneaky-fpv-inav9-lr-nexus-4k", "Nexus 4K (INAV 9, SNEAKY_FPV)", FcFirmware.INAV),
    "SNEAKY_FPV_BF_WS_Hemi_Lite_v1.0" to BundledPackMeta("sneaky-fpv-bf-hemi-lite", "Hemi Lite (Betaflight, SNEAKY_FPV)", FcFirmware.BETAFLIGHT),
    "SNEAKY_FPV_BF_WS_Super_sneaky_v1.0" to BundledPackMeta("sneaky-fpv-bf-super-sneaky", "Super Sneaky (Betaflight, SNEAKY_FPV)", FcFirmware.BETAFLIGHT),
    "SNEAKY_FPV_BF_WS_Blinder_v1.3.1a" to BundledPackMeta("sneaky-fpv-bf-blinder-alt-rssi", "Blinder Alternate RSSI (Betaflight, SNEAKY_FPV)", FcFirmware.BETAFLIGHT),
    "SNEAKY_FPV_BF_WS_Conthrax_v1.3.1a" to BundledPackMeta("sneaky-fpv-bf-conthrax-alt-rssi", "Conthrax Alternate RSSI (Betaflight, SNEAKY_FPV)", FcFirmware.BETAFLIGHT),
    "SNEAKY_FPV_BF_WS_Sphere_v1.3.1a" to BundledPackMeta("sneaky-fpv-bf-sphere-alt-rssi", "Sphere Alternate RSSI (Betaflight, SNEAKY_FPV)", FcFirmware.BETAFLIGHT),
    "SNEAKY_FPV_WS_INAV_Font_v1.7" to BundledPackMeta("sneaky-fpv-inav5-font", "Font (INAV 5, SNEAKY_FPV)", FcFirmware.INAV),
    "SNEAKY_FPV_WS_INAV_BLINDER_V2.1" to BundledPackMeta("sneaky-fpv-inav5-blinder", "Blinder (INAV 5, SNEAKY_FPV)", FcFirmware.INAV),
    "SNEAKY_FPV_WS_INAV_CONTHRAX_V2.1" to BundledPackMeta("sneaky-fpv-inav5-conthrax", "Conthrax (INAV 5, SNEAKY_FPV)", FcFirmware.INAV),
    "SNEAKY_FPV_WS_INAV_SPHERE_V2.1" to BundledPackMeta("sneaky-fpv-inav5-sphere", "Sphere (INAV 5, SNEAKY_FPV)", FcFirmware.INAV),
    "SNEAKY_FPV_WS_INAV_Nexus_V1.02" to BundledPackMeta("sneaky-fpv-inav6-nexus", "Nexus (INAV 6, SNEAKY_FPV)", FcFirmware.INAV),
)

private val PATTERNS = listOf(
    Regex("^SNEAKY_FPV_WS_BFx([14])_(.+)$") to { m: MatchResult -> Triple("bfx${m.groupValues[1]}", m.groupValues[2], channel(FcFirmware.BETAFLIGHT, "Betaflight BFx${m.groupValues[1]}")) },
    Regex("^SNEAKY_FPV_WS_BTFL_4_(.+)$") to { m: MatchResult -> Triple("btfl-4", m.groupValues[1], channel(FcFirmware.BETAFLIGHT, "Betaflight BFx4")) },
    Regex("^SNEAKY_FPV_WS_BTFL_(.+)$") to { m: MatchResult -> Triple("btfl", m.groupValues[1], channel(FcFirmware.BETAFLIGHT, "Betaflight")) },
    Regex("^SNEAKY_FPV_WS_BFx4_(.+)$") to { m: MatchResult -> Triple("bfx4", m.groupValues[1], channel(FcFirmware.BETAFLIGHT, "Betaflight BFx4")) },
    Regex("^SNEAKY_FPV_WS_INAV9_(.+)$") to { m: MatchResult -> Triple("inav9", m.groupValues[1], channel(FcFirmware.INAV, "INAV 9")) },
    Regex("^SNEAKY_FPV_WS_INAV_8_(.+)$") to { m: MatchResult -> Triple("inav8", m.groupValues[1], channel(FcFirmware.INAV, "INAV 8")) },
    Regex("^SNEAKY_FPV_WS_INAV7_(.+)$") to { m: MatchResult -> Triple("inav7", m.groupValues[1], channel(FcFirmware.INAV, "INAV 7")) },
    Regex("^SNEAKY_FPV_WS_INAV6_(.+)$") to { m: MatchResult -> Triple("inav6", m.groupValues[1], channel(FcFirmware.INAV, "INAV 6")) },
    Regex("^SNEAKY_FPV_WS_SBS_INAV_(.+)$") to { m: MatchResult -> Triple("inav-sbs", m.groupValues[1], channel(FcFirmware.INAV, "INAV 7 SBS")) },
    Regex("^SNEAKY_FPV_WS_INAV_(.+)$") to { m: MatchResult -> Triple("inav7", m.groupValues[1], channel(FcFirmware.INAV, "INAV 7")) },
    Regex("^SNEAKY_FPV_WS_ARDU_(.+)$") to { m: MatchResult -> Triple("ardu", m.groupValues[1], channel(FcFirmware.ARDUPILOT, "ArduPilot")) },
    Regex("^SNEAKY_FPV_WS_APC_(.+)$") to { m: MatchResult -> Triple("apc", m.groupValues[1], channel(FcFirmware.ARDUPILOT, "ArduPilot Custom")) },
    Regex("^SNEAKY_FPV_QS_(.+)$") to { m: MatchResult -> Triple("qs", m.groupValues[1], channel(null, "Quicksilver")) },
)

private data class Channel(val fcFirmware: FcFirmware?, val label: String)

private fun channel(fc: FcFirmware?, label: String) = Channel(fc, label)

/** Display name, stable id and flight controller for a bundled pack folder. */
internal fun bundledPackMeta(folder: String): BundledPackMeta {
    SPECIAL[folder]?.let { return it }
    for ((pattern, parse) in PATTERNS) {
        val match = pattern.matchEntire(folder) ?: continue
        val (token, family, channel) = parse(match)
        val familyId = VERSION_SUFFIX.replace(family, "")
        return BundledPackMeta(
            id = "sneaky-fpv-" + slug("$token-$familyId"),
            name = "${prettyFamily(familyId)} (${channel.label}, SNEAKY_FPV)",
            fcFirmware = channel.fcFirmware,
        )
    }
    val fallback = folder.removePrefix("SNEAKY_FPV_WS_").ifEmpty { folder }
    val token = fallback.substringBefore('_')
    val family = fallback.substringAfter('_', "").ifEmpty { token }
    return BundledPackMeta(
        id = "sneaky-fpv-" + slug("$token-$family"),
        name = "${prettyFamily(family)} (SNEAKY_FPV)",
        fcFirmware = detectFcFirmware(folder, null),
    )
}

private fun prettyFamily(raw: String): String =
    raw.replace('_', ' ').replace('-', ' ').split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ") { word ->
        when (val upper = word.uppercase()) {
            "DJI", "SBS", "AHI", "RSSI", "4K", "BTFL", "APC", "QS", "INAV" -> upper
            "BFX1" -> "BFx1"
            "BFX4" -> "BFx4"
            "HEMI" -> "Hemi"
            "NIGHTSTALKER" -> "NightStalker"
            else -> word.lowercase().replaceFirstChar { it.titlecase() }
        }
    }
