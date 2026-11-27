package com.ttttima.tmusic.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ttttima.tmusic.playback.PlaybackController
import com.ttttima.tmusic.playback.PlayerUiState
import com.ttttima.tmusic.ui.components.ProgressLine
import com.ttttima.tmusic.ui.components.TmusicIconButton
import com.ttttima.tmusic.ui.components.TmusicIcons
import com.ttttima.tmusic.ui.components.TrackCover
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType
import kotlinx.coroutines.delay

private val PanelShape = RoundedCornerShape(12.dp)

/**
 * Floating Surface panel above the bottom bar (spec section 7): cover, title, play/pause, and a
 * 1dp progress line along its top edge. Tap opens Now Playing.
 */
@Composable
fun MiniPlayer(
    state: PlayerUiState,
    controller: PlaybackController,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = state.current ?: return
    var position by remember { mutableLongStateOf(0L) }
    LaunchedEffect(current.trackId, state.isPlaying) {
        while (true) {
            position = controller.positionMs()
            if (!state.isPlaying) break
            delay(500)
        }
    }
    val fraction = if (state.durationMs > 0) position.toFloat() / state.durationMs else 0f

    Box(
        modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(PanelShape)
            .background(TmusicColors.Surface)
            .border(1.dp, TmusicColors.Border, PanelShape)
            .clickable(role = Role.Button, onClickLabel = "Open player", onClick = onOpen),
    ) {
        Column {
            ProgressLine(fraction, Modifier.padding(horizontal = 12.dp))
            Row(
                Modifier.fillMaxWidth().height(60.dp).padding(start = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackCover(current.coverPath, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        current.title, style = TmusicType.RowTitle, color = TmusicColors.TextPrimary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        current.artist, style = TmusicType.Label, color = TmusicColors.TextSecondary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                TmusicIconButton(
                    if (state.isPlaying) TmusicIcons.Pause else TmusicIcons.Play,
                    if (state.isPlaying) "Pause" else "Play",
                    onClick = controller::togglePlayPause,
                    active = true,
                )
            }
        }
    }
}
