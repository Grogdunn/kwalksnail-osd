package dev.grogdunn.kwalksnailosd

/**
 * Parsed [semver](https://semver.org) used to decide whether a GitHub release is newer
 * than the running app. Missing minor/patch default to 0 so `1.4` compares as `1.4.0`.
 */
internal data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: List<PreReleaseIdentifier> = emptyList(),
) : Comparable<SemanticVersion> {
    override fun compareTo(other: SemanticVersion): Int {
        compareValuesBy(this, other, SemanticVersion::major, SemanticVersion::minor, SemanticVersion::patch)
            .takeIf { it != 0 }
            ?.let { return it }
        if (preRelease.isEmpty() && other.preRelease.isEmpty()) return 0
        // A version without a pre-release suffix is newer than the same core with one.
        if (preRelease.isEmpty()) return 1
        if (other.preRelease.isEmpty()) return -1
        val shared = minOf(preRelease.size, other.preRelease.size)
        for (index in 0 until shared) {
            val compared = preRelease[index].compareTo(other.preRelease[index])
            if (compared != 0) return compared
        }
        return preRelease.size.compareTo(other.preRelease.size)
    }
}

internal sealed class PreReleaseIdentifier : Comparable<PreReleaseIdentifier> {
    data class Numeric(val value: Long) : PreReleaseIdentifier()
    data class Text(val value: String) : PreReleaseIdentifier()

    override fun compareTo(other: PreReleaseIdentifier): Int = when {
        this is Numeric && other is Numeric -> value.compareTo(other.value)
        this is Numeric -> -1
        other is Numeric -> 1
        this is Text && other is Text -> value.compareTo(other.value)
        else -> 0
    }
}

/** Parses `1.4.0`, `v1.10.0`, and optional pre-release / build metadata. Returns null when unreadable. */
internal fun parseSemanticVersion(raw: String): SemanticVersion? {
    var text = raw.trim()
    if (text.isEmpty()) return null
    if (text.startsWith("v") || text.startsWith("V")) text = text.substring(1)
    val build = text.indexOf('+')
    if (build >= 0) text = text.substring(0, build)
    if (text.isEmpty()) return null

    val dash = text.indexOf('-')
    val core = if (dash >= 0) text.substring(0, dash) else text
    val preReleaseText = if (dash >= 0) text.substring(dash + 1) else null
    val parts = core.split('.')
    if (parts.isEmpty() || parts.size > 3) return null
    if (parts.any { part -> part.isEmpty() || part.any { !it.isDigit() } }) return null
    val numbers = parts.map { it.toIntOrNull() ?: return null }
    val preRelease = if (preReleaseText == null) {
        emptyList()
    } else {
        if (preReleaseText.isEmpty()) return null
        preReleaseText.split('.').map { identifier ->
            if (identifier.isEmpty()) return null
            if (identifier.all { it.isDigit() }) {
                PreReleaseIdentifier.Numeric(identifier.toLongOrNull() ?: return null)
            } else {
                PreReleaseIdentifier.Text(identifier)
            }
        }
    }
    return SemanticVersion(
        major = numbers[0],
        minor = numbers.getOrElse(1) { 0 },
        patch = numbers.getOrElse(2) { 0 },
        preRelease = preRelease,
    )
}

/** True only when both versions parse and [latest] is strictly greater than [current]. */
internal fun isNewerVersion(latest: String, current: String): Boolean {
    val latestVersion = parseSemanticVersion(latest) ?: return false
    val currentVersion = parseSemanticVersion(current) ?: return false
    return latestVersion > currentVersion
}

internal fun displayVersion(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.startsWith("v") || trimmed.startsWith("V")) trimmed.substring(1) else trimmed
}
