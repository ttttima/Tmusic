package com.ttttima.tmusic.data.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ttttima.tmusic.BuildConfig
import com.ttttima.tmusic.MainActivity
import com.ttttima.tmusic.R
import com.ttttima.tmusic.appContainer
import com.ttttima.tmusic.data.imports.ImportWorker
import java.io.File

/**
 * Result of an update install session. When Android insists on a confirmation (first update of a
 * copy a browser installed), its screen is shown; failures are reported back to [UpdateManager].
 */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        Log.i(UpdateManager.TAG, "Install status=$status message=$message")
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    context.startActivity(confirm)
                } catch (e: Exception) {
                    // App is in the background and may not start activities: ask via notification.
                    notify(
                        context, "Tap to finish updating Tmusic", "Android needs you to confirm this update once.",
                        PendingIntent.getActivity(context, 1, confirm, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
                    )
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // the process is replaced; PackageReplacedReceiver follows
            PackageInstaller.STATUS_FAILURE_ABORTED -> context.appContainer.updates.onInstallFailed("Update was cancelled.")
            else -> context.appContainer.updates.onInstallFailed(
                when (status) {
                    PackageInstaller.STATUS_FAILURE_STORAGE -> "Not enough storage to install the update."
                    PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                        "This update doesn't match the installed app (was it installed from Android Studio?)."
                    else -> "Couldn't install the update."
                },
            )
        }
    }
}

/** Runs in the new version right after an update: tidy up and say so. */
class PackageReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        File(context.cacheDir, "updates").deleteRecursively()
        notify(
            context, "Tmusic updated to ${BuildConfig.VERSION_NAME}", "Tap to open.",
            PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
    }
}

private const val CHANNEL_UPDATES = "updates"

private fun notify(context: Context, title: String, text: String, tap: PendingIntent) {
    if (!ImportWorker.canNotify(context)) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_UPDATES, "App updates", NotificationManager.IMPORTANCE_DEFAULT),
        )
    }
    val notification = NotificationCompat.Builder(context, CHANNEL_UPDATES)
        .setSmallIcon(R.drawable.ic_stat_tmusic)
        .setContentTitle(title)
        .setContentText(text)
        .setContentIntent(tap)
        .setAutoCancel(true)
        .build()
    try {
        NotificationManagerCompat.from(context).notify(900_001, notification)
    } catch (_: SecurityException) {
    }
}
