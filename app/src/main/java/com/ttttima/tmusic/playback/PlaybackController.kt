package com.ttttima.tmusic.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.ttttima.tmusic.data.db.Playlist
import com.ttttima.tmusic.data.db.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

data class NowPlaying(
    val trackId: Long,
    val title: String,
    val artist: String,
    val coverPath: String?,
    /** The playlist the queue was started from, or null for Library/search (spec 6.3). */
    val playlistId: Long?,
    val playlistName: String?,
)

data class PlayerUiState(
    val current: NowPlaying? = null,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
)

/**
 * App-side handle on [PlaybackService]. Holds one MediaController (connected lazily) and exposes
 * a small state for the UI. All controller calls happen on the main thread.
 */
class PlaybackController(private val context: Context, private val scope: CoroutineScope) {

    private var controller: MediaController? = null
    private val connectLock = Mutex()
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refresh()
    }

    suspend fun connect(): MediaController = connectLock.withLock {
        controller ?: run {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val c = MediaController.Builder(context, token).buildAsync().await()
            c.addListener(listener)
            controller = c
            refresh()
            c
        }
    }

    /** Replaces the queue with [tracks] and starts at [startIndex]. */
    fun play(tracks: List<Track>, startIndex: Int, fromPlaylist: Playlist?, shuffle: Boolean = false) {
        val playable = tracks.filter { it.filePath.isNotBlank() }
        if (playable.isEmpty()) return
        val start = if (shuffle) playable.indices.random() else {
            val wanted = tracks.getOrNull(startIndex)
            playable.indexOfFirst { it.id == wanted?.id }.coerceAtLeast(0)
        }
        withController { c ->
            c.shuffleModeEnabled = shuffle
            c.setMediaItems(playable.map { it.toMediaItem(fromPlaylist) }, start, 0L)
            c.prepare()
            c.play()
        }
    }

    fun togglePlayPause() = withController { c ->
        if (c.isPlaying) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_ENDED) c.seekToDefaultPosition(0)
            c.play()
        }
    }

    fun next() = withController { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }

    /** Restarts the track if more than 3 s in, otherwise goes to the previous one. */
    fun previous() = withController { it.seekToPrevious() }

    fun seekTo(positionMs: Long) = withController { it.seekTo(positionMs) }

    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    /** Removes every queue entry for [trackId] (e.g. the track was deleted). */
    fun removeTrack(trackId: Long) {
        val c = controller ?: return // nothing queued if we never connected
        scope.launch(Dispatchers.Main) {
            for (i in c.mediaItemCount - 1 downTo 0) {
                if (c.getMediaItemAt(i).mediaId == trackId.toString()) c.removeMediaItem(i)
            }
        }
    }

    /** Updates title/artist of queued entries for [trackId] without interrupting playback. */
    fun updateTrackMetadata(trackId: Long, title: String, artist: String) {
        val c = controller ?: return
        scope.launch(Dispatchers.Main) {
            for (i in 0 until c.mediaItemCount) {
                val item = c.getMediaItemAt(i)
                if (item.mediaId != trackId.toString()) continue
                val metadata = item.mediaMetadata.buildUpon().setTitle(title).setArtist(artist).build()
                c.replaceMediaItem(i, item.buildUpon().setMediaMetadata(metadata).build())
            }
        }
    }

    /** Current position; cheap enough to poll from the UI while visible. */
    fun positionMs(): Long = controller?.currentPosition ?: 0L

    private fun withController(block: (MediaController) -> Unit) {
        scope.launch(Dispatchers.Main) { block(connect()) }
    }

    private fun refresh() {
        val c = controller ?: return
        val item = c.currentMediaItem
        val extras = item?.mediaMetadata?.extras
        _state.value = PlayerUiState(
            current = item?.let {
                NowPlaying(
                    trackId = it.mediaId.toLongOrNull() ?: -1L,
                    title = it.mediaMetadata.title?.toString().orEmpty(),
                    artist = it.mediaMetadata.artist?.toString().orEmpty(),
                    coverPath = extras?.getString(EXTRA_COVER_PATH),
                    playlistId = extras?.getLong(EXTRA_PLAYLIST_ID, -1L)?.takeIf { id -> id >= 0 },
                    playlistName = extras?.getString(EXTRA_PLAYLIST_NAME),
                )
            },
            isPlaying = c.isPlaying,
            durationMs = c.duration.takeIf { it > 0 } ?: 0L,
            shuffle = c.shuffleModeEnabled,
            repeatMode = c.repeatMode,
        )
    }

    companion object {
        const val EXTRA_PLAYLIST_ID = "tmusic.playlistId"
        const val EXTRA_PLAYLIST_NAME = "tmusic.playlistName"
        const val EXTRA_COVER_PATH = "tmusic.coverPath"
    }
}

private fun Track.toMediaItem(fromPlaylist: Playlist?): MediaItem {
    val uri = Uri.fromFile(File(filePath))
    val extras = Bundle().apply {
        putLong(PlaybackController.EXTRA_PLAYLIST_ID, fromPlaylist?.id ?: -1L)
        fromPlaylist?.name?.let { putString(PlaybackController.EXTRA_PLAYLIST_NAME, it) }
        coverPath?.let { putString(PlaybackController.EXTRA_COVER_PATH, it) }
    }
    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(uri)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setArtworkUri(coverPath?.let { Uri.fromFile(File(it)) })
                .setExtras(extras)
                .build(),
        )
        .build()
}
