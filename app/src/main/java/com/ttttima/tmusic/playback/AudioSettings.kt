package com.ttttima.tmusic.playback

/*
 * Pure rules for speed and equalizer (spec 6.3). No Android types, so they run as JVM unit tests.
 */

/** One equalizer setting as stored on a track or playlist. Gains are millibels. */
data class EqConfig(val enabled: Boolean, val bands: List<Int>)

enum class EqSource { Flat, Track, Playlist }

/** What should actually be applied. Empty [bands] means flat. */
data class EffectiveEq(val source: EqSource, val bands: List<Int>)

val FlatEq = EffectiveEq(EqSource.Flat, emptyList())

/**
 * The override rule the user asked for:
 * - playing from a playlist whose EQ is on -> the playlist's bands
 * - else the track's EQ if it is on
 * - else flat.
 * [playlist] is the playlist the queue was started from, or null (Library/search).
 */
fun effectiveEq(track: EqConfig, playlist: EqConfig?): EffectiveEq = when {
    playlist != null && playlist.enabled -> EffectiveEq(EqSource.Playlist, playlist.bands)
    track.enabled -> EffectiveEq(EqSource.Track, track.bands)
    else -> FlatEq
}

/**
 * Gains to apply on a device with [bandCount] bands. Stored bands with a different length (e.g.
 * saved on another phone) are treated as flat rather than guessed at.
 */
fun bandsFor(eq: EffectiveEq, bandCount: Int): List<Int> =
    if (eq.source == EqSource.Flat || eq.bands.size != bandCount) List(bandCount) { 0 } else eq.bands

/** "Sped up" sound: pitch rises with speed. Otherwise speed changes and pitch stays natural. */
fun pitchFor(speed: Float, pitchFollowsSpeed: Boolean): Float = if (pitchFollowsSpeed) speed else 1f

const val MinSpeed = 0.5f
const val MaxSpeed = 2.0f
const val SpeedStep = 0.05f

fun clampSpeed(speed: Float): Float = speed.coerceIn(MinSpeed, MaxSpeed)

/** Bands are stored as a JSON int array, e.g. "[300,0,-200]". Tolerant of junk: bad entries are dropped. */
fun parseBands(raw: String?): List<Int> {
    val body = raw?.trim()?.removePrefix("[")?.removeSuffix("]")?.trim().orEmpty()
    if (body.isEmpty()) return emptyList()
    return body.split(',').mapNotNull { it.trim().toIntOrNull() }
}

fun encodeBands(bands: List<Int>): String = bands.joinToString(separator = ",", prefix = "[", postfix = "]")
