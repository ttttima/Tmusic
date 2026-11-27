package com.ttttima.tmusic.ui.library

import com.ttttima.tmusic.data.TrackSort
import com.ttttima.tmusic.data.db.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySortTest {
    private fun t(title: String, artist: String, seconds: Long, added: Long) = Track(
        sourceId = title, sourceUrl = "", title = title, artist = artist, filePath = "",
        durationMs = seconds * 1000, addedAt = added,
    )

    private val tracks = listOf(
        t("beta", "Zed", 30, added = 1),
        t("Alpha", "amy", 90, added = 3),
        t("gamma", "Amy", 10, added = 2),
    )

    @Test fun dateAdded_newestFirst() =
        assertEquals(listOf("Alpha", "gamma", "beta"), sortTracks(tracks, TrackSort.DateAdded).map { it.title })

    @Test fun title_caseInsensitive() =
        assertEquals(listOf("Alpha", "beta", "gamma"), sortTracks(tracks, TrackSort.Title).map { it.title })

    @Test fun artist_thenTitle() =
        assertEquals(listOf("Alpha", "gamma", "beta"), sortTracks(tracks, TrackSort.Artist).map { it.title })

    @Test fun duration_shortestFirst() =
        assertEquals(listOf("gamma", "beta", "Alpha"), sortTracks(tracks, TrackSort.Duration).map { it.title })

    @Test fun search_matchesTitleOrArtist_ignoringCase() {
        assertEquals(listOf("Alpha", "gamma"), filterTracks(tracks, "  AMY ").map { it.title })
        assertEquals(listOf("beta"), filterTracks(tracks, "bet").map { it.title })
        assertEquals(3, filterTracks(tracks, "").size)
    }
}
