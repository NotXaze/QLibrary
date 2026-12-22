package com.example.qlibrary.util

/**
 * Compares version strings following Semantic Versioning (with optional leading 'v',
 * arbitrary numeric segment count such as "1.0" vs "1.0.0", and optional pre-release tags).
 */
object AppVersionComparator {

    private data class ParsedVersion(
        val coreParts: List<Int>,
        val preRelease: String?
    )

    fun normalize(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V")

    /**
     * Returns true if [remote] represents a strictly newer version than [current].
     */
    fun isNewer(remote: String, current: String): Boolean {
        val remoteParsed = parse(remote) ?: return false
        val currentParsed = parse(current) ?: return false
        return compare(remoteParsed, currentParsed) > 0
    }

    /**
     * Returns > 0 if [v1] > [v2], < 0 if [v1] < [v2], or 0 if equivalent.
     */
    fun compare(v1: String, v2: String): Int {
        val p1 = parse(v1)
        val p2 = parse(v2)
        if (p1 == null || p2 == null) {
            return normalize(v1).compareTo(normalize(v2))
        }
        return compare(p1, p2)
    }

    private fun parse(raw: String): ParsedVersion? {
        val cleaned = normalize(raw).substringBefore('+')
        if (cleaned.isBlank()) return null

        val dashIndex = cleaned.indexOf('-')
        val coreStr = if (dashIndex >= 0) cleaned.substring(0, dashIndex) else cleaned
        val preRelease = if (dashIndex >= 0) cleaned.substring(dashIndex + 1).ifBlank { null } else null

        val parts = coreStr.split('.').map { segment ->
            segment.toIntOrNull() ?: return null
        }
        if (parts.isEmpty()) return null
        return ParsedVersion(parts, preRelease)
    }

    private fun compare(a: ParsedVersion, b: ParsedVersion): Int {
        val maxLen = maxOf(a.coreParts.size, b.coreParts.size)
        for (i in 0 until maxLen) {
            val left = a.coreParts.getOrElse(i) { 0 }
            val right = b.coreParts.getOrElse(i) { 0 }
            if (left != right) return left.compareTo(right)
        }

        // Same numeric core: a stable release (preRelease == null) is newer than a pre-release.
        return when {
            a.preRelease == null && b.preRelease == null -> 0
            a.preRelease == null -> 1
            b.preRelease == null -> -1
            else -> comparePreRelease(a.preRelease, b.preRelease)
        }
    }

    private fun comparePreRelease(a: String, b: String): Int {
        val aIds = a.split('.')
        val bIds = b.split('.')
        val minLen = minOf(aIds.size, bIds.size)
        for (i in 0 until minLen) {
            val left = aIds[i]
            val right = bIds[i]
            if (left == right) continue
            val leftInt = left.toIntOrNull()
            val rightInt = right.toIntOrNull()
            return when {
                leftInt != null && rightInt != null -> leftInt.compareTo(rightInt)
                leftInt != null -> -1
                rightInt != null -> 1
                else -> left.compareTo(right)
            }
        }
        return aIds.size.compareTo(bIds.size)
    }
}
