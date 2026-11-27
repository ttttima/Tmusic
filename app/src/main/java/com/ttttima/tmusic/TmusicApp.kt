package com.ttttima.tmusic

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ttttima.tmusic.data.imports.ImportWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TmusicApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ImportWorker.ensureChannels(this)

        container.appScope.launch(Dispatchers.IO) {
            // Unpacks Python and yt-dlp on first run; takes a few seconds, so never on the main thread.
            container.extractor.initialize()
            runCatching { container.imports.reconcile() }
                .onFailure { Log.w("TmusicApp", "Import reconcile failed", it) }
            updateExtractorIfDue()
        }
    }

    /** Spec 6.1: refresh yt-dlp in the background at most once a day. Failures are silent. */
    private suspend fun updateExtractorIfDue() {
        val now = System.currentTimeMillis()
        val last = container.settings.lastExtractorUpdate()
        if (now - last < DAY_MS) return
        runCatching { container.extractor.update() }
            .onSuccess { container.settings.setLastExtractorUpdate(now) }
            .onFailure { Log.w("TmusicApp", "Daily yt-dlp update failed", it) }
    }

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as TmusicApp).container

/** Builds a ViewModel factory that hands the [AppContainer] to `create`. */
inline fun <reified VM : ViewModel> appViewModelFactory(
    crossinline create: CreationExtras.(AppContainer) -> VM,
) = viewModelFactory {
    initializer {
        val app = this[APPLICATION_KEY] as TmusicApp
        create(app.container)
    }
}
