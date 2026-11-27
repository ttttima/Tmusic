package com.ttttima.tmusic.playback

import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec 6.3: all four playlist/track combinations plus the no-context case. */
class AudioSettingsTest {
    private val trackBands = listOf(100, 200, 300, 400, 500)
    private val playlistBands = listOf(-100, -200, -300, -400, -500)
    private fun track(on: Boolean) = EqConfig(on, trackBands)
    private fun playlist(on: Boolean) = EqConfig(on, playlistBands)

    @Test fun playlistOn_trackOn_playlistWins() =
        assertEquals(EffectiveEq(EqSource.Playlist, playlistBands), effectiveEq(track(true), playlist(true)))

    @Test fun playlistOn_trackOff_playlistWins() =
        assertEquals(EffectiveEq(EqSource.Playlist, playlistBands), effectiveEq(track(false), playlist(true)))

    @Test fun playlistOff_trackOn_trackWins() =
        assertEquals(EffectiveEq(EqSource.Track, trackBands), effectiveEq(track(true), playlist(false)))

    @Test fun playlistOff_trackOff_flat() =
        assertEquals(FlatEq, effectiveEq(track(false), playlist(false)))

    @Test fun noContext_trackOn_trackWins() =
        assertEquals(EffectiveEq(EqSource.Track, trackBands), effectiveEq(track(true), null))

    @Test fun noContext_trackOff_flat() =
        assertEquals(FlatEq, effectiveEq(track(false), null))

    @Test fun bandsFor_matchingLength() =
        assertEquals(trackBands, bandsFor(EffectiveEq(EqSource.Track, trackBands), 5))

    @Test fun bandsFor_wrongLength_isFlat() =
        assertEquals(List(10) { 0 }, bandsFor(EffectiveEq(EqSource.Track, trackBands), 10))

    @Test fun bandsFor_flat() = assertEquals(List(5) { 0 }, bandsFor(FlatEq, 5))

    @Test fun pitch() {
        assertEquals(1.25f, pitchFor(1.25f, pitchFollowsSpeed = true))
        assertEquals(1f, pitchFor(1.25f, pitchFollowsSpeed = false))
    }

    @Test fun speedClamp() {
        assertEquals(0.5f, clampSpeed(0.1f))
        assertEquals(2f, clampSpeed(3f))
        assertEquals(1.3f, clampSpeed(1.3f))
    }

    @Test fun bandsRoundTrip() {
        assertEquals(listOf(300, 0, -200), parseBands(encodeBands(listOf(300, 0, -200))))
        assertEquals(emptyList<Int>(), parseBands("[]"))
        assertEquals(emptyList<Int>(), parseBands(null))
        assertEquals(listOf(1, 3), parseBands("[1, x, 3]"))
    }
}
