package com.ttttima.tmusic.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.ttttima.tmusic.BuildConfig
import com.ttttima.tmusic.playback.PlayerUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateState
    /** Downloaded; waiting for playback to stop so a song is never cut off. */
    data class WaitingToInstall(val release: ReleaseInfo, val apk: File) : UpdateState
    /** Android needs the one-time "Install unknown apps" permission for Tmusic. */
    data class NeedsPermission(val release: ReleaseInfo, val apk: File) : UpdateState
    data class Installing(val release: ReleaseInfo) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * Self-update from GitHub Releases (spec 6.4), fully automatic: check on launch, download in the
 * background, install with PackageInstaller. On Android 12+ the install needs no tap once Tmusic is
 * its own installer of record (true after it has installed itself once). Android still requires:
 * the user allowing "Install unknown apps" for Tmusic once, and confirming the very first update of
 * a copy that a browser installed. The repo is public, so no token is embedded.
 */
class UpdateManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val playerState: StateFlow<PlayerUiState>,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var job: Job? = null

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    /** Checks GitHub; if newer, downloads and installs without asking. */
    fun check(userInitiated: Boolean) {
        if (job?.isActive == true) return
        job = scope.launch {
            if (userInitiated) _state.value = UpdateState.Checking
            val result = runCatching { withContext(Dispatchers.IO) { fetchLatest() } }
            result.exceptionOrNull()?.let { Log.w(TAG, "Update check failed", it) }
            val release = result.getOrNull()
            when {
                release != null && isNewer(release.version, currentVersion) -> downloadAndInstall(release)
                result.isFailure && userInitiated ->
                    _state.value = UpdateState.Failed("Couldn't check for updates. Try again later.")
                userInitiated -> _state.value = UpdateState.UpToDate
                else -> _state.value = UpdateState.Idle
            }
        }
    }

    private suspend fun downloadAndInstall(release: ReleaseInfo) {
        _state.value = UpdateState.Downloading(release, 0f)
        val apk = try {
            withContext(Dispatchers.IO) { downloadApk(release) }
        } catch (e: Exception) {
            Log.w(TAG, "Update download failed", e)
            _state.value = UpdateState.Failed("Download failed. Tmusic will try again next time it opens.")
            return
        }
        // Installing replaces the running app, which would stop the music: wait until it's quiet.
        if (playerState.value.isPlaying) {
            _state.value = UpdateState.WaitingToInstall(release, apk)
            playerState.first { !it.isPlaying }
        }
        install(release, apk)
    }

    private fun install(release: ReleaseInfo, apk: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            _state.value = UpdateState.NeedsPermission(release, apk)
            return
        }
        _state.value = UpdateState.Installing(release)
        try {
            commitSession(apk)
        } catch (e: Exception) {
            Log.e(TAG, "Install session failed", e)
            _state.value = UpdateState.Failed("Couldn't install the update.")
        }
    }

    /** Opens Android's "Install unknown apps" screen for Tmusic (one time only). */
    fun openInstallPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    /** Called when the app returns to the foreground, e.g. from the permission screen. */
    fun onResume() {
        val pending = _state.value as? UpdateState.NeedsPermission ?: return
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()
        if (allowed) install(pending.release, pending.apk)
    }

    /** Reported by [UpdateInstallReceiver] when the system rejects or aborts the install. */
    fun onInstallFailed(message: String) {
        _state.value = UpdateState.Failed(message)
    }

    fun dismiss() {
        _state.value = UpdateState.Idle
    }

    private fun commitSession(apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // No confirmation when Tmusic is its own installer of record.
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                // Take over as installer of record so every later update is silent too.
                setRequestUpdateOwnership(true)
            }
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val callback = PendingIntent.getBroadcast(
                context,
                sessionId,
                Intent(context, UpdateInstallReceiver::class.java).setPackage(context.packageName),
                // Mutable: the system adds the install status to this intent.
                PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0),
            )
            session.commit(callback.intentSender)
        }
        Log.i(TAG, "Committed install session $sessionId")
    }

    private fun fetchLatest(): ReleaseInfo? {
        val connection = (URL(LATEST_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Tmusic-Android")
        }
        try {
            if (connection.responseCode != 200) {
                Log.w(TAG, "GitHub returned ${connection.responseCode}")
                return null
            }
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val tag = json.optString("tag_name").takeIf { it.isNotBlank() } ?: return null
            val assets = json.optJSONArray("assets") ?: return null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    return ReleaseInfo(
                        version = tag.removePrefix("v"),
                        notes = json.optString("body").trim(),
                        apkUrl = asset.optString("browser_download_url"),
                        apkSize = asset.optLong("size"),
                    )
                }
            }
            return null
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadApk(release: ReleaseInfo): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, "Tmusic-${release.version}.apk")
        // Re-use a complete earlier download of the same version.
        if (release.apkSize > 0 && target.length() == release.apkSize) return target
        dir.listFiles()?.forEach { it.delete() }
        var url = URL(release.apkUrl)
        // GitHub redirects asset downloads to its storage host; follow by hand to be explicit.
        repeat(5) {
            val connection = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "Tmusic-Android")
            }
            try {
                when (connection.responseCode) {
                    in 300..399 -> {
                        url = URL(url, connection.getHeaderField("Location"))
                        return@repeat
                    }
                    200 -> {
                        val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
                        connection.inputStream.use { input ->
                            target.outputStream().use { output ->
                                val buffer = ByteArray(64 * 1024)
                                var done = 0L
                                var lastReported = -1
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    output.write(buffer, 0, read)
                                    done += read
                                    if (total > 0) {
                                        val pct = (done * 100 / total).toInt()
                                        if (pct != lastReported) {
                                            lastReported = pct
                                            _state.value = UpdateState.Downloading(release, pct / 100f)
                                        }
                                    }
                                }
                            }
                        }
                        return target
                    }
                    else -> error("HTTP ${connection.responseCode}")
                }
            } finally {
                connection.disconnect()
            }
        }
        error("Too many redirects")
    }

    companion object {
        const val TAG = "TmusicUpdate"
        private const val LATEST_URL = "https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest"
    }
}
