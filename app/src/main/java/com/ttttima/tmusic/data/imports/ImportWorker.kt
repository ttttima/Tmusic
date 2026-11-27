package com.ttttima.tmusic.data.imports

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.ttttima.tmusic.MainActivity
import com.ttttima.tmusic.R
import com.ttttima.tmusic.appContainer
import com.ttttima.tmusic.data.db.ImportState
import com.ttttima.tmusic.data.db.Track
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Imports one TikTok link (spec 6.1). Runs as foreground work so it survives the app being
 * swiped away. On failure it updates yt-dlp once and retries once before giving up.
 */
class ImportWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val container = context.appContainer
    private val jobs = container.database.importJobDao()
    private val tracks = container.database.trackDao()
    private val extractor = container.extractor
    private val jobId = inputData.getLong(KEY_JOB_ID, -1)
    private val notificationId = (NOTIFICATION_BASE + jobId).toInt()

    private sealed interface Outcome {
        data class Added(val track: Track) : Outcome
        data class Duplicate(val track: Track) : Outcome
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = foregroundInfo(null, 0)

    override suspend fun doWork(): Result {
        val job = jobs.getById(jobId) ?: return Result.failure()
        ensureChannels(applicationContext)
        runCatching { setForeground(foregroundInfo(job.title, 0)) }
        jobs.setState(jobId, ImportState.RUNNING, 0, null)

        val outcome = try {
            extractor.awaitReady()
            try {
                runPipeline(job.url)
            } catch (e: CancellationException) {
                throw e
            } catch (first: Exception) {
                Log.w(TAG, "Import failed, updating yt-dlp and retrying once", first)
                runCatching { extractor.update() }
                jobs.setProgress(jobId, 0)
                runPipeline(job.url)
            }
        } catch (e: CancellationException) {
            extractor.cancel(processId())
            jobs.setState(jobId, ImportState.FAILED, 0, "Cancelled.")
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Import failed for ${job.url}", e)
            val message = readableError(errorText(e))
            jobs.setState(jobId, ImportState.FAILED, 0, message)
            notifyResult("Import failed", message)
            return Result.failure()
        } finally {
            workDir().deleteRecursively()
        }

        when (outcome) {
            is Outcome.Added -> {
                jobs.markDone(jobId, outcome.track.id)
                notifyResult("Added: ${outcome.track.title}", outcome.track.artist)
            }
            is Outcome.Duplicate -> {
                jobs.markDone(jobId, outcome.track.id)
                jobs.setTitle(jobId, outcome.track.title)
                jobs.setState(jobId, ImportState.DONE, 100, "Already in library")
                notifyResult("Already in library", outcome.track.title)
            }
        }
        return Result.success()
    }

    private suspend fun runPipeline(url: String): Outcome {
        // 1. Metadata first: gives the real id (short links resolve here) for the duplicate check.
        val meta = extractor.fetchInfo(url)
        tracks.findBySourceId(meta.id)?.let { return Outcome.Duplicate(it) }
        val names = defaultNames(meta)
        jobs.setTitle(jobId, names.title)
        jobs.setProgress(jobId, 10)
        updateNotification(names.title, 10)

        // 2. Download into a private scratch dir, then move into the library.
        var lastReported = 10
        val (audio, thumb) = extractor.downloadAudio(url, workDir(), processId()) { p ->
            val pct = (10 + p.coerceIn(0f, 100f) * 0.85f).toInt()
            if (pct >= lastReported + 3) {
                lastReported = pct
                reportProgressBlocking(names.title, pct)
            }
        }

        val stored = withContext(Dispatchers.IO) {
            val audioDir = File(applicationContext.filesDir, "audio").apply { mkdirs() }
            val coverDir = File(applicationContext.filesDir, "covers").apply { mkdirs() }
            val audioOut = moveInto(audio, File(audioDir, "${meta.id}.${audio.extension.lowercase()}"))
            val coverOut = thumb?.let { moveInto(it, File(coverDir, "${meta.id}.jpg")) }
            logStreamInfo(audioOut)
            Triple(audioOut, coverOut, probeDurationMs(audioOut))
        }
        val (audioFile, coverFile, probedMs) = stored
        val durationMs = probedMs ?: meta.durationSeconds?.let { (it * 1000).toLong() } ?: 0L

        val track = Track(
            sourceId = meta.id,
            sourceUrl = meta.webpageUrl ?: url,
            title = names.title,
            artist = names.artist,
            filePath = audioFile.absolutePath,
            coverPath = coverFile?.absolutePath,
            durationMs = durationMs,
            addedAt = System.currentTimeMillis(),
        )
        val id = try {
            tracks.insert(track)
        } catch (e: android.database.sqlite.SQLiteConstraintException) {
            // Raced with another import of the same video; keep the first one.
            return Outcome.Duplicate(tracks.findBySourceId(meta.id) ?: throw e)
        }
        return Outcome.Added(track.copy(id = id))
    }

    private fun workDir() = File(applicationContext.cacheDir, "imports/$jobId")
    private fun processId() = "import-$jobId"

    private fun errorText(e: Throwable): String? = when (e) {
        is ExtractorException -> e.stderr ?: e.message
        is YoutubeDLException -> e.message
        is YoutubeDL.CanceledException -> "Cancelled."
        else -> e.message
    }

    // --- progress plumbing -------------------------------------------------------------------

    /** The yt-dlp callback is a plain (non-suspending) lambda on yt-dlp's IO thread. */
    private fun reportProgressBlocking(title: String, pct: Int) {
        kotlinx.coroutines.runBlocking {
            jobs.setProgress(jobId, pct)
            updateNotification(title, pct)
        }
    }

    private fun foregroundInfo(title: String?, progress: Int): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_stat_tmusic)
            .setContentTitle(title ?: "Adding to Tmusic")
            .setContentText("Importing audio…")
            .setProgress(100, progress, progress == 0)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openAppIntent())
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private suspend fun updateNotification(title: String, progress: Int) {
        runCatching { setForeground(foregroundInfo(title, progress)) }
    }

    private fun notifyResult(title: String, text: String) {
        if (!canNotify(applicationContext)) return
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_RESULTS)
            .setSmallIcon(R.drawable.ic_stat_tmusic)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()
        try {
            NotificationManagerCompat.from(applicationContext).notify(notificationId + RESULT_OFFSET, notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call; nothing to do.
        }
    }

    private fun openAppIntent() = android.app.PendingIntent.getActivity(
        applicationContext, 0,
        Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val KEY_JOB_ID = "jobId"
        const val TAG = "TmusicImport"
        private const val CHANNEL_PROGRESS = "imports"
        private const val CHANNEL_RESULTS = "import_results"
        private const val NOTIFICATION_BASE = 10_000L
        private const val RESULT_OFFSET = 500_000

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_PROGRESS, "Imports in progress", NotificationManager.IMPORTANCE_LOW),
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_RESULTS, "Import results", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }

        fun canNotify(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
    }
}

private fun moveInto(source: File, target: File): File {
    if (target.exists()) target.delete()
    if (!source.renameTo(target)) {
        source.copyTo(target, overwrite = true)
        source.delete()
    }
    return target
}

private fun probeDurationMs(file: File): Long? = runCatching {
    MediaMetadataRetriever().use { r ->
        r.setDataSource(file.absolutePath)
        r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
    }
}.getOrNull()

/** Logs codec, bitrate and sample rate so imports can be checked against the spec. */
private fun logStreamInfo(file: File) {
    runCatching {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (!mime.startsWith("audio/")) continue
                val rate = if (f.containsKey(MediaFormat.KEY_SAMPLE_RATE)) f.getInteger(MediaFormat.KEY_SAMPLE_RATE) else -1
                val channels = if (f.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) f.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else -1
                val bitrate = if (f.containsKey(MediaFormat.KEY_BIT_RATE)) f.getInteger(MediaFormat.KEY_BIT_RATE) else -1
                val durUs = if (f.containsKey(MediaFormat.KEY_DURATION)) f.getLong(MediaFormat.KEY_DURATION) else -1
                val avgKbps = if (durUs > 0) file.length() * 8 * 1000 / durUs else -1
                Log.i(
                    "TmusicImport",
                    "Imported ${file.name}: mime=$mime sampleRate=$rate channels=$channels " +
                        "bitrate=$bitrate avgKbps=$avgKbps size=${file.length()}",
                )
            }
        } finally {
            extractor.release()
        }
    }
}
