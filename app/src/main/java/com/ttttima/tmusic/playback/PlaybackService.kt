package com.ttttima.tmusic.playback

import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.Equalizer
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.ttttima.tmusic.MainActivity
import com.ttttima.tmusic.appContainer
import com.ttttima.tmusic.data.db.Playlist
import com.ttttima.tmusic.data.db.Track
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/** What the device's equalizer can do; the EQ sheet draws one slider per band. */
data class EqDeviceInfo(
    val available: Boolean,
    val centerFreqsHz: List<Int> = emptyList(),
    val minMillibels: Int = -1500,
    val maxMillibels: Int = 1500,
)

/**
 * Owns the single ExoPlayer (spec 6.3). The UI talks to it through a MediaController, so playback
 * keeps going with the app in the background, and lock-screen/notification controls come from
 * Media3's default notification. Also applies per-track speed/pitch and the effective equalizer
 * (playlist EQ overrides track EQ), re-evaluated on every track change and every settings edit.
 */
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private var equalizer: Equalizer? = null
    private val scope = MainScope()
    private val currentTrackId = MutableStateFlow<Long?>(null)
    private val currentPlaylistId = MutableStateFlow<Long?>(null)
    private var lastApplied: Pair<Track, Playlist?>? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true) // headphones unplugged -> pause
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val extras = mediaItem?.mediaMetadata?.extras
                val playlistId = extras?.getLong(PlaybackController.EXTRA_PLAYLIST_ID, -1L)?.takeIf { it >= 0 }
                currentTrackId.value = mediaItem?.mediaId?.toLongOrNull()
                currentPlaylistId.value = playlistId
                Log.i(
                    TAG,
                    "Now playing track=${mediaItem?.mediaId} context=${playlistId ?: -1} " +
                        "(${extras?.getString(PlaybackController.EXTRA_PLAYLIST_NAME) ?: "Library"})",
                )
            }

            /** A missing or unreadable file shouldn't stop the whole queue: skip to the next one. */
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                Log.w(TAG, "Playback error on ${player.currentMediaItem?.mediaId}: ${error.errorCodeName}", error)
                if (player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    player.prepare()
                    player.play()
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachEqualizer(audioSessionId)
                lastApplied?.let { (t, p) -> applySettings(t, p) }
            }
        })
        attachEqualizer(player.audioSessionId)

        val library = appContainer.library
        scope.launch {
            combine(
                currentTrackId.flatMapLatest { id -> if (id == null) flowOf(null) else library.observeTrack(id) },
                currentPlaylistId.flatMapLatest { id -> if (id == null) flowOf(null) else library.observePlaylist(id) },
            ) { track, playlist -> track to playlist }
                .collect { (track, playlist) -> if (track != null) applySettings(track, playlist) }
        }

        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .setCallback(object : MediaSession.Callback {
                // Items sent from a controller arrive without their local URI; restore it from
                // the request metadata we set in PlaybackController.
                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>,
                ): ListenableFuture<MutableList<MediaItem>> =
                    Futures.immediateFuture(
                        mediaItems.map { item ->
                            val uri = item.requestMetadata.mediaUri
                            if (uri != null) item.buildUpon().setUri(uri).build() else item
                        }.toMutableList(),
                    )
            })
            .build()
    }

    /** Speed/pitch always come from the track; the equalizer follows [effectiveEq]. */
    private fun applySettings(track: Track, playlist: Playlist?) {
        lastApplied = track to playlist
        val player = session?.player ?: return
        val speed = clampSpeed(track.speed)
        player.playbackParameters = PlaybackParameters(speed, pitchFor(speed, track.pitchFollowsSpeed))

        val eq = equalizer ?: return
        val effective = effectiveEq(
            EqConfig(track.eqEnabled, parseBands(track.eqBands)),
            playlist?.let { EqConfig(it.eqEnabled, parseBands(it.eqBands)) },
        )
        try {
            val count = eq.numberOfBands.toInt()
            val (min, max) = eq.bandLevelRange.let { it[0].toInt() to it[1].toInt() }
            bandsFor(effective, count).forEachIndexed { band, level ->
                eq.setBandLevel(band.toShort(), level.coerceIn(min, max).toShort())
            }
            eq.enabled = effective.source != EqSource.Flat
            Log.i(TAG, "Applied speed=$speed pitch=${pitchFor(speed, track.pitchFollowsSpeed)} eq=${effective.source} ${effective.bands}")
        } catch (e: RuntimeException) {
            Log.w(TAG, "Equalizer update failed", e)
        }
    }

    /**
     * Creates the platform equalizer on the player's audio session. Some devices refuse; then we
     * keep playing without EQ and tell the UI it isn't available.
     */
    private fun attachEqualizer(audioSessionId: Int) {
        equalizer?.release()
        equalizer = null
        val info = appContainer.equalizerInfo
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) {
            info.value = EqDeviceInfo(available = false)
            return
        }
        try {
            val eq = Equalizer(0, audioSessionId)
            val range = eq.bandLevelRange
            info.value = EqDeviceInfo(
                available = true,
                centerFreqsHz = (0 until eq.numberOfBands).map { eq.getCenterFreq(it.toShort()) / 1000 },
                minMillibels = range[0].toInt(),
                maxMillibels = range[1].toInt(),
            )
            equalizer = eq
        } catch (e: Exception) {
            Log.w(TAG, "Equalizer unavailable on this device", e)
            info.value = EqDeviceInfo(available = false)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Swiping the app away stops the service only if nothing is playing. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        // Leaking the effect would break audio effects for other apps.
        equalizer?.release()
        equalizer = null
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    companion object {
        const val TAG = "TmusicPlayback"
    }
}
