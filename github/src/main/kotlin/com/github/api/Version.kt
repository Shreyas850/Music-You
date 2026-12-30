package com.github.api

/**
 * Compares two dotted version strings (`1.10.0` vs `1.9.3`) numerically.
 *
 * Returns a positive number when [left] is newer than [right], negative when older and `0` when
 * equal. A leading `v` is ignored and missing trailing components are treated as zero, so
 * `1.3` == `1.3.0` and `1.10` > `1.9`. Non-numeric components are ignored instead of throwing:
 * the value comes from a remote release feed and must never crash the About screen.
 */
fun compareVersions(left: String?, right: String?): Int {
    val leftParts = parseVersion(left)
    val rightParts = parseVersion(right)
    val size = maxOf(leftParts.size, rightParts.size)
    for (index in 0 until size) {
        val l = leftParts.getOrElse(index) { 0 }
        val r = rightParts.getOrElse(index) { 0 }
        if (l != r) return if (l > r) 1 else -1
    }
    return 0
}

/** True when [candidate] is a strictly newer version than [current]. */
fun isNewerVersion(candidate: String?, current: String?): Boolean =
    compareVersions(candidate, current) > 0

private fun parseVersion(version: String?): List<Int> =
    version.orEmpty()
        .trim()
        .removePrefix("v")
        .removePrefix("V")
        // Drop pre-release/build suffixes such as "1.2.4-rc1" or "1.2.4+build7".
        .substringBefore('-')
        .substringBefore('+')
        .split('.')
        .map { part -> part.trim().toIntOrNull() ?: 0 }
