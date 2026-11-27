package com.ttttima.tmusic.ui.settings

import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.ttttima.tmusic.BuildConfig
import com.ttttima.tmusic.appContainer
import com.ttttima.tmusic.ui.components.SecondaryButton
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ttttima.tmusic.data.update.UpdateState
import com.ttttima.tmusic.ui.components.Eyebrow
import com.ttttima.tmusic.ui.components.Gutter
import com.ttttima.tmusic.ui.components.TmusicCard
import com.ttttima.tmusic.ui.components.TmusicScreen
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val storage by produceState<String?>(null) {
        value = withContext(Dispatchers.IO) { libraryStorage(context) }
    }

    TmusicScreen(title = "Settings") {
        // Scrolls so nothing is cut off at large system font sizes.
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = Gutter, end = Gutter, bottom = 24.dp + com.ttttima.tmusic.ui.components.LocalBottomChromeHeight.current),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            UpdatesCard()
            TmusicCard(Modifier.fillMaxWidth()) {
                Eyebrow("Library")
                SettingRow("Storage used", storage ?: "…", mono = true)
            }
            ExtractorCard()
            Text(
                "Tmusic keeps everything on this phone. Audio is saved for your own listening. " +
                    "Updates come from github.com/${BuildConfig.UPDATE_REPO}. " +
                    "App icon: “Sound wave” by Upnow Graphic, from Flaticon.",
                style = TmusicType.Label,
                color = TmusicColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun SettingRow(label: String, value: String, mono: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = TmusicType.Body, color = TmusicColors.TextPrimary, modifier = Modifier.weight(1f))
        Text(value, style = if (mono) TmusicType.Mono else TmusicType.Body, color = TmusicColors.TextSecondary)
    }
}

/** Current version and "Check for updates" (spec 6.4). Found updates open the update dialog. */
@Composable
private fun UpdatesCard() {
    val updates = LocalContext.current.appContainer.updates
    val state by updates.state.collectAsStateWithLifecycle()
    val status = when (val s = state) {
        UpdateState.Checking -> "Checking…"
        UpdateState.UpToDate -> "You're on the latest version."
        is UpdateState.Downloading -> "Downloading ${s.release.version}… ${(s.progress * 100).toInt()}%"
        is UpdateState.WaitingToInstall -> "${s.release.version} will install when the music stops."
        is UpdateState.NeedsPermission -> "${s.release.version} is ready. Allow installs to finish."
        is UpdateState.Installing -> "Installing ${s.release.version}…"
        is UpdateState.Failed -> s.message
        UpdateState.Idle -> "Updates download and install by themselves."
    }
    val context = LocalContext.current
    val autoInstall = remember { selfUpdateReadiness(context) }
    TmusicCard(Modifier.fillMaxWidth()) {
        Eyebrow("App")
        SettingRow("Version", BuildConfig.VERSION_NAME, mono = true)
        SettingRow("Auto-install", autoInstall)
        // Text above, button below: stays readable at large font sizes.
        Text(status, style = TmusicType.Label, color = TmusicColors.TextSecondary, modifier = Modifier.padding(top = 12.dp))
        SecondaryButton(
            "Check for updates",
            enabled = state != UpdateState.Checking,
            onClick = { updates.check(userInitiated = true) },
            modifier = Modifier.align(Alignment.End),
        )
    }
}

/** "Update extractor": runs the yt-dlp self-update on demand and shows its version. */
@Composable
private fun ExtractorCard() {
    val context = LocalContext.current
    val container = context.appContainer
    val scope = rememberCoroutineScope()
    var version by remember { mutableStateOf(container.extractor.version() ?: "Bundled") }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    TmusicCard(Modifier.fillMaxWidth()) {
        Eyebrow("Extractor")
        SettingRow("yt-dlp", version, mono = true)
        Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Text(
                status ?: "Updates itself daily. Update now if imports start failing.",
                style = TmusicType.Label,
                color = TmusicColors.TextSecondary,
            )
            SecondaryButton(
                modifier = Modifier.align(Alignment.End),
                text = if (busy) "Updating…" else "Update",
                enabled = !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        status = try {
                            when (container.extractor.update()) {
                                "ALREADY_UP_TO_DATE" -> "Already up to date."
                                "DONE" -> "Updated."
                                else -> "Update finished."
                            }
                        } catch (e: Exception) {
                            "Couldn't update. Check your connection."
                        }
                        version = container.extractor.version() ?: version
                        busy = false
                    }
                },
            )
        }
    }
}

/**
 * Whether the next update can install with no taps. Android allows that only when Tmusic is the
 * app's installer of record or (Android 14+) its update owner, which it becomes after it has
 * installed one update of itself.
 */
private fun selfUpdateReadiness(context: Context): String {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) return "Asks each time (Android 11 or older)"
    val info = runCatching { context.packageManager.getInstallSourceInfo(context.packageName) }.getOrNull()
        ?: return "Unknown"
    val self = context.packageName
    val owner = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        info.updateOwnerPackageName
    } else {
        null
    }
    return if (info.installingPackageName == self || owner == self) "Ready, no taps" else "Next update asks once"
}

private fun libraryStorage(context: Context): String {
    val bytes = listOf("audio", "covers")
        .map { File(context.filesDir, it) }
        .sumOf { dir -> dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
    return Formatter.formatShortFileSize(context, bytes)
}
