package com.ttttima.tmusic.data.update

/*
 * Semantic version comparison for the self-updater (spec 6.4). Pure, so it is unit-tested.
 * Accepts "1.4.2", "v1.4.2", "1.4" (= 1.4.0); pre-release/build suffixes are ignored.
 */

/** [major, minor, patch], or null if [version] isn't a plain dotted number. */
fun parseVersion(version: String): List<Int>? {
    val core = version.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
    val parts = core.split('.')
    if (parts.isEmpty() || parts.size > 3 || parts.any { it.isEmpty() }) return null
    val numbers = parts.map { it.toIntOrNull() ?: return null }
    return numbers + List(3 - numbers.size) { 0 }
}

/** Negative if a < b, 0 if equal, positive if a > b. Unparseable versions sort lowest. */
fun compareVersions(a: String, b: String): Int {
    val pa = parseVersion(a)
    val pb = parseVersion(b)
    if (pa == null || pb == null) return (if (pa == null) 0 else 1) - (if (pb == null) 0 else 1)
    for (i in 0 until 3) {
        val c = pa[i].compareTo(pb[i])
        if (c != 0) return c
    }
    return 0
}

fun isNewer(candidate: String, current: String): Boolean =
    parseVersion(candidate) != null && compareVersions(candidate, current) > 0

/** versionCode used by the build: major*10000 + minor*100 + patch. */
fun versionCodeOf(version: String): Int {
    val (major, minor, patch) = parseVersion(version) ?: listOf(0, 0, 0)
    return major * 10_000 + minor * 100 + patch
}
