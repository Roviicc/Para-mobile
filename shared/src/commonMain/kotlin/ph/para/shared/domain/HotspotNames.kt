package ph.para.shared.domain

import ph.para.shared.model.Hotspot

/** The name a hotspot is shown by: what people say, else what is written on the ground. */
public fun hotspotLabel(hotspot: Hotspot): String =
    hotspot.informal?.trim()?.takeIf { it.isNotEmpty() } ?: hotspot.name

/**
 * The name on a hotspot's label on the map: a station's without its line in front, "MRT-3 Boni
 * Station" → "Boni Station", since the line drawn through it says which.
 */
public fun nameOnMap(hotspot: Hotspot): String {
    val line = hotspot.line?.takeIf { it.isNotEmpty() } ?: return hotspot.name
    val name = normaliseName(hotspot.name)
    val prefix = "${normaliseName(line)} "
    if (!name.startsWith(prefix, ignoreCase = true)) return hotspot.name
    return name.drop(prefix.length).ifEmpty { hotspot.name }
}

/** Trimmed, with each run of spaces as one. */
private fun normaliseName(name: String): String =
    buildString {
        for (char in name.trim()) {
            if (!char.isWhitespace()) {
                append(char)
            } else if (!endsWith(' ')) {
                append(' ')
            }
        }
    }

/** What makes two boxes one place: the same label, whatever its case. */
internal fun placeKey(hotspot: Hotspot): String = hotspotLabel(hotspot).trim().lowercase()
