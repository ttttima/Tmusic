package com.ttttima.tmusic.ui.playlists

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ttttima.tmusic.appViewModelFactory
import com.ttttima.tmusic.data.LibraryRepository
import com.ttttima.tmusic.data.db.PlaylistSummary
import com.ttttima.tmusic.ui.common.formatTotal
import com.ttttima.tmusic.ui.common.tracksLabel
import com.ttttima.tmusic.ui.components.Gutter
import com.ttttima.tmusic.ui.components.SecondaryButton
import com.ttttima.tmusic.ui.components.TextInputDialog
import com.ttttima.tmusic.ui.components.TmusicIconButton
import com.ttttima.tmusic.ui.components.TmusicIcons
import com.ttttima.tmusic.ui.components.TmusicScreen
import com.ttttima.tmusic.ui.components.TrackRow
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlaylistsViewModel(private val library: LibraryRepository) : ViewModel() {
    /** null until the first load, so the empty state doesn't flash. */
    val playlists: StateFlow<List<PlaylistSummary>?> = library.observePlaylists()
        .stateIn<List<PlaylistSummary>?>(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun create(name: String, then: (Long) -> Unit) {
        viewModelScope.launch { then(library.createPlaylist(name)) }
    }

    companion object {
        val Factory = appViewModelFactory { PlaylistsViewModel(it.library) }
    }
}

@Composable
fun PlaylistsScreen(
    onOpen: (Long) -> Unit,
    vm: PlaylistsViewModel = viewModel(factory = PlaylistsViewModel.Factory),
) {
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }

    TmusicScreen(
        title = "Playlists",
        supporting = playlists?.let { if (it.size == 1) "1 playlist" else "${it.size} playlists" },
        actions = { TmusicIconButton(TmusicIcons.Add, "New playlist", onClick = { creating = true }) },
    ) {
        val list = playlists
        if (list != null && list.isEmpty()) {
            Text(
                "Group tracks however you like. Each playlist can have its own equalizer.",
                style = TmusicType.Body,
                color = TmusicColors.TextSecondary,
                modifier = Modifier.padding(horizontal = Gutter),
            )
            SecondaryButton(
                "New playlist", onClick = { creating = true }, icon = TmusicIcons.Add,
                modifier = Modifier.padding(horizontal = Gutter - 4.dp, vertical = 12.dp),
            )
        } else if (list != null) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp + com.ttttima.tmusic.ui.components.LocalBottomChromeHeight.current),
            ) {
                items(list, key = { it.playlist.id }) { summary ->
                    TrackRow(
                        title = summary.playlist.name,
                        artist = tracksLabel(summary.trackCount),
                        duration = if (summary.trackCount > 0) formatTotal(summary.totalMs) else "",
                        onClick = { onOpen(summary.playlist.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    if (creating) {
        TextInputDialog(
            title = "New playlist",
            label = "Name",
            initial = "",
            confirmLabel = "Create",
            onDismiss = { creating = false },
            onConfirm = { name -> creating = false; vm.create(name, onOpen) },
        )
    }
}
