package com.ttttima.tmusic.data.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.ttttima.tmusic.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateState
    data class ReadyToInstall(val release: ReleaseInfo, val apk: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * Self-update from GitHub Releases (spec 6.4). The repo is public, so no token is needed or
 * embedded. Every failure on the automatic launch check is silent; only checks the user started
 * from Settings report errors.
 */
class UpdateManager(private val context: Context, private val scope: CoroutineScope) {

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var job: Job? = null

    /** Set when we sent the user to "Install unknown apps"; install resumes when they return. */
    var installPending = false
        private set

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    fun check(userInitiated: Boolean) {
        if (job?.isActive == true) return
        job = scope.launch {
            if (userInitiated) _state.value = UpdateState.Checking
            val result = runCatching { withContext(Dispatchers.IO) { fetchLatest() } }
            result.exceptionOrNull()?.let { Log.w(TAG, "Update check failed", it) }
            val release = result.getOrNull()
            _state.value = when {
                release != null && isNewer(release.version, currentVersion) -> UpdateState.Available(release)
                result.isFailure && userInitiated -> UpdateState.Failed("Couldn't check for updates. Try again later.")
                userInitiated -> UpdateState.UpToDate
                else -> UpdateState.Idle
            }
        }
    }

    fun download(release: ReleaseInfo) {
        job?.cancel()
        job = scope.launch {
            _state.value = UpdateState.Downloading(release, 0f)
            try {
                val apk = withContext(Dispatchers.IO) { downloadApk(release) }
                _state.value = UpdateState.ReadyToInstall(release, apk)
                install()
            } catch (e: Exception) {
                Log.w(TAG, "Update download failed", e)
                _state.value = UpdateState.Failed("Download failed. Check your connection and try again.")
            }
        }
    }

    /**
     * Hands the APK to the system installer. The first time, Android requires the user to allow
     * installs from Tmusic; we send them to that settings screen and resume via [onResume].
     */
    fun install() {
        val ready = _state.value as? UpdateState.ReadyToInstall ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            installPending = true
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            return
        }
        installPending = false
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", ready.apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            _state.value = UpdateState.Failed("This phone has no app installer available.")
        }
    }

    /** Called when the app comes back to the foreground (e.g. from the permission screen). */
    fun onResume() {
        if (installPending && _state.value is UpdateState.ReadyToInstall) {
            val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()
            if (allowed) install()
        }
    }

    fun dismiss() {
        job?.cancel()
        installPending = false
        _state.value = UpdateState.Idle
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
        dir.listFiles()?.forEach { it.delete() } // only ever keep the one we're installing
        val target = File(dir, "Tmusic-${release.version}.apk")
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
        private const val TAG = "TmusicUpdate"
        private const val LATEST_URL = "https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest"
    }
}
