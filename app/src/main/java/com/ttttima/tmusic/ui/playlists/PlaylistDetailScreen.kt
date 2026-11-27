package com.ttttima.tmusic.ui.playlists

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import com.ttttima.tmusic.appContainer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ttttima.tmusic.appViewModelFactory
import com.ttttima.tmusic.data.LibraryRepository
import com.ttttima.tmusic.data.db.Track
import com.ttttima.tmusic.ui.common.countAndTotal
import com.ttttima.tmusic.ui.common.formatDuration
import com.ttttima.tmusic.ui.components.ConfirmDialog
import com.ttttima.tmusic.ui.components.Gutter
import com.ttttima.tmusic.ui.components.PrimaryButton
import com.ttttima.tmusic.ui.components.PressMillis
import com.ttttima.tmusic.ui.components.SecondaryButton
import com.ttttima.tmusic.ui.components.SheetAction
import com.ttttima.tmusic.ui.components.TextInputDialog
import com.ttttima.tmusic.ui.components.TmusicIconButton
import com.ttttima.tmusic.ui.components.TmusicIcons
import com.ttttima.tmusic.ui.components.TmusicScreen
import com.ttttima.tmusic.ui.components.TmusicSheet
import com.ttttima.tmusic.ui.components.TrackRow
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType
import com.ttttima.tmusic.ui.tracks.TrackActionsHost
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

class PlaylistDetailViewModel(
    savedState: SavedStateHandle,
    private val library: LibraryRepository,
) : ViewModel() {
    val playlistId: Long = checkNotNull(savedState.get<Long>("id"))

    val playlist = library.observePlaylist(playlistId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** null until loaded. */
    val tracks = library.observePlaylistTracks(playlistId)
        .stateIn<List<Track>?>(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun rename(name: String) {
        viewModelScope.launch { library.renamePlaylist(playlistId, name) }
    }

    fun delete() {
        viewModelScope.launch { library.deletePlaylist(playlistId) }
    }

    fun reorder(orderedTrackIds: List<Long>) {
        viewModelScope.launch { library.reorderPlaylist(playlistId, orderedTrackIds) }
    }

    companion object {
        val Factory = appViewModelFactory { PlaylistDetailViewModel(createSavedStateHandle(), it.library) }
    }
}

private enum class Dialog { None, Menu, Rename, Delete, Equalizer }

@Composable
fun PlaylistDetailScreen(
    onBack: () -> Unit,
    vm: PlaylistDetailViewModel = viewModel(factory = PlaylistDetailViewModel.Factory),
) {
    val playlist by vm.playlist.collectAsStateWithLifecycle()
    val tracks by vm.tracks.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf(Dialog.None) }
    var actionsFor by remember { mutableStateOf<Track?>(null) }
    val haptics = LocalHapticFeedback.current
    val playback = LocalContext.current.appContainer.playback
    val nowPlayingId = playback.state.collectAsStateWithLifecycle().value.current?.trackId

    // Local copy so drags feel instant; written back to Room when the drag ends.
    var items by remember { mutableStateOf<List<Track>>(emptyList()) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(tracks) { if (!dragging) tracks?.let { items = it } }

    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        items = items.toMutableList().apply { add(to.index, removeAt(from.index)) }
        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }

    val current = playlist
    TmusicScreen(
        title = current?.name ?: "",
        eyebrow = "Playlist",
        supporting = tracks?.let { list ->
            countAndTotal(list.size, list.sumOf { it.durationMs }) + if (current?.eqEnabled == true) "  ·  EQ" else ""
        },
        onTitleClick = { dialog = Dialog.Rename },
        onBack = onBack,
        actions = { TmusicIconButton(TmusicIcons.More, "Playlist options", onClick = { dialog = Dialog.Menu }) },
    ) {
        Row(
            Modifier.padding(horizontal = Gutter - 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val canPlay = items.isNotEmpty()
            PrimaryButton("Play", onClick = { playback.play(items, 0, current) }, icon = TmusicIcons.Play, enabled = canPlay)
            SecondaryButton(
                "Shuffle", onClick = { playback.play(items, 0, current, shuffle = true) },
                icon = TmusicIcons.Shuffle, enabled = canPlay,
            )
        }
        Spacer(Modifier.height(12.dp))

        if (tracks?.isEmpty() == true) {
            Text(
                "Add tracks from your Library with … → Add to playlist.",
                style = TmusicType.Body,
                color = TmusicColors.TextSecondary,
                modifier = Modifier.padding(horizontal = Gutter, vertical = 8.dp),
            )
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = 24.dp + com.ttttima.tmusic.ui.components.LocalBottomChromeHeight.current),
        ) {
            items(items, key = { it.id }) { track ->
                ReorderableItem(reorderState, key = track.id) { isDragging ->
                    val bg by animateColorAsState(
                        // Transparent at rest so the row's glass shows; a light wash while dragged.
                        if (isDragging) TmusicColors.GlassButton else androidx.compose.ui.graphics.Color.Transparent,
                        tween(PressMillis), label = "dragBg",
                    )
                    TrackRow(
                        title = track.title,
                        artist = track.artist,
                        duration = formatDuration(track.durationMs),
                        cover = { com.ttttima.tmusic.ui.components.TrackCover(track.coverPath) },
                        modifier = Modifier.background(bg),
                        showDivider = !isDragging,
                        active = track.id == nowPlayingId,
                        onClick = { playback.play(items, items.indexOf(track), current) },
                        onLongClick = { actionsFor = track },
                        trailing = {
                            Row {
                                TmusicIconButton(TmusicIcons.More, "More options for ${track.title}", onClick = { actionsFor = track })
                                TmusicIconButton(
                                    TmusicIcons.DragHandle,
                                    "Reorder ${track.title}",
                                    onClick = {},
                                    modifier = Modifier.draggableHandle(
                                        onDragStarted = {
                                            dragging = true
                                            haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                        },
                                        onDragStopped = {
                                            dragging = false
                                            vm.reorder(items.map { it.id })
                                            haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                        },
                                    ),
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    TrackActionsHost(track = actionsFor, onDismiss = { actionsFor = null }, fromPlaylist = current)

    when (dialog) {
        Dialog.None -> Unit
        Dialog.Menu -> TmusicSheet(onDismiss = { dialog = Dialog.None }, title = current?.name) {
            SheetAction("Rename", TmusicIcons.Edit, onClick = { dialog = Dialog.Rename })
            SheetAction("Equalizer", TmusicIcons.Equalizer, onClick = { dialog = Dialog.Equalizer })
            SheetAction("Delete playlist", TmusicIcons.Trash, onClick = { dialog = Dialog.Delete })
        }
        Dialog.Equalizer -> com.ttttima.tmusic.ui.tracks.EqualizerSheet(
            com.ttttima.tmusic.ui.tracks.EqTarget.ForPlaylist(vm.playlistId),
            onDismiss = { dialog = Dialog.None },
        )
        Dialog.Rename -> TextInputDialog(
            title = "Rename playlist",
            label = "Name",
            initial = current?.name ?: "",
            confirmLabel = "Save",
            onDismiss = { dialog = Dialog.None },
            onConfirm = { vm.rename(it); dialog = Dialog.None },
        )
        Dialog.Delete -> ConfirmDialog(
            title = "Delete playlist?",
            message = "“${current?.name}” will be removed. The tracks stay in your Library.",
            confirmLabel = "Delete",
            onDismiss = { dialog = Dialog.None },
            onConfirm = { vm.delete(); dialog = Dialog.None; onBack() },
        )
    }
}
