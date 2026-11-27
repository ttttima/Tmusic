package com.ttttima.tmusic.data.imports

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.ttttima.tmusic.data.db.ImportJob
import com.ttttima.tmusic.data.db.ImportState
import com.ttttima.tmusic.data.db.TmusicDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** Import jobs: the queue the UI shows, backed by WorkManager for the actual work. */
class ImportRepository(context: Context, db: TmusicDatabase) {
    private val jobs = db.importJobDao()
    private val workManager = WorkManager.getInstance(context)

    fun observeJobs(): Flow<List<ImportJob>> = jobs.observeAll()

    /** Records a job for [url] and schedules it. Returns the job id. */
    suspend fun enqueue(url: String): Long {
        val id = jobs.insert(ImportJob(url = url, createdAt = System.currentTimeMillis()))
        schedule(id)
        return id
    }

    suspend fun retry(jobId: Long) {
        jobs.setState(jobId, ImportState.QUEUED, 0, null)
        schedule(jobId)
    }

    suspend fun clearFinished() = jobs.clearFinished()

    /**
     * Jobs left QUEUED/RUNNING by a killed process with no matching live work become FAILED so
     * the user can retry them. Call once at startup.
     */
    suspend fun reconcile() {
        jobs.observeAll().first()
            .filter { it.state == ImportState.QUEUED || it.state == ImportState.RUNNING }
            .forEach { job ->
                val infos = workManager.getWorkInfosForUniqueWorkFlow(workName(job.id)).first()
                val alive = infos.any { !it.state.isFinished }
                if (!alive) jobs.setState(job.id, ImportState.FAILED, 0, "Interrupted. Tap Retry.")
            }
    }

    private fun schedule(jobId: Long) {
        val request = OneTimeWorkRequestBuilder<ImportWorker>()
            .setInputData(workDataOf(ImportWorker.KEY_JOB_ID to jobId))
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .addTag(ImportWorker.TAG)
            .build()
        workManager.enqueueUniqueWork(workName(jobId), ExistingWorkPolicy.REPLACE, request)
    }

    companion object {
        fun workName(jobId: Long) = "import-$jobId"
    }
}
