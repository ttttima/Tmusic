package com.ttttima.tmusic.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

/** Spec section 5. Times are epoch milliseconds. Gains are millibels. */
@Entity(
    tableName = "tracks",
    indices = [Index(value = ["sourceId"], unique = true)],
)
data class Track(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** TikTok video id; used to detect duplicates. */
    val sourceId: String,
    val sourceUrl: String,
    val title: String,
    val artist: String,
    /** Absolute path inside app-private storage. */
    val filePath: String,
    val coverPath: String? = null,
    val durationMs: Long,
    val addedAt: Long,
    @ColumnInfo(defaultValue = "1.0") val speed: Float = 1f,
    @ColumnInfo(defaultValue = "1") val pitchFollowsSpeed: Boolean = true,
    @ColumnInfo(defaultValue = "0") val eqEnabled: Boolean = false,
    /** JSON int array, one gain per device band. Empty or wrong length means flat. */
    @ColumnInfo(defaultValue = "[]") val eqBands: String = "[]",
)

@Entity(tableName = "playlists")
data class Playlist(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "0") val eqEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "[]") val eqBands: String = "[]",
)

/** A track appears at most once per playlist; deleting either side removes the row. */
@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = Playlist::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Track::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("trackId"), Index(value = ["playlistId", "position"])],
)
data class PlaylistTrack(
    val playlistId: Long,
    val trackId: Long,
    val position: Int,
)

enum class ImportState { QUEUED, RUNNING, DONE, FAILED }

@Entity(tableName = "import_jobs")
data class ImportJob(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val state: ImportState = ImportState.QUEUED,
    /** 0-100. */
    val progress: Int = 0,
    val error: String? = null,
    /** Resolved title, shown in the Imports sheet once metadata is known. */
    val title: String? = null,
    val trackId: Long? = null,
    val createdAt: Long,
)

/** Playlist row with its aggregate track count and total duration. */
data class PlaylistSummary(
    @Embedded val playlist: Playlist,
    val trackCount: Int,
    val totalMs: Long,
)

class Converters {
    @TypeConverter fun importStateToString(state: ImportState): String = state.name
    @TypeConverter fun stringToImportState(value: String): ImportState = ImportState.valueOf(value)
}
