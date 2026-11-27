package com.ttttima.tmusic.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<Track>>

    @Query("SELECT * FROM tracks WHERE id = :id")
    suspend fun getById(id: Long): Track?

    @Query("SELECT * FROM tracks WHERE id = :id")
    fun observeById(id: Long): Flow<Track?>

    @Query("SELECT * FROM tracks WHERE sourceId = :sourceId LIMIT 1")
    suspend fun findBySourceId(sourceId: String): Track?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(track: Track): Long

    @Update
    suspend fun update(track: Track)

    @Query("UPDATE tracks SET title = :title, artist = :artist WHERE id = :id")
    suspend fun rename(id: Long, title: String, artist: String)

    @Delete
    suspend fun delete(track: Track)

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun count(): Int
}

@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT p.*, COUNT(t.id) AS trackCount, COALESCE(SUM(t.durationMs), 0) AS totalMs
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON pt.playlistId = p.id
        LEFT JOIN tracks t ON t.id = pt.trackId
        GROUP BY p.id
        ORDER BY p.createdAt DESC
        """,
    )
    fun observeSummaries(): Flow<List<PlaylistSummary>>

    @Query("SELECT * FROM playlists WHERE id = :id")
    fun observe(id: Long): Flow<Playlist?>

    @Query("SELECT * FROM playlists WHERE id = :id")
    suspend fun getById(id: Long): Playlist?

    @Query(
        """
        SELECT t.* FROM tracks t
        JOIN playlist_tracks pt ON pt.trackId = t.id
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """,
    )
    fun observeTracks(playlistId: Long): Flow<List<Track>>

    @Query(
        """
        SELECT t.* FROM tracks t
        JOIN playlist_tracks pt ON pt.trackId = t.id
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """,
    )
    suspend fun getTracks(playlistId: Long): List<Track>

    @Query("SELECT playlistId FROM playlist_tracks WHERE trackId = :trackId")
    fun observePlaylistIdsContaining(trackId: Long): Flow<List<Long>>

    @Insert
    suspend fun insert(playlist: Playlist): Long

    @Update
    suspend fun update(playlist: Playlist)

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun maxPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEntry(entry: PlaylistTrack): Long

    /** Appends to the end. Adding a track that is already in the playlist does nothing. */
    @Transaction
    suspend fun addTrack(playlistId: Long, trackId: Long) {
        insertEntry(PlaylistTrack(playlistId, trackId, maxPosition(playlistId) + 1))
    }

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrack(playlistId: Long, trackId: Long)

    @Query("UPDATE playlist_tracks SET position = :position WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun setPosition(playlistId: Long, trackId: Long, position: Int)

    /** Rewrites positions so they match `orderedTrackIds` exactly (0, 1, 2, ...). */
    @Transaction
    suspend fun reorder(playlistId: Long, orderedTrackIds: List<Long>) {
        orderedTrackIds.forEachIndexed { index, trackId -> setPosition(playlistId, trackId, index) }
    }
}

@Dao
interface ImportJobDao {
    @Query("SELECT * FROM import_jobs ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<ImportJob>>

    @Query("SELECT * FROM import_jobs WHERE id = :id")
    suspend fun getById(id: Long): ImportJob?

    @Insert
    suspend fun insert(job: ImportJob): Long

    @Update
    suspend fun update(job: ImportJob)

    @Query("UPDATE import_jobs SET state = :state, progress = :progress, error = :error WHERE id = :id")
    suspend fun setState(id: Long, state: ImportState, progress: Int, error: String?)

    @Query("UPDATE import_jobs SET progress = :progress WHERE id = :id")
    suspend fun setProgress(id: Long, progress: Int)

    @Query("UPDATE import_jobs SET title = :title WHERE id = :id")
    suspend fun setTitle(id: Long, title: String)

    @Query("UPDATE import_jobs SET state = 'DONE', progress = 100, error = NULL, trackId = :trackId WHERE id = :id")
    suspend fun markDone(id: Long, trackId: Long)

    @Query("DELETE FROM import_jobs WHERE state = 'DONE'")
    suspend fun clearFinished()

    /** Jobs left RUNNING by a killed process; reset so they can be retried. */
    @Query("UPDATE import_jobs SET state = 'FAILED', error = 'Interrupted. Tap Retry.' WHERE state = 'RUNNING' AND id NOT IN (:activeIds)")
    suspend fun failOrphans(activeIds: List<Long>)
}
