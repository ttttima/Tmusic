package com.ttttima.tmusic.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Schema is exported to app/schemas. Once a release has shipped, every version bump needs a real
 * migration: never use destructive migration, it would wipe the user's library on update.
 */
@Database(
    entities = [Track::class, Playlist::class, PlaylistTrack::class, ImportJob::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class TmusicDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun importJobDao(): ImportJobDao

    companion object {
        fun create(context: Context): TmusicDatabase =
            Room.databaseBuilder(context, TmusicDatabase::class.java, "tmusic.db").build()
    }
}
