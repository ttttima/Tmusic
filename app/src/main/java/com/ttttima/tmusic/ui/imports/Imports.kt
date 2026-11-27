package com.ttttima.tmusic.ui.imports

import android.Manifest
import android.content.ClipboardManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ttttima.tmusic.appViewModelFactory
import com.ttttima.tmusic.data.db.ImportJob
import com.ttttima.tmusic.data.db.ImportState
import com.ttttima.tmusic.data.imports.ImportRepository
import com.ttttima.tmusic.data.imports.ImportWorker
import com.ttttima.tmusic.data.imports.extractTikTokUrl
import com.ttttima.tmusic.ui.components.PrimaryButton
import com.ttttima.tmusic.ui.components.ProgressLine
import com.ttttima.tmusic.ui.components.SecondaryButton
import com.ttttima.tmusic.ui.components.Status
import com.ttttima.tmusic.ui.components.StatusDot
import com.ttttima.tmusic.ui.components.TertiaryButton
import com.ttttima.tmusic.ui.components.TmusicCard
import com.ttttima.tmusic.ui.components.TmusicIcons
import com.ttttima.tmusic.ui.components.TmusicSheet
import com.ttttima.tmusic.ui.components.TmusicTextField
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ImportsViewModel(private val imports: ImportRepository) : ViewModel() {
    val jobs: StateFlow<List<ImportJob>> = imports.observeJobs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun import(url: String) {
        viewModelScope.launch { imports.enqueue(url) }
    }

    fun retry(job: ImportJob) {
        viewModelScope.launch { imports.retry(job.id) }
    }

    fun clearFinished() {
        viewModelScope.launch { imports.clearFinished() }
    }

    companion object {
        val Factory = appViewModelFactory { ImportsViewModel(it.imports) }
    }
}

private val ImportJob.isActive get() = state == ImportState.QUEUED || state == ImportState.RUNNING

/**
 * Compact "2 importing · 1 failed" row shown at the top of the Library while there is something
 * to report. Hidden when everything is done.
 */
@Composable
fun ImportsSummaryRow(jobs: List<ImportJob>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val active = jobs.count { it.isActive }
    val failed = jobs.count { it.state == ImportState.FAILED }
    if (active == 0 && failed == 0) return
    TmusicCard(modifier.fillMaxWidth(), padding = 16.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (active > 0) {
                StatusDot(Status.Running)
                Spacer(Modifier.width(8.dp))
                Text("$active importing", style = TmusicType.Label, color = TmusicColors.TextPrimary)
            }
            if (active > 0 && failed > 0) {
                Text("  ·  ", style = TmusicType.Label, color = TmusicColors.TextTertiary)
            }
            if (failed > 0) {
                StatusDot(Status.Failed)
                Spacer(Modifier.width(8.dp))
                Text("$failed failed", style = TmusicType.Label, color = TmusicColors.TextSecondary)
            }
            Spacer(Modifier.weight(1f))
            Text("View", style = TmusicType.LabelMedium, color = TmusicColors.TextSecondary)
        }
        val running = jobs.filter { it.isActive }
        if (running.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            ProgressLine(running.map { it.progress }.average().toFloat() / 100f)
        }
    }
}

/** Asks for the notification permission once (Android 13+), then runs the action either way. */
@Composable
private fun rememberNotificationGate(): (then: () -> Unit) -> Unit {
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pending?.invoke()
        pending = null
    }
    val context = LocalContext.current
    return { then ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !ImportWorker.canNotify(context)) {
            pending = then
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            then()
        }
    }
}

/** One field pre-filled from the clipboard when it holds a TikTok link, and an Import button. */
@Composable
fun PasteLinkSheet(onDismiss: () -> Unit, onImport: (String) -> Unit) {
    val context = LocalContext.current
    var value by remember { mutableStateOf(TextFieldValue("")) }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val gate = rememberNotificationGate()

    LaunchedEffect(Unit) {
        val clip = runCatching {
            context.getSystemService(ClipboardManager::class.java)
                ?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
        }.getOrNull()
        extractTikTokUrl(clip)?.let { value = TextFieldValue(it, TextRange(it.length)) }
        runCatching { focus.requestFocus() }
    }

    val submit: () -> Unit = {
        val url = extractTikTokUrl(value.text)
        if (url == null) {
            error = "That doesn't look like a TikTok link."
        } else {
            gate { onImport(url); onDismiss() }
        }
    }

    TmusicSheet(onDismiss = onDismiss, title = "Add from TikTok") {
        Text(
            "Paste a TikTok link. Tmusic saves its audio in the best quality TikTok offers.",
            style = TmusicType.Body,
            color = TmusicColors.TextSecondary,
        )
        Spacer(Modifier.height(16.dp))
        TmusicTextField(
            value = value,
            onValueChange = { value = it; error = null },
            placeholder = "https://www.tiktok.com/…",
            label = "TikTok link",
            leadingIcon = TmusicIcons.Link,
            imeAction = ImeAction.Go,
            onImeAction = submit,
            focusRequester = focus,
        )
        val message = error
        if (message != null) {
            Spacer(Modifier.height(8.dp))
            Text(message, style = TmusicType.Label, color = TmusicColors.TextPrimary)
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            PrimaryButton("Import", onClick = submit, enabled = value.text.isNotBlank(), icon = TmusicIcons.Add)
        }
    }
}

/** Jobs newest first: status dot, title or URL, progress or error, Retry, Clear finished. */
@Composable
fun ImportsSheet(vm: ImportsViewModel, onDismiss: () -> Unit) {
    val jobs by vm.jobs.collectAsStateWithLifecycle()
    TmusicSheet(onDismiss = onDismiss, title = "Imports") {
        if (jobs.isEmpty()) {
            Text("Nothing imported yet.", style = TmusicType.Body, color = TmusicColors.TextSecondary)
        }
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            jobs.forEach { job -> ImportJobRow(job, onRetry = { vm.retry(job) }) }
        }
        if (jobs.any { it.state == ImportState.DONE }) {
            Spacer(Modifier.height(8.dp))
            TertiaryButton("Clear finished", onClick = vm::clearFinished, modifier = Modifier.align(Alignment.End))
        }
    }
}

@Composable
private fun ImportJobRow(job: ImportJob, onRetry: () -> Unit) {
    val status = when (job.state) {
        ImportState.DONE -> Status.Done
        ImportState.FAILED -> Status.Failed
        else -> Status.Running
    }
    val detail = when (job.state) {
        ImportState.QUEUED -> "Waiting…"
        ImportState.RUNNING -> "${job.progress}%"
        ImportState.DONE -> job.error ?: "Added"
        ImportState.FAILED -> job.error ?: "Import failed."
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(status)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                job.title ?: job.url,
                style = TmusicType.RowTitle,
                color = TmusicColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                detail,
                style = if (job.state == ImportState.RUNNING) TmusicType.Mono else TmusicType.Label,
                color = TmusicColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (job.state == ImportState.RUNNING) {
                Spacer(Modifier.height(6.dp))
                ProgressLine(job.progress / 100f)
            }
        }
        if (job.state == ImportState.FAILED) {
            Spacer(Modifier.width(8.dp))
            SecondaryButton("Retry", onClick = onRetry)
        }
    }
}
