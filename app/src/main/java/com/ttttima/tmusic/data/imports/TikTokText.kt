package com.ttttima.tmusic.data.imports

import java.net.URI

/*
 * Pure helpers for turning what TikTok (or the user) hands us into something importable.
 * Kept free of Android types so they can be unit-tested on the JVM.
 */

private val UrlPattern = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
private val TrailingJunk = Regex("""[)\].,!?;:'"]+$""")

/**
 * Returns the first http(s) link in [text] whose host is tiktok.com or a subdomain of it
 * (www., vm., vt., m.), or null. Share text is often a sentence with the link in it.
 */
fun extractTikTokUrl(text: String?): String? {
    if (text.isNullOrBlank()) return null
    for (match in UrlPattern.findAll(text)) {
        val candidate = match.value.replace(TrailingJunk, "")
        val host = runCatching { URI(candidate).host }.getOrNull()?.lowercase() ?: continue
        if (host == "tiktok.com" || host.endsWith(".tiktok.com")) return candidate
    }
    return null
}

/** What yt-dlp's `--dump-json` tells us about a post. Every field may be missing. */
data class TikTokMeta(
    val id: String,
    val webpageUrl: String?,
    val description: String?,
    val uploader: String?,
    val track: String?,
    val artist: String?,
    val durationSeconds: Double?,
)

data class TrackNames(val title: String, val artist: String)

private val Hashtag = Regex("""(^|\s)#\S+""")
private val Mention = Regex("""(^|\s)@\S+""")
private val Spaces = Regex("""\s+""")
private const val MaxTitleLength = 60

/** "original sound - someone" and friends: TikTok's placeholder track name. */
internal fun isGenericTrackName(track: String): Boolean {
    val t = track.trim().lowercase()
    return t.isEmpty() || t.startsWith("original sound") || t.startsWith("son original") ||
        t.startsWith("sonido original") || t.startsWith("оригинальный звук") || t == "original audio"
}

/**
 * Default title and artist (spec 6.1). The user will rename anyway, so this aims for "sensible",
 * not "perfect":
 * - title: the track name unless it's a generic "original sound"; else the caption without
 *   hashtags/mentions, cut to ~60 chars on a word boundary; else "TikTok <id>".
 * - artist: the track's artist if given; else the uploader's handle.
 */
fun defaultNames(meta: TikTokMeta): TrackNames {
    val track = meta.track?.trim().orEmpty()
    val title = when {
        !isGenericTrackName(track) -> track
        else -> captionTitle(meta.description) ?: "TikTok ${meta.id}"
    }
    val artist = meta.artist?.trim()?.takeIf { it.isNotEmpty() }
        ?: meta.uploader?.trim()?.takeIf { it.isNotEmpty() }?.let { if (it.startsWith("@")) it else "@$it" }
        ?: "TikTok"
    return TrackNames(title, artist)
}

private fun captionTitle(description: String?): String? {
    if (description.isNullOrBlank()) return null
    val cleaned = description
        .replace(Hashtag, " ")
        .replace(Mention, " ")
        .replace(Spaces, " ")
        .trim()
    if (cleaned.isEmpty()) return null
    if (cleaned.length <= MaxTitleLength) return cleaned
    val cut = cleaned.substring(0, MaxTitleLength)
    val lastSpace = cut.lastIndexOf(' ')
    return (if (lastSpace > MaxTitleLength / 2) cut.substring(0, lastSpace) else cut).trimEnd() + "…"
}

/**
 * Turns yt-dlp's stderr into one plain sentence for the Imports list. Known failure kinds get a
 * friendly message; anything else falls back to yt-dlp's own last error line.
 */
fun readableError(stderr: String?): String {
    val lines = stderr.orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() }
    val last = lines.lastOrNull { it.startsWith("ERROR:") } ?: lines.lastOrNull() ?: return "Import failed."
    val lower = lines.joinToString("\n").lowercase()
    return when {
        "unsupported url" in lower -> "This link isn't a TikTok video."
        "photo" in lower || "slideshow" in lower || "no video formats found" in lower ->
            "This post is a photo slideshow, which can't be imported."
        "private" in lower -> "This video is private."
        // TikTok answers "IP address is blocked" for missing videos too, not only region locks.
        "ip address is blocked" in lower || "not available in your country" in lower ||
            "geo restriction" in lower || "geo-restrict" in lower ->
            "TikTok won't share this video. It may be removed, private, or blocked in your region."
        "unable to download webpage" in lower || "timed out" in lower || "failed to resolve" in lower ||
            "network is unreachable" in lower || "connection" in lower ->
            "Couldn't reach TikTok. Check your connection and try again."
        "404" in lower || "not available" in lower || "removed" in lower || "does not exist" in lower ->
            "This video was removed or isn't available."
        else -> last.removePrefix("ERROR:").trim().removePrefix("[TikTok]").trim()
            .replace(Regex("""^\d{6,}:\s*"""), "") // yt-dlp prefixes the video id
            .ifEmpty { "Import failed." }
    }
}
