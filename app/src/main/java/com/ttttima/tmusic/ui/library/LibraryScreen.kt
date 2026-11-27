package com.ttttima.tmusic.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ttttima.tmusic.BuildConfig
import com.ttttima.tmusic.data.TrackSort
import com.ttttima.tmusic.data.db.Track
import com.ttttima.tmusic.ui.common.countAndTotal
import com.ttttima.tmusic.ui.common.formatDuration
import com.ttttima.tmusic.ui.components.Gutter
import com.ttttima.tmusic.ui.components.SecondaryButton
import com.ttttima.tmusic.ui.components.TmusicIcon
import com.ttttima.tmusic.ui.components.TmusicIconButton
import com.ttttima.tmusic.ui.components.TmusicIcons
import com.ttttima.tmusic.ui.components.TmusicScreen
import com.ttttima.tmusic.ui.components.TmusicSheet
import com.ttttima.tmusic.ui.components.TmusicTextField
import com.ttttima.tmusic.ui.components.TrackRow
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType
import com.ttttima.tmusic.ui.tracks.TrackActionsHost

@Composable
fun LibraryScreen(vm: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory)) {
    val state by vm.state.collectAsStateWithLifecycle()
    var search by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(vm.queryText.value)) }
    var actionsFor by remember { mutableStateOf<Track?>(null) }
    var showSort by remember { mutableStateOf(false) }

    TmusicScreen(
        title = "Library",
        supporting = if (state.loaded) countAndTotal(state.totalCount, state.totalMs) else null,
        actions = {
            if (BuildConfig.DEBUG) {
                TmusicIconButton(TmusicIcons.Note, "Add sample tracks (debug)", onClick = vm::addSampleTracks)
            }
            TmusicIconButton(TmusicIcons.Sort, "Sort: ${state.sort.label}", onClick = { showSort = true })
        },
    ) {
        if (state.loaded && state.totalCount == 0) {
            EmptyLibrary(onAddSamples = if (BuildConfig.DEBUG) vm::addSampleTracks else null)
        } else {
            TmusicTextField(
                value = search,
                onValueChange = { search = it; vm.setQuery(it.text) },
                placeholder = "Search",
                leadingIcon = TmusicIcons.Search,
                imeAction = ImeAction.Search,
                trailing = if (search.text.isNotEmpty()) {
                    {
                        TmusicIconButton(
                            TmusicIcons.Close, "Clear search",
                            onClick = { search = TextFieldValue(""); vm.setQuery("") },
                            iconSize = 16.dp,
                        )
                    }
                } else null,
                modifier = Modifier.padding(horizontal = Gutter),
            )
            Spacer(Modifier.height(12.dp))

            if (state.tracks.isEmpty() && state.query.isNotBlank()) {
                Text(
                    "No tracks match “${state.query.trim()}”.",
                    style = TmusicType.Body,
                    color = TmusicColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = Gutter, vertical = 16.dp),
                )
            }

            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(state.tracks, key = { it.id }) { track ->
                    TrackRow(
                        title = track.title,
                        artist = track.artist,
                        duration = formatDuration(track.durationMs),
                        onClick = { /* Playback arrives in Phase 5. */ },
                        onLongClick = { actionsFor = track },
                        trailing = {
                            TmusicIconButton(TmusicIcons.More, "More options for ${track.title}", onClick = { actionsFor = track })
                        },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    TrackActionsHost(track = actionsFor, onDismiss = { actionsFor = null })

    if (showSort) {
        TmusicSheet(onDismiss = { showSort = false }, title = "Sort by") {
            TrackSort.entries.forEach { option ->
                SortOption(option.label, selected = option == state.sort) {
                    vm.setSort(option)
                    showSort = false
                }
            }
        }
    }
}

@Composable
private fun SortOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = TmusicType.Body,
            color = if (selected) TmusicColors.TextPrimary else TmusicColors.TextSecondary,
            modifier = Modifier.weight(1f),
        )
        if (selected) TmusicIcon(TmusicIcons.Check, null, tint = TmusicColors.TextPrimary)
    }
}

@Composable
private fun EmptyLibrary(onAddSamples: (() -> Unit)?) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "Share any TikTok to Tmusic, or paste a link.",
            style = TmusicType.Body,
            color = TmusicColors.TextSecondary,
        )
        if (onAddSamples != null) {
            SecondaryButton("Add sample tracks", onClick = onAddSamples, icon = TmusicIcons.Note)
        }
    }
}
