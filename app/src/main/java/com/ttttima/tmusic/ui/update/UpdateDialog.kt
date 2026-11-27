package com.ttttima.tmusic.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ttttima.tmusic.data.update.UpdateManager
import com.ttttima.tmusic.data.update.UpdateState
import com.ttttima.tmusic.ui.components.Eyebrow
import com.ttttima.tmusic.ui.components.PrimaryButton
import com.ttttima.tmusic.ui.components.ProgressLine
import com.ttttima.tmusic.ui.components.TertiaryButton
import com.ttttima.tmusic.ui.components.TmusicCard
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType

/**
 * Shows itself while an update is available, downloading or ready (spec 6.4): version, release
 * notes, Update / Later, then a progress bar, then the system installer.
 */
@Composable
fun UpdateDialogHost(updates: UpdateManager) {
    val state by updates.state.collectAsStateWithLifecycle()
    // Returning from "Install unknown apps" settings resumes the install.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { updates.onResume() }

    val release = when (val s = state) {
        is UpdateState.Available -> s.release
        is UpdateState.Downloading -> s.release
        is UpdateState.ReadyToInstall -> s.release
        else -> null
    } ?: return

    Dialog(
        onDismissRequest = { if (state !is UpdateState.Downloading) updates.dismiss() },
        properties = DialogProperties(dismissOnClickOutside = false),
    ) {
        TmusicCard(Modifier.fillMaxWidth()) {
            Eyebrow("Update available")
            Spacer(Modifier.height(8.dp))
            Text("Tmusic ${release.version}", style = TmusicType.SectionHeading, color = TmusicColors.TextPrimary)
            Text(
                "You have ${updates.currentVersion}.",
                style = TmusicType.Mono, color = TmusicColors.TextSecondary,
            )
            if (release.notes.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                Text(
                    release.notes,
                    style = TmusicType.Body,
                    color = TmusicColors.TextSecondary,
                    modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                )
            }
            Spacer(Modifier.height(20.dp))
            when (val s = state) {
                is UpdateState.Downloading -> {
                    ProgressLine(s.progress)
                    Spacer(Modifier.height(8.dp))
                    Text("Downloading… ${(s.progress * 100).toInt()}%", style = TmusicType.Mono, color = TmusicColors.TextSecondary)
                }
                is UpdateState.ReadyToInstall -> Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                ) {
                    TertiaryButton("Later", onClick = updates::dismiss)
                    PrimaryButton("Install", onClick = updates::install)
                }
                else -> Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                ) {
                    TertiaryButton("Later", onClick = updates::dismiss)
                    PrimaryButton("Update", onClick = { updates.download(release) })
                }
            }
        }
    }
}
