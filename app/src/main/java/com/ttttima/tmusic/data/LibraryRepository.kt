package com.ttttima.tmusic.data

import com.ttttima.tmusic.data.db.Playlist
import com.ttttima.tmusic.data.db.PlaylistSummary
import com.ttttima.tmusic.data.db.TmusicDatabase
import com.ttttima.tmusic.data.db.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

/** Tracks and playlists. Owns the rule that deleting a track also deletes its files. */
class LibraryRepository(private val db: TmusicDatabase) {
    private val tracks = db.trackDao()
    private val playlists = db.playlistDao()

    fun observeTracks(): Flow<List<Track>> = tracks.observeAll()
    fun observeTrack(id: Long): Flow<Track?> = tracks.observeById(id)
    suspend fun getTrack(id: Long): Track? = tracks.getById(id)

    suspend fun renameTrack(id: Long, title: String, artist: String) =
        tracks.rename(id, title.trim(), artist.trim())

    suspend fun updateTrack(track: Track) = tracks.update(track)

    suspend fun deleteTrack(track: Track) {
        tracks.delete(track) // playlist entries go with it (cascade)
        withContext(Dispatchers.IO) {
            if (track.filePath.isNotBlank()) File(track.filePath).delete()
            track.coverPath?.let { File(it).delete() }
        }
    }

    fun observePlaylists(): Flow<List<PlaylistSummary>> = playlists.observeSummaries()
    fun observePlaylist(id: Long): Flow<Playlist?> = playlists.observe(id)
    fun observePlaylistTracks(id: Long): Flow<List<Track>> = playlists.observeTracks(id)
    fun observePlaylistIdsContaining(trackId: Long): Flow<List<Long>> =
        playlists.observePlaylistIdsContaining(trackId)

    suspend fun createPlaylist(name: String): Long =
        playlists.insert(Playlist(name = name.trim(), createdAt = System.currentTimeMillis()))

    suspend fun renamePlaylist(id: Long, name: String) = playlists.rename(id, name.trim())
    suspend fun updatePlaylist(playlist: Playlist) = playlists.update(playlist)
    suspend fun deletePlaylist(id: Long) = playlists.delete(id)
    suspend fun addToPlaylist(playlistId: Long, trackId: Long) = playlists.addTrack(playlistId, trackId)
    suspend fun removeFromPlaylist(playlistId: Long, trackId: Long) = playlists.removeTrack(playlistId, trackId)
    suspend fun reorderPlaylist(playlistId: Long, orderedTrackIds: List<Long>) =
        playlists.reorder(playlistId, orderedTrackIds)

    /** Debug-only helper for Phase 2; removed when real imports land in Phase 3. */
    suspend fun insertTrack(track: Track): Long = tracks.insert(track)
}
