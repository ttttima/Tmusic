package com.ttttima.tmusic.ui.tracks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ttttima.tmusic.appViewModelFactory
import com.ttttima.tmusic.data.LibraryRepository
import com.ttttima.tmusic.data.db.Playlist
import com.ttttima.tmusic.data.db.Track
import com.ttttima.tmusic.playback.EqDeviceInfo
import com.ttttima.tmusic.playback.MaxSpeed
import com.ttttima.tmusic.playback.MinSpeed
import com.ttttima.tmusic.playback.PlaybackController
import com.ttttima.tmusic.playback.SpeedStep
import com.ttttima.tmusic.playback.clampSpeed
import com.ttttima.tmusic.playback.encodeBands
import com.ttttima.tmusic.playback.parseBands
import com.ttttima.tmusic.ui.components.PrimaryButton
import com.ttttima.tmusic.ui.components.SecondaryButton
import com.ttttima.tmusic.ui.components.TertiaryButton
import com.ttttima.tmusic.ui.components.TmusicIcons
import com.ttttima.tmusic.ui.components.TmusicSheet
import com.ttttima.tmusic.ui.components.TmusicSlider
import com.ttttima.tmusic.ui.components.TmusicSwitch
import com.ttttima.tmusic.ui.components.TmusicVerticalSlider
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Speed and equalizer edits. Writes are debounced (~120 ms) so dragging a slider doesn't flood
 * Room; PlaybackService observes the same rows, so changes are heard live.
 */
class AudioSettingsViewModel(
    private val library: LibraryRepository,
    private val playback: PlaybackController,
    val eqInfo: StateFlow<EqDeviceInfo?>,
) : ViewModel() {
    private val trackWrites = MutableStateFlow<Track?>(null)
    private val playlistWrites = MutableStateFlow<Playlist?>(null)

    init {
        viewModelScope.launch {
            trackWrites.filterNotNull().collectLatest { delay(WRITE_DEBOUNCE_MS); library.updateTrack(it) }
        }
        viewModelScope.launch {
            playlistWrites.filterNotNull().collectLatest { delay(WRITE_DEBOUNCE_MS); library.updatePlaylist(it) }
        }
    }

    fun track(id: Long): Flow<Track?> = library.observeTrack(id)
    fun playlist(id: Long?): Flow<Playlist?> = if (id == null) flowOf(null) else library.observePlaylist(id)
    val playerState = playback.state

    fun saveTrack(track: Track) { trackWrites.value = track }
    fun savePlaylist(playlist: Playlist) { playlistWrites.value = playlist }

    /** The device EQ layout is published by the playback service, so make sure it is running. */
    fun ensureService() {
        viewModelScope.launch { runCatching { playback.connect() } }
    }

    companion object {
        private const val WRITE_DEBOUNCE_MS = 120L
        val Factory = appViewModelFactory {
            AudioSettingsViewModel(it.library, it.playback, it.equalizerInfo)
        }
    }
}

private fun speedLabel(speed: Float) = String.format(Locale.US, "%.2f×", speed)

/** Spec section 8 Speed sheet. Changes apply live and save to the track. */
@Composable
fun SpeedSheet(
    trackId: Long,
    onDismiss: () -> Unit,
    vm: AudioSettingsViewModel = viewModel(factory = AudioSettingsViewModel.Factory),
) {
    val track by remember(trackId) { vm.track(trackId) }.collectAsStateWithLifecycle(null)
    val t = track ?: return
    var speed by remember(t.id) { mutableFloatStateOf(t.speed) }
    var follows by remember(t.id) { mutableStateOf(t.pitchFollowsSpeed) }
    fun push() = vm.saveTrack(t.copy(speed = clampSpeed(speed), pitchFollowsSpeed = follows))

    TmusicSheet(onDismiss = onDismiss, title = "Speed") {
        Text(t.title, style = TmusicType.Label, color = TmusicColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(16.dp))
        Text(speedLabel(speed), style = TmusicType.MonoLarge, color = TmusicColors.TextPrimary)
        Spacer(Modifier.height(8.dp))
        TmusicSlider(
            value = speed,
            onValueChange = { speed = it; push() },
            contentDescription = "Playback speed",
            valueRange = MinSpeed..MaxSpeed,
            step = SpeedStep,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.75f, 1f, 1.25f, 1.5f).forEach { preset ->
                val selected = abs(speed - preset) < 0.001f
                val label = speedLabel(preset)
                if (selected) PrimaryButton(label, onClick = {})
                else SecondaryButton(label, onClick = { speed = preset; push() })
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Pitch follows speed", style = TmusicType.Body, color = TmusicColors.TextPrimary)
                Text(
                    if (follows) "Sped-up sound: faster is higher." else "Natural pitch at any speed.",
                    style = TmusicType.Label, color = TmusicColors.TextSecondary,
                )
            }
            TmusicSwitch(follows, { follows = it; push() }, "Pitch follows speed")
        }
        Spacer(Modifier.height(8.dp))
        TertiaryButton(
            "Reset", onClick = { speed = 1f; follows = true; push() },
            modifier = Modifier.align(Alignment.End),
        )
    }
}

sealed interface EqTarget {
    data class ForTrack(val trackId: Long) : EqTarget
    data class ForPlaylist(val playlistId: Long) : EqTarget
}

/** Spec section 8 Equalizer sheet, shared by tracks and playlists. */
@Composable
fun EqualizerSheet(
    target: EqTarget,
    onDismiss: () -> Unit,
    vm: AudioSettingsViewModel = viewModel(factory = AudioSettingsViewModel.Factory),
) {
    LaunchedEffect(Unit) { vm.ensureService() }
    val info by vm.eqInfo.collectAsStateWithLifecycle()
    val player by vm.playerState.collectAsStateWithLifecycle()

    val trackId = (target as? EqTarget.ForTrack)?.trackId
    val playlistId = (target as? EqTarget.ForPlaylist)?.playlistId
    val track by remember(trackId) { if (trackId != null) vm.track(trackId) else flowOf(null) }
        .collectAsStateWithLifecycle(null)
    val playlist by remember(playlistId) { vm.playlist(playlistId) }.collectAsStateWithLifecycle(null)

    // Track EQ is overridden while this track plays from a playlist whose EQ is on.
    val contextId = player.current?.takeIf { it.trackId == trackId }?.playlistId
    val context by remember(contextId) { vm.playlist(contextId) }.collectAsStateWithLifecycle(null)
    val overriddenBy = context?.takeIf { it.eqEnabled }?.name

    val savedEnabled = track?.eqEnabled ?: playlist?.eqEnabled
    val savedBands = track?.eqBands ?: playlist?.eqBands
    val title = when (target) {
        is EqTarget.ForTrack -> track?.title
        is EqTarget.ForPlaylist -> playlist?.name
    }
    val device = info
    if (savedEnabled == null || savedBands == null) return

    var enabled by remember(target) { mutableStateOf(savedEnabled) }
    val bands = remember(target, device?.centerFreqsHz?.size) {
        val count = device?.centerFreqsHz?.size ?: 0
        val parsed = parseBands(savedBands)
        mutableStateListOf<Int>().apply { addAll(if (parsed.size == count) parsed else List(count) { 0 }) }
    }
    fun push() {
        val encoded = encodeBands(bands.toList())
        track?.let { vm.saveTrack(it.copy(eqEnabled = enabled, eqBands = encoded)) }
        playlist?.let { vm.savePlaylist(it.copy(eqEnabled = enabled, eqBands = encoded)) }
    }

    TmusicSheet(onDismiss = onDismiss, title = "Equalizer") {
        if (title != null) {
            Text(title, style = TmusicType.Label, color = TmusicColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(12.dp))
        }
        if (overriddenBy != null) {
            Text(
                "Overridden by playlist $overriddenBy while it plays from there.",
                style = TmusicType.Label, color = TmusicColors.TextPrimary,
            )
            Spacer(Modifier.height(12.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (target is EqTarget.ForPlaylist) "Use for this playlist" else "Use for this track",
                style = TmusicType.Body, color = TmusicColors.TextPrimary, modifier = Modifier.weight(1f),
            )
            TmusicSwitch(enabled, { enabled = it; push() }, "Equalizer on")
        }
        Spacer(Modifier.height(16.dp))

        when {
            device == null -> Text("Loading…", style = TmusicType.Body, color = TmusicColors.TextSecondary)
            !device.available -> Text(
                "Equalizer isn't available on this device.",
                style = TmusicType.Body, color = TmusicColors.TextSecondary,
            )
            else -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    device.centerFreqsHz.forEachIndexed { i, hz ->
                        val level = bands.getOrElse(i) { 0 }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                String.format(Locale.US, "%+.0f", level / 100f),
                                style = TmusicType.MonoSmall,
                                color = if (enabled) TmusicColors.TextSecondary else TmusicColors.TextTertiary,
                            )
                            Spacer(Modifier.height(4.dp))
                            TmusicVerticalSlider(
                                value = level.toFloat(),
                                onValueChange = {
                                    if (i < bands.size) bands[i] = it.roundToInt()
                                    enabled = true // moving a band turns the EQ on
                                    push()
                                },
                                contentDescription = "${freqLabel(hz)} hertz band",
                                modifier = Modifier.height(180.dp),
                                valueRange = device.minMillibels.toFloat()..device.maxMillibels.toFloat(),
                                step = 100f,
                                activeFrom = 0f,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(freqLabel(hz), style = TmusicType.MonoSmall, color = TmusicColors.TextTertiary)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TertiaryButton(
                    "Reset to flat",
                    onClick = { for (i in bands.indices) bands[i] = 0; push() },
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}

private fun freqLabel(hz: Int): String = when {
    hz >= 1000 -> {
        val k = hz / 1000f
        if (k >= 10f || k == k.roundToInt().toFloat()) "${k.roundToInt()}k" else String.format(Locale.US, "%.1fk", k)
    }
    else -> hz.toString()
}

/** Speed and Equalizer quick controls on Now Playing for the current track. */
@Composable
fun NowPlayingAudioControls(vm: AudioSettingsViewModel = viewModel(factory = AudioSettingsViewModel.Factory)) {
    val player by vm.playerState.collectAsStateWithLifecycle()
    val current = player.current ?: return
    val track by remember(current.trackId) { vm.track(current.trackId) }.collectAsStateWithLifecycle(null)
    val context by remember(current.playlistId) { vm.playlist(current.playlistId) }.collectAsStateWithLifecycle(null)
    var sheet by remember { mutableIntStateOf(0) } // 0 none, 1 speed, 2 eq
    val t = track ?: return

    val eqLabel = when {
        context?.eqEnabled == true -> "EQ · playlist"
        t.eqEnabled -> "EQ on"
        else -> "Equalizer"
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        SecondaryButton(speedLabel(t.speed), onClick = { sheet = 1 }, icon = TmusicIcons.Speed)
        Spacer(Modifier.width(8.dp))
        SecondaryButton(eqLabel, onClick = { sheet = 2 }, icon = TmusicIcons.Equalizer)
    }
    when (sheet) {
        1 -> SpeedSheet(t.id, onDismiss = { sheet = 0 }, vm = vm)
        2 -> EqualizerSheet(EqTarget.ForTrack(t.id), onDismiss = { sheet = 0 }, vm = vm)
    }
}
