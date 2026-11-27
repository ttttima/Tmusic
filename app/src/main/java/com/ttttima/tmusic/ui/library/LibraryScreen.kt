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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.platform.LocalContext
import com.ttttima.tmusic.appContainer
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
import com.ttttima.tmusic.data.TrackSort
import com.ttttima.tmusic.data.db.Track
import com.ttttima.tmusic.ui.common.countAndTotal
import com.ttttima.tmusic.ui.common.formatDuration
import com.ttttima.tmusic.ui.components.Gutter
import com.ttttima.tmusic.ui.components.PrimaryButton
import com.ttttima.tmusic.ui.components.TmusicIcon
import com.ttttima.tmusic.ui.components.TmusicIconButton
import com.ttttima.tmusic.ui.components.TmusicIcons
import com.ttttima.tmusic.ui.components.TmusicScreen
import com.ttttima.tmusic.ui.components.TmusicSheet
import com.ttttima.tmusic.ui.components.TmusicTextField
import com.ttttima.tmusic.ui.components.TrackCover
import com.ttttima.tmusic.ui.components.glassTile
import com.ttttima.tmusic.ui.components.TrackRow
import com.ttttima.tmusic.ui.imports.ImportsSheet
import com.ttttima.tmusic.ui.imports.ImportsSummaryRow
import com.ttttima.tmusic.ui.imports.ImportsViewModel
import com.ttttima.tmusic.ui.imports.PasteLinkSheet
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType
import com.ttttima.tmusic.ui.tracks.TrackActionsHost

@Composable
fun LibraryScreen(
    vm: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
    importsVm: ImportsViewModel = viewModel(factory = ImportsViewModel.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val jobs by importsVm.jobs.collectAsStateWithLifecycle()
    val playback = LocalContext.current.appContainer.playback
    val nowPlayingId = playback.state.collectAsStateWithLifecycle().value.current?.trackId
    var search by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(vm.queryText.value)) }
    var actionsFor by remember { mutableStateOf<Track?>(null) }
    var showSort by remember { mutableStateOf(false) }
    var showPaste by remember { mutableStateOf(false) }
    var showImports by remember { mutableStateOf(false) }

    TmusicScreen(
        title = "Library",
        supporting = if (state.loaded) countAndTotal(state.totalCount, state.totalMs) else null,
        actions = {
            TmusicIconButton(TmusicIcons.Sort, "Sort: ${state.sort.label}", onClick = { showSort = true })
            TmusicIconButton(TmusicIcons.Add, "Add from TikTok link", onClick = { showPaste = true })
        },
    ) {
        ImportsSummaryRow(
            jobs = jobs,
            onClick = { showImports = true },
            modifier = Modifier.padding(start = Gutter, end = Gutter, bottom = 12.dp),
        )

        if (state.loaded && state.totalCount == 0) {
            EmptyLibrary(onPaste = { showPaste = true })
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

            LazyColumn(
                Modifier.fillMaxSize(),
                // Scrolls under the frosted mini player and bottom bar.
                contentPadding = PaddingValues(bottom = 24.dp + com.ttttima.tmusic.ui.components.LocalBottomChromeHeight.current),
            ) {
                itemsIndexed(state.tracks, key = { _, t -> t.id }) { index, track ->
                    TrackRow(
                        title = track.title,
                        artist = track.artist,
                        duration = formatDuration(track.durationMs),
                        cover = { TrackCover(track.coverPath) },
                        active = track.id == nowPlayingId,
                        // Plays the list as currently shown (search + sort), with no playlist context.
                        onClick = { playback.play(state.tracks, index, fromPlaylist = null) },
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

    if (showPaste) {
        PasteLinkSheet(onDismiss = { showPaste = false }, onImport = importsVm::import)
    }
    if (showImports) {
        ImportsSheet(vm = importsVm, onDismiss = { showImports = false })
    }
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
            .padding(vertical = 3.dp)
            .fillMaxWidth()
            .glassTile(selected)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 14.dp),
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
private fun EmptyLibrary(onPaste: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "Share any TikTok to Tmusic, or paste a link.",
            style = TmusicType.Body,
            color = TmusicColors.TextSecondary,
        )
        PrimaryButton("Paste a link", onClick = onPaste, icon = TmusicIcons.Link)
    }
}
