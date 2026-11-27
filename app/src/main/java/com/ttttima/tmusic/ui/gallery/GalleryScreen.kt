package com.ttttima.tmusic.ui.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ttttima.tmusic.ui.components.Eyebrow
import com.ttttima.tmusic.ui.components.Gutter
import com.ttttima.tmusic.ui.components.NavItem
import com.ttttima.tmusic.ui.components.PlayButton
import com.ttttima.tmusic.ui.components.PrimaryButton
import com.ttttima.tmusic.ui.components.ProgressLine
import com.ttttima.tmusic.ui.components.SecondaryButton
import com.ttttima.tmusic.ui.components.SheetAction
import com.ttttima.tmusic.ui.components.SplitHeading
import com.ttttima.tmusic.ui.components.Status
import com.ttttima.tmusic.ui.components.StatusDot
import com.ttttima.tmusic.ui.components.TertiaryButton
import com.ttttima.tmusic.ui.components.TmusicBottomBar
import com.ttttima.tmusic.ui.components.TmusicCard
import com.ttttima.tmusic.ui.components.TmusicIconButton
import com.ttttima.tmusic.ui.components.TmusicIcons
import com.ttttima.tmusic.ui.components.TmusicScreen
import com.ttttima.tmusic.ui.components.TmusicSheet
import com.ttttima.tmusic.ui.components.TmusicSlider
import com.ttttima.tmusic.ui.components.TmusicSwitch
import com.ttttima.tmusic.ui.components.TmusicVerticalSlider
import com.ttttima.tmusic.ui.components.TrackRow
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType
import java.util.Locale

/** Temporary Phase 1 screen showing every shared component. Removed in Phase 2. */
@Composable
fun GalleryScreen() {
    var tab by remember { mutableIntStateOf(0) }
    var showSheet by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1.25f) }
    var pitch by remember { mutableStateOf(true) }
    var playing by remember { mutableStateOf(false) }
    val bands = remember { mutableStateListOf(300f, 0f, -200f, 450f, 100f) }

    Column(Modifier.fillMaxSize()) {
        TmusicScreen(
            title = "Gallery",
            supporting = "Every shared component, in one place.",
            eyebrow = "Phase 1",
            modifier = Modifier.weight(1f),
            actions = {
                TmusicIconButton(TmusicIcons.Search, "Search", onClick = {})
                TmusicIconButton(TmusicIcons.Add, "Add", onClick = {})
            },
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                Section("Headings") {
                    SplitHeading("Library", "128 tracks, 6h 12m")
                    Spacer(Modifier.height(8.dp))
                    Text("Body text sits in secondary grey at 15sp with 1.6 line height.", style = TmusicType.Body, color = TmusicColors.TextSecondary)
                    Text("Label 13sp", style = TmusicType.Label, color = TmusicColors.TextSecondary)
                    Text("3:42  ·  1.25×  ·  v1.0.0", style = TmusicType.Mono, color = TmusicColors.TextTertiary)
                }

                Section("Buttons") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        PrimaryButton("Import", onClick = {}, icon = TmusicIcons.Link)
                        SecondaryButton("Shuffle", onClick = {}, icon = TmusicIcons.Shuffle)
                        TertiaryButton("Cancel", onClick = {})
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PrimaryButton("Disabled", onClick = {}, enabled = false)
                        Spacer(Modifier.width(16.dp))
                        PlayButton(playing, onClick = { playing = !playing })
                    }
                }

                Section("Track rows", padded = false) {
                    TrackRow("Midnight drive (sped up)", "@nightcore.daily", "2:14", trailing = { TmusicIconButton(TmusicIcons.More, "More options", onClick = {}) })
                    TrackRow("original sound - a very long caption that has to ellipsise cleanly", "@someone", "0:58", trailing = { TmusicIconButton(TmusicIcons.More, "More options", onClick = {}) })
                    TrackRow("Reordering", "with a drag handle", "3:30", showDivider = false, trailing = { TmusicIconButton(TmusicIcons.DragHandle, "Reorder", onClick = {}) })
                }

                Section("Card") {
                    TmusicCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusDot(Status.Running)
                            Spacer(Modifier.width(8.dp))
                            Text("2 importing", style = TmusicType.Label, color = TmusicColors.TextPrimary)
                            Spacer(Modifier.width(12.dp))
                            StatusDot(Status.Failed)
                            Spacer(Modifier.width(8.dp))
                            Text("1 failed", style = TmusicType.Label, color = TmusicColors.TextSecondary)
                            Spacer(Modifier.width(12.dp))
                            StatusDot(Status.Done)
                            Spacer(Modifier.width(8.dp))
                            Text("done", style = TmusicType.Label, color = TmusicColors.TextSecondary)
                        }
                        Spacer(Modifier.height(16.dp))
                        ProgressLine(0.4f)
                    }
                }

                Section("Speed") {
                    Text(String.format(Locale.US, "%.2f×", speed), style = TmusicType.MonoLarge, color = TmusicColors.TextPrimary)
                    TmusicSlider(speed, { speed = it }, "Playback speed", valueRange = 0.5f..2f, step = 0.05f)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Pitch follows speed", style = TmusicType.Body, color = TmusicColors.TextPrimary, modifier = Modifier.weight(1f))
                        TmusicSwitch(pitch, { pitch = it }, "Pitch follows speed")
                    }
                }

                Section("Equalizer") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("60", "230", "910", "3.6k", "14k").forEachIndexed { i, label ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(String.format(Locale.US, "%+.0f", bands[i] / 100f), style = TmusicType.MonoSmall, color = TmusicColors.TextSecondary)
                                TmusicVerticalSlider(
                                    bands[i], { bands[i] = it }, "$label hertz band",
                                    modifier = Modifier.height(160.dp),
                                    valueRange = -1500f..1500f, step = 100f, activeFrom = 0f,
                                )
                                Text(label, style = TmusicType.MonoSmall, color = TmusicColors.TextTertiary)
                            }
                        }
                    }
                }

                Section("Sheet") {
                    SecondaryButton("Open sheet", onClick = { showSheet = true })
                }
            }
        }
        TmusicBottomBar(
            items = listOf(
                NavItem("Library", TmusicIcons.Library),
                NavItem("Playlists", TmusicIcons.Playlists),
                NavItem("Settings", TmusicIcons.Settings),
            ),
            selectedIndex = tab,
            onSelect = { tab = it },
        )
    }

    if (showSheet) {
        TmusicSheet(onDismiss = { showSheet = false }, title = "Midnight drive") {
            SheetAction("Rename", TmusicIcons.Edit, onClick = { showSheet = false })
            SheetAction("Add to playlist", TmusicIcons.Playlists, onClick = { showSheet = false })
            SheetAction("Speed", TmusicIcons.Speed, onClick = { showSheet = false })
            SheetAction("Equalizer", TmusicIcons.Equalizer, onClick = { showSheet = false })
            SheetAction("Delete", TmusicIcons.Trash, onClick = { showSheet = false })
        }
    }
}

@Composable
private fun Section(name: String, padded: Boolean = true, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 32.dp)) {
        Eyebrow(name, Modifier.padding(horizontal = Gutter))
        Spacer(Modifier.height(12.dp))
        Box(if (padded) Modifier.padding(horizontal = Gutter) else Modifier) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
        }
    }
}
