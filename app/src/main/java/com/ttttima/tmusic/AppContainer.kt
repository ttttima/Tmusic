package com.ttttima.tmusic

import android.content.Context
import com.ttttima.tmusic.data.LibraryRepository
import com.ttttima.tmusic.data.SettingsStore
import com.ttttima.tmusic.data.db.TmusicDatabase
import com.ttttima.tmusic.data.imports.ImportRepository
import com.ttttima.tmusic.data.imports.TikTokExtractor
import com.ttttima.tmusic.playback.PlaybackController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Hand-written dependency container (spec section 3: no DI framework). Created once in
 * [TmusicApp.onCreate]; ViewModels pull what they need from it via [appViewModelFactory].
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Lives as long as the process; for work that must outlive a screen. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: TmusicDatabase = TmusicDatabase.create(appContext)
    val library = LibraryRepository(database)
    val settings = SettingsStore(appContext)
    val extractor = TikTokExtractor(appContext)
    val imports = ImportRepository(appContext, database)
    val playback = PlaybackController(appContext, appScope)
    val updates = com.ttttima.tmusic.data.update.UpdateManager(appContext, appScope, playback.state)

    /** Published by PlaybackService once it has an audio session; null until then. */
    val equalizerInfo = kotlinx.coroutines.flow.MutableStateFlow<com.ttttima.tmusic.playback.EqDeviceInfo?>(null)
}
