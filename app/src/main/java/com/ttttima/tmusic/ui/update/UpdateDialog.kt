package com.ttttima.tmusic.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ttttima.tmusic.data.update.UpdateManager
import com.ttttima.tmusic.data.update.UpdateState
import com.ttttima.tmusic.ui.components.BlurBehindWindow
import com.ttttima.tmusic.ui.components.Eyebrow
import com.ttttima.tmusic.ui.components.PrimaryButton
import com.ttttima.tmusic.ui.components.TertiaryButton
import com.ttttima.tmusic.ui.components.TmusicCard
import com.ttttima.tmusic.ui.components.rememberWindowBlurSupported
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType

/**
 * Updates download and install by themselves (spec 6.4). The only time the user sees anything is
 * Android's one-time "Install unknown apps" permission, which no app can grant itself.
 */
@Composable
fun UpdateDialogHost(updates: UpdateManager) {
    val state by updates.state.collectAsStateWithLifecycle()
    // Returning from the permission screen continues the install.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { updates.onResume() }

    val pending = state as? UpdateState.NeedsPermission ?: return
    Dialog(onDismissRequest = updates::dismiss) {
        BlurBehindWindow()
        val blur = rememberWindowBlurSupported()
        TmusicCard(
            Modifier.fillMaxWidth(),
            fill = if (blur) TmusicColors.GlassSheet else TmusicColors.GlassSheetOpaque,
        ) {
            Eyebrow("Update ready")
            Spacer(Modifier.height(8.dp))
            Text("Tmusic ${pending.release.version}", style = TmusicType.SectionHeading, color = TmusicColors.TextPrimary)
            Spacer(Modifier.height(8.dp))
            Text(
                "To install updates by itself, Tmusic needs Android's “Install unknown apps” " +
                    "permission. You only do this once; after that updates install automatically.",
                style = TmusicType.Body,
                color = TmusicColors.TextSecondary,
            )
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)) {
                TertiaryButton("Later", onClick = updates::dismiss)
                PrimaryButton("Allow", onClick = updates::openInstallPermissionSettings)
            }
        }
    }
}
