package com.ttttima.tmusic.ui.common

import java.util.Locale

/** 3:42 or 1:02:03. */
fun formatDuration(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

/** 6h 12m, 12m, or 21s when under a minute. */
fun formatTotal(ms: Long): String {
    if (ms in 1 until 60_000) return "${(ms + 999) / 1000}s"
    val minutes = (ms / 60_000).coerceAtLeast(0)
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

fun tracksLabel(count: Int): String = if (count == 1) "1 track" else "$count tracks"

/** "12 tracks, 34m", or just "0 tracks". */
fun countAndTotal(count: Int, totalMs: Long): String =
    if (count == 0) tracksLabel(0) else "${tracksLabel(count)}, ${formatTotal(totalMs)}"
