package com.ttttima.tmusic.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ttttima.tmusic.data.db.Playlist
import com.ttttima.tmusic.data.db.TmusicDatabase
import com.ttttima.tmusic.data.db.Track
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaylistDaoTest {
    private lateinit var db: TmusicDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TmusicDatabase::class.java,
        ).build()
    }

    @After
    fun tearDown() = db.close()

    private suspend fun track(n: Int, seconds: Long = 60): Long = db.trackDao().insert(
        Track(
            sourceId = "src-$n",
            sourceUrl = "https://www.tiktok.com/@u/video/$n",
            title = "Track $n",
            artist = "Artist",
            filePath = "",
            durationMs = seconds * 1000,
            addedAt = n.toLong(),
        ),
    )

    private suspend fun playlist(name: String = "Mix"): Long =
        db.playlistDao().insert(Playlist(name = name, createdAt = 0))

    private suspend fun titles(playlistId: Long) =
        db.playlistDao().observeTracks(playlistId).first().map { it.title }

    @Test
    fun addTrack_appendsInOrder() = runTest {
        val p = playlist()
        val a = track(1); val b = track(2); val c = track(3)
        db.playlistDao().addTrack(p, b)
        db.playlistDao().addTrack(p, a)
        db.playlistDao().addTrack(p, c)
        assertEquals(listOf("Track 2", "Track 1", "Track 3"), titles(p))
    }

    @Test
    fun addTrack_twice_keepsOneEntry() = runTest {
        val p = playlist()
        val a = track(1)
        db.playlistDao().addTrack(p, a)
        db.playlistDao().addTrack(p, a)
        assertEquals(listOf("Track 1"), titles(p))
    }

    @Test
    fun reorder_rewritesPositions() = runTest {
        val p = playlist()
        val ids = (1..4).map { track(it) }
        ids.forEach { db.playlistDao().addTrack(p, it) }
        db.playlistDao().reorder(p, listOf(ids[3], ids[0], ids[2], ids[1]))
        assertEquals(listOf("Track 4", "Track 1", "Track 3", "Track 2"), titles(p))
    }

    @Test
    fun reorder_afterRemoval_stillConsistent() = runTest {
        val p = playlist()
        val ids = (1..3).map { track(it) }
        ids.forEach { db.playlistDao().addTrack(p, it) }
        db.playlistDao().removeTrack(p, ids[1])
        db.playlistDao().addTrack(p, ids[1]) // re-added goes to the end
        assertEquals(listOf("Track 1", "Track 3", "Track 2"), titles(p))
    }

    @Test
    fun deletingTrack_removesItFromPlaylists_butKeepsPlaylist() = runTest {
        val p = playlist()
        val a = track(1); val b = track(2)
        db.playlistDao().addTrack(p, a)
        db.playlistDao().addTrack(p, b)
        db.trackDao().delete(db.trackDao().getById(a)!!)
        assertEquals(listOf("Track 2"), titles(p))
        assertNotNull(db.playlistDao().getById(p))
    }

    @Test
    fun deletingPlaylist_keepsTracks() = runTest {
        val p = playlist()
        val a = track(1)
        db.playlistDao().addTrack(p, a)
        db.playlistDao().delete(p)
        assertNull(db.playlistDao().getById(p))
        assertNotNull(db.trackDao().getById(a))
        assertEquals(emptyList<String>(), titles(p))
    }

    @Test
    fun summaries_countAndTotal() = runTest {
        val p = playlist("Full")
        playlist("Empty")
        db.playlistDao().addTrack(p, track(1, seconds = 30))
        db.playlistDao().addTrack(p, track(2, seconds = 90))
        val byName = db.playlistDao().observeSummaries().first().associateBy { it.playlist.name }
        assertEquals(2, byName.getValue("Full").trackCount)
        assertEquals(120_000L, byName.getValue("Full").totalMs)
        assertEquals(0, byName.getValue("Empty").trackCount)
        assertEquals(0L, byName.getValue("Empty").totalMs)
    }
}
