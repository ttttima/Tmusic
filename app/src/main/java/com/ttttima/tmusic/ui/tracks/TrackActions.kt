package com.ttttima.tmusic.ui.tracks

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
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
import com.ttttima.tmusic.ui.common.tracksLabel
import com.ttttima.tmusic.ui.components.ConfirmDialog
import com.ttttima.tmusic.ui.components.LabelledField
import com.ttttima.tmusic.ui.components.PrimaryButton
import com.ttttima.tmusic.ui.components.SheetAction
import com.ttttima.tmusic.ui.components.TextInputDialog
import com.ttttima.tmusic.ui.components.TmusicDialog
import com.ttttima.tmusic.ui.components.TmusicIcon
import com.ttttima.tmusic.ui.components.TmusicIcons
import com.ttttima.tmusic.ui.components.TmusicSheet
import com.ttttima.tmusic.ui.components.glassTile
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Shared by Library and Playlist detail: everything the track overflow menu can do. */
class TrackActionsViewModel(
    private val library: LibraryRepository,
    private val playback: com.ttttima.tmusic.playback.PlaybackController,
) : ViewModel() {
    val playlists = library.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun playlistIdsContaining(trackId: Long) = library.observePlaylistIdsContaining(trackId)

    fun rename(id: Long, title: String, artist: String) {
        viewModelScope.launch { library.renameTrack(id, title, artist) }
        // Keep the queue (mini player, lock screen) in step with the new name.
        playback.updateTrackMetadata(id, title.trim(), artist.trim())
    }

    fun delete(track: Track) {
        // Take it out of the queue first so the player never points at a deleted file.
        playback.removeTrack(track.id)
        viewModelScope.launch { library.deleteTrack(track) }
    }

    fun setInPlaylist(playlistId: Long, trackId: Long, include: Boolean) {
        viewModelScope.launch {
            if (include) library.addToPlaylist(playlistId, trackId) else library.removeFromPlaylist(playlistId, trackId)
        }
    }

    fun createPlaylistAndAdd(name: String, trackId: Long) {
        viewModelScope.launch {
            val id = library.createPlaylist(name)
            library.addToPlaylist(id, trackId)
        }
    }

    fun removeFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch { library.removeFromPlaylist(playlistId, trackId) }
    }

    companion object {
        val Factory = appViewModelFactory { TrackActionsViewModel(it.library, it.playback) }
    }
}

private enum class Mode { Menu, Rename, AddToPlaylist, NewPlaylist, ConfirmDelete, Speed, Equalizer }

/**
 * Shows the overflow menu for [track] and whatever it leads to (rename dialog, add-to-playlist
 * sheet, delete confirmation). Pass `fromPlaylist` to offer "Remove from <playlist>".
 * Nothing is shown while [track] is null.
 */
@Composable
fun TrackActionsHost(
    track: Track?,
    onDismiss: () -> Unit,
    fromPlaylist: Playlist? = null,
    vm: TrackActionsViewModel = viewModel(factory = TrackActionsViewModel.Factory),
) {
    if (track == null) return
    var mode by remember(track.id) { mutableStateOf(Mode.Menu) }
    val context = LocalContext.current

    when (mode) {
        Mode.Menu -> TmusicSheet(onDismiss = onDismiss, title = track.title) {
            SheetAction("Rename", TmusicIcons.Edit, onClick = { mode = Mode.Rename })
            SheetAction("Add to playlist", TmusicIcons.Playlists, onClick = { mode = Mode.AddToPlaylist })
            SheetAction("Speed", TmusicIcons.Speed, onClick = { mode = Mode.Speed })
            SheetAction("Equalizer", TmusicIcons.Equalizer, onClick = { mode = Mode.Equalizer })
            if (fromPlaylist != null) {
                SheetAction("Remove from ${fromPlaylist.name}", TmusicIcons.Close, onClick = {
                    vm.removeFromPlaylist(fromPlaylist.id, track.id)
                    onDismiss()
                })
            }
            if (track.sourceUrl.startsWith("http")) {
                SheetAction("Open in TikTok", TmusicIcons.Link, onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(track.sourceUrl)))
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
                    }
                    onDismiss()
                })
            }
            SheetAction("Delete", TmusicIcons.Trash, onClick = { mode = Mode.ConfirmDelete })
        }

        Mode.Rename -> RenameTrackDialog(
            track = track,
            onDismiss = onDismiss,
            onConfirm = { title, artist -> vm.rename(track.id, title, artist); onDismiss() },
        )

        Mode.AddToPlaylist -> AddToPlaylistSheet(
            track = track,
            vm = vm,
            onNewPlaylist = { mode = Mode.NewPlaylist },
            onDismiss = onDismiss,
        )

        Mode.NewPlaylist -> TextInputDialog(
            title = "New playlist",
            label = "Name",
            initial = "",
            confirmLabel = "Create and add",
            onDismiss = onDismiss,
            onConfirm = { name -> vm.createPlaylistAndAdd(name, track.id); onDismiss() },
        )

        Mode.Speed -> SpeedSheet(trackId = track.id, onDismiss = onDismiss)

        Mode.Equalizer -> EqualizerSheet(EqTarget.ForTrack(track.id), onDismiss = onDismiss)

        Mode.ConfirmDelete -> ConfirmDialog(
            title = "Delete track?",
            message = "“${track.title}” and its audio file will be removed from this phone and from every playlist.",
            confirmLabel = "Delete",
            onDismiss = onDismiss,
            onConfirm = { vm.delete(track); onDismiss() },
        )
    }
}

@Composable
private fun RenameTrackDialog(
    track: Track,
    onDismiss: () -> Unit,
    onConfirm: (title: String, artist: String) -> Unit,
) {
    var title by remember { mutableStateOf(TextFieldValue(track.title, TextRange(0, track.title.length))) }
    var artist by remember { mutableStateOf(TextFieldValue(track.artist)) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val valid = title.text.isNotBlank()
    TmusicDialog(
        title = "Rename",
        onDismiss = onDismiss,
        confirmLabel = "Save",
        confirmEnabled = valid,
        onConfirm = { if (valid) onConfirm(title.text, artist.text) },
    ) {
        LabelledField("Title", title, { title = it }, focusRequester = focus, imeAction = ImeAction.Next)
        Spacer(Modifier.height(16.dp))
        LabelledField("Artist", artist, { artist = it }, onImeAction = { if (valid) onConfirm(title.text, artist.text) })
    }
}

@Composable
private fun AddToPlaylistSheet(
    track: Track,
    vm: TrackActionsViewModel,
    onNewPlaylist: () -> Unit,
    onDismiss: () -> Unit,
) {
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val containing by remember(track.id) { vm.playlistIdsContaining(track.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    TmusicSheet(onDismiss = onDismiss, title = "Add to playlist") {
        SheetAction("New playlist", TmusicIcons.Add, onClick = onNewPlaylist)
        Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
            playlists.forEach { summary ->
                val included = summary.playlist.id in containing
                Row(
                    Modifier
                        .padding(vertical = 3.dp)
                        .fillMaxWidth()
                        .glassTile(selected = included)
                        .clickable(role = Role.Checkbox) {
                            vm.setInPlaylist(summary.playlist.id, track.id, !included)
                        }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            summary.playlist.name, style = TmusicType.RowTitle, color = TmusicColors.TextPrimary,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(tracksLabel(summary.trackCount), style = TmusicType.Label, color = TmusicColors.TextSecondary)
                    }
                    if (included) {
                        TmusicIcon(TmusicIcons.Check, "In playlist", tint = TmusicColors.TextPrimary)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Done", onClick = onDismiss, modifier = Modifier.align(Alignment.End))
    }
}
