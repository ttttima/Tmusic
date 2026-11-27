package com.ttttima.tmusic.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ttttima.tmusic.BuildConfig
import com.ttttima.tmusic.appViewModelFactory
import com.ttttima.tmusic.data.LibraryRepository
import com.ttttima.tmusic.data.SettingsStore
import com.ttttima.tmusic.data.TrackSort
import com.ttttima.tmusic.data.db.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class LibraryUiState(
    val loaded: Boolean = false,
    /** Filtered and sorted. */
    val tracks: List<Track> = emptyList(),
    /** Whole library, ignoring the search filter. */
    val totalCount: Int = 0,
    val totalMs: Long = 0,
    val query: String = "",
    val sort: TrackSort = TrackSort.DateAdded,
)

class LibraryViewModel(
    private val library: LibraryRepository,
    private val settings: SettingsStore,
) : ViewModel() {

    private val query = MutableStateFlow("")
    val queryText: StateFlow<String> = query.asStateFlow()

    val state: StateFlow<LibraryUiState> = combine(
        library.observeTracks(),
        settings.librarySort,
        query,
    ) { all, sort, q ->
        LibraryUiState(
            loaded = true,
            tracks = sortTracks(filterTracks(all, q), sort),
            totalCount = all.size,
            totalMs = all.sumOf { it.durationMs },
            query = q,
            sort = sort,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun setQuery(value: String) { query.value = value }

    fun setSort(sort: TrackSort) {
        viewModelScope.launch { settings.setLibrarySort(sort) }
    }

    /** Debug builds only: fills the library so the UI can be exercised before imports exist. */
    fun addSampleTracks() {
        if (!BuildConfig.DEBUG) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            SAMPLES.forEachIndexed { i, (title, artist, seconds) ->
                library.insertTrack(
                    Track(
                        sourceId = "sample-${UUID.randomUUID()}",
                        sourceUrl = "",
                        title = title,
                        artist = artist,
                        filePath = "",
                        durationMs = seconds * 1000L,
                        addedAt = now - i * 60_000L,
                    ),
                )
            }
        }
    }

    companion object {
        val Factory = appViewModelFactory { LibraryViewModel(it.library, it.settings) }

        private val SAMPLES = listOf(
            Triple("Midnight drive (sped up)", "@nightcore.daily", 134),
            Triple("original sound", "@lofi.room", 58),
            Triple("Glass houses", "Aurora Vale", 201),
            Triple("Summer static", "@beachtapes", 47),
            Triple("Neon rain", "Kite Theory", 172),
            Triple("Slowed + reverb", "@afterhours", 95),
            Triple("Paper planes", "Mira Sol", 188),
            Triple("Bassline test 04", "@studio.notes", 33),
        )
    }
}

internal fun filterTracks(tracks: List<Track>, query: String): List<Track> {
    val q = query.trim()
    if (q.isEmpty()) return tracks
    return tracks.filter { it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true) }
}

internal fun sortTracks(tracks: List<Track>, sort: TrackSort): List<Track> = when (sort) {
    TrackSort.DateAdded -> tracks.sortedByDescending { it.addedAt }
    TrackSort.Title -> tracks.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    TrackSort.Artist -> tracks.sortedWith(
        compareBy<Track, String>(String.CASE_INSENSITIVE_ORDER) { it.artist }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
    )
    TrackSort.Duration -> tracks.sortedBy { it.durationMs }
}
