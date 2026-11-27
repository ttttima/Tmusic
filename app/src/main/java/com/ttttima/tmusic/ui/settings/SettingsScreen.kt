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
import com.ttttima.tmusic.BuildConfig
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
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Gutter),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TmusicCard(Modifier.fillMaxWidth()) {
                Eyebrow("App")
                SettingRow("Version", BuildConfig.VERSION_NAME, mono = true)
            }
            TmusicCard(Modifier.fillMaxWidth()) {
                Eyebrow("Library")
                SettingRow("Storage used", storage ?: "…", mono = true)
            }
            Text(
                "Tmusic keeps everything on this phone. Audio is saved for your own listening.",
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

private fun libraryStorage(context: Context): String {
    val bytes = listOf("audio", "covers")
        .map { File(context.filesDir, it) }
        .sumOf { dir -> dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
    return Formatter.formatShortFileSize(context, bytes)
}
