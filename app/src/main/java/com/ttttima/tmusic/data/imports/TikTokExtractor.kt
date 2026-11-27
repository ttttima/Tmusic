package com.ttttima.tmusic.data.imports

import android.content.Context
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Thin wrapper around youtubedl-android (yt-dlp + Python + ffmpeg). Spec 6.1: yt-dlp is kept
 * working by its community and can update itself at runtime, so we never hand-scrape TikTok.
 */
class TikTokExtractor(private val context: Context) {

    private val initResult = CompletableDeferred<Result<Unit>>()

    /** Call once from Application.onCreate on a background thread. Safe to call again. */
    fun initialize() {
        if (initResult.isCompleted) return
        val result = runCatching {
            YoutubeDL.getInstance().init(context)
            FFmpeg.getInstance().init(context)
        }
        result.exceptionOrNull()?.let { Log.e(TAG, "Extractor init failed", it) }
        initResult.complete(result)
    }

    /** Suspends until init has finished; throws if it failed. */
    suspend fun awaitReady() {
        initResult.await().getOrThrow()
    }

    /** Metadata only, no download. */
    suspend fun fetchInfo(url: String): TikTokMeta = withContext(Dispatchers.IO) {
        val request = YoutubeDLRequest(url)
            .addOption("--dump-json")
            .addOption("--skip-download")
            .addOption("--no-playlist")
        val response = YoutubeDL.getInstance().execute(request)
        val line = response.out.lineSequence().firstOrNull { it.trimStart().startsWith("{") }
            ?: throw ExtractorException("No metadata returned", response.err)
        val json = JSONObject(line)
        if (com.ttttima.tmusic.BuildConfig.DEBUG) logFormats(json)
        parseMeta(json)
    }

    /** Debug aid: every format TikTok offered, so "highest quality" can be checked by eye. */
    private fun logFormats(json: JSONObject) {
        val formats = json.optJSONArray("formats") ?: return
        for (i in 0 until formats.length()) {
            val f = formats.optJSONObject(i) ?: continue
            Log.d(
                TAG,
                "format ${f.optString("format_id")} ext=${f.optString("ext")} acodec=${f.optString("acodec")} " +
                    "abr=${f.opt("abr")} asr=${f.opt("asr")} vcodec=${f.optString("vcodec")} " +
                    "filesize=${f.opt("filesize")}",
            )
        }
    }

    /**
     * Downloads the best audio into [workDir] in its original codec (spec 6.1: no MP3 re-encode)
     * plus a jpg thumbnail. Returns (audio, thumbnail?).
     */
    suspend fun downloadAudio(
        url: String,
        workDir: File,
        processId: String,
        onProgress: (Float) -> Unit,
    ): Pair<File, File?> = withContext(Dispatchers.IO) {
        workDir.mkdirs()
        val request = YoutubeDLRequest(url)
            .addOption("--no-playlist")
            // Audio-only stream if TikTok offers one, otherwise the best combined file; prefer
            // the highest audio bitrate either way.
            .addOption("-f", "bestaudio/best")
            .addOption("-S", "abr,asr")
            // Extract audio without forcing a format: ffmpeg copies the AAC stream into .m4a.
            .addOption("-x")
            .addOption("--write-thumbnail")
            .addOption("--convert-thumbnails", "jpg")
            .addOption("--no-mtime")
            .addOption("-o", File(workDir, "%(id)s.%(ext)s").absolutePath)
        YoutubeDL.getInstance().execute(request, processId) { progress, _, _ -> onProgress(progress) }

        val files = workDir.listFiles().orEmpty().filter { it.isFile && it.length() > 0 }
        val thumbnail = files.firstOrNull { it.extension.equals("jpg", true) }
        val audio = files.firstOrNull { it != thumbnail && it.extension.lowercase() in AudioExtensions }
            ?: throw ExtractorException("Download finished but no audio file was produced", null)
        audio to thumbnail
    }

    fun cancel(processId: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
    }

    /** Updates yt-dlp from its GitHub releases. Blocking network call; returns a short status. */
    suspend fun update(): String = withContext(Dispatchers.IO) {
        awaitReady()
        val status = YoutubeDL.getInstance().updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
        Log.i(TAG, "yt-dlp update: $status, now ${version()}")
        status?.name ?: "UNKNOWN"
    }

    /** yt-dlp release tag after a runtime update, or null while still on the bundled copy. */
    fun version(): String? = runCatching { YoutubeDL.getInstance().version(context) }.getOrNull()

    private fun parseMeta(json: JSONObject) = TikTokMeta(
        id = json.optStringOrNull("id") ?: throw ExtractorException("Metadata has no id", null),
        webpageUrl = json.optStringOrNull("webpage_url"),
        // yt-dlp fills `title` with "TikTok video #<id>" when there is no caption; that placeholder
        // is worse than the spec's own "TikTok <id>" fallback, so only real captions count.
        description = json.optStringOrNull("description")
            ?: json.optStringOrNull("title")?.takeUnless { it.startsWith("TikTok video", ignoreCase = true) },
        uploader = json.optStringOrNull("uploader") ?: json.optStringOrNull("channel"),
        track = json.optStringOrNull("track"),
        artist = json.optStringOrNull("artist") ?: json.optStringOrNull("artists")?.let(::firstOfJsonArray),
        durationSeconds = if (json.has("duration") && !json.isNull("duration")) json.optDouble("duration") else null,
    )

    companion object {
        private const val TAG = "TmusicImport"
        private val AudioExtensions = setOf("m4a", "mp4", "aac", "mp3", "opus", "ogg", "webm", "flac", "wav")
    }
}

class ExtractorException(message: String, val stderr: String?) : Exception(message)

private fun JSONObject.optStringOrNull(key: String): String? =
    if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

/** `artists` comes back as a JSON array string like ["Name"]. */
private fun firstOfJsonArray(raw: String): String? =
    runCatching { org.json.JSONArray(raw).optString(0) }.getOrNull()?.takeIf { it.isNotBlank() }
