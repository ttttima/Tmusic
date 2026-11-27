package com.ttttima.tmusic.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.ttttima.tmusic.playback.PlaybackController
import com.ttttima.tmusic.ui.common.formatDuration
import com.ttttima.tmusic.ui.components.Eyebrow
import com.ttttima.tmusic.ui.components.Gutter
import com.ttttima.tmusic.ui.components.PlayButton
import com.ttttima.tmusic.ui.components.Reveal
import com.ttttima.tmusic.ui.components.RevealStaggerMillis
import com.ttttima.tmusic.ui.components.TmusicIconButton
import com.ttttima.tmusic.ui.components.TmusicIcons
import com.ttttima.tmusic.ui.components.TmusicSlider
import com.ttttima.tmusic.ui.components.TrackCover
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType
import kotlinx.coroutines.delay

/**
 * Now Playing (spec section 8): large cover, title, artist, seek bar with mono timestamps,
 * previous / play-pause / next, shuffle and repeat. [extraControls] holds per-track Speed and
 * Equalizer buttons (Phase 6).
 */
@Composable
fun NowPlayingScreen(
    controller: PlaybackController,
    onClose: () -> Unit,
    extraControls: @Composable () -> Unit = {},
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val current = state.current

    // Leave when the queue is cleared (e.g. the playing track was deleted).
    LaunchedEffect(current == null) { if (current == null) onClose() }
    if (current == null) return

    var position by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(current.trackId, state.isPlaying) {
        while (true) {
            if (dragging == null) position = controller.positionMs()
            if (!state.isPlaying) break
            delay(250)
        }
    }
    val duration = state.durationMs.coerceAtLeast(1)
    val shown = dragging?.toLong() ?: position

    Box(Modifier.fillMaxSize().background(TmusicColors.Background)) {
    CoverBackdrop(current.coverPath)
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Gutter),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TmusicIconButton(TmusicIcons.ChevronDown, "Close player", onClick = onClose, modifier = Modifier.padding(start = 0.dp))
            Spacer(Modifier.weight(1f))
            // Secondary rather than tertiary grey: it sits on the blurred art, not the flat page.
            Eyebrow(
                current.playlistName?.let { "Playing from $it" } ?: "Playing from Library",
                color = TmusicColors.TextSecondary,
            )
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.padding(24.dp))
        }

        Spacer(Modifier.height(24.dp))
        Reveal {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                TrackCover(current.coverPath, size = maxWidth, shape = RoundedCornerShape(12.dp))
            }
        }

        Spacer(Modifier.height(28.dp))
        Reveal(delayMillis = RevealStaggerMillis) {
            Column {
                Text(
                    current.title, style = TmusicType.ScreenTitle.copy(fontSize = TmusicType.SectionHeading.fontSize * 1.2f),
                    color = TmusicColors.TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    current.artist, style = TmusicType.Body, color = TmusicColors.TextSecondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(20.dp))
                TmusicSlider(
                    value = shown.toFloat().coerceIn(0f, duration.toFloat()),
                    onValueChange = { dragging = it },
                    onValueChangeFinished = {
                        dragging?.let { controller.seekTo(it.toLong()); position = it.toLong() }
                        dragging = null
                    },
                    contentDescription = "Seek",
                    valueRange = 0f..duration.toFloat(),
                )
                Row(Modifier.fillMaxWidth()) {
                    Text(formatDuration(shown), style = TmusicType.Mono, color = TmusicColors.TextSecondary)
                    Spacer(Modifier.weight(1f))
                    Text(formatDuration(state.durationMs), style = TmusicType.Mono, color = TmusicColors.TextSecondary)
                }

                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TmusicIconButton(
                        TmusicIcons.Shuffle,
                        if (state.shuffle) "Shuffle on" else "Shuffle off",
                        onClick = controller::toggleShuffle,
                        active = state.shuffle,
                    )
                    TmusicIconButton(TmusicIcons.Previous, "Previous", onClick = controller::previous, iconSize = 24.dp, active = true)
                    PlayButton(state.isPlaying, onClick = controller::togglePlayPause, size = 64.dp)
                    TmusicIconButton(TmusicIcons.Next, "Next", onClick = controller::next, iconSize = 24.dp, active = true)
                    Box(contentAlignment = Alignment.Center) {
                        TmusicIconButton(
                            TmusicIcons.Repeat,
                            when (state.repeatMode) {
                                Player.REPEAT_MODE_ALL -> "Repeat all"
                                Player.REPEAT_MODE_ONE -> "Repeat one"
                                else -> "Repeat off"
                            },
                            onClick = controller::cycleRepeat,
                            active = state.repeatMode != Player.REPEAT_MODE_OFF,
                        )
                        if (state.repeatMode == Player.REPEAT_MODE_ONE) {
                            Text(
                                "1", style = TmusicType.MonoSmall, color = TmusicColors.TextPrimary,
                                modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
                extraControls()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    }
}

/**
 * Frosted backdrop: the cover art blown up and heavily blurred behind everything, under a dark
 * gradient so text stays readable. Blur needs Android 12+; older versions just get the dim art.
 */
@Composable
private fun CoverBackdrop(coverPath: String?) {
    if (coverPath == null) return
    Box(Modifier.fillMaxSize()) {
        coil3.compose.AsyncImage(
            model = java.io.File(coverPath),
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { scaleX = 1.3f; scaleY = 1.3f } // hide the blur's soft edges
                .blur(64.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Rectangle)
                .graphicsLayer { alpha = 0.9f },
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        // Darker at the top (eyebrow) and bottom (controls), lighter behind the art.
                        0f to TmusicColors.Background.copy(alpha = 0.6f),
                        0.3f to TmusicColors.Background.copy(alpha = 0.3f),
                        0.6f to TmusicColors.Background.copy(alpha = 0.55f),
                        1f to TmusicColors.Background.copy(alpha = 0.88f),
                    ),
                ),
        )
    }
}
