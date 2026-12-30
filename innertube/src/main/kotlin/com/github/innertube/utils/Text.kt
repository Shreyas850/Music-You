package com.github.innertube.utils

/**
 * Parses a YouTube `lengthText` / duration string (`m:ss` or `h:mm:ss`) into seconds.
 *
 * Returns `null` when the text is blank or has an unexpected number of components, so callers can
 * treat it as "unknown duration" instead of guessing.
 */
fun parseDurationSeconds(durationText: String?): Long? {
    if (durationText.isNullOrBlank()) return null
    val parts = durationText.trim().split(":").map { it.trim().toLongOrNull() ?: return null }
    return when (parts.size) {
        2 -> parts[0] * 60 + parts[1]
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        else -> null
    }
}
