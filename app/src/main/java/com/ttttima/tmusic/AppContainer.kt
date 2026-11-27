package com.ttttima.tmusic

import android.content.Context
import com.ttttima.tmusic.data.LibraryRepository
import com.ttttima.tmusic.data.SettingsStore
import com.ttttima.tmusic.data.db.TmusicDatabase

/**
 * Hand-written dependency container (spec section 3: no DI framework). Created once in
 * [TmusicApp.onCreate]; ViewModels pull what they need from it via [appViewModelFactory].
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: TmusicDatabase = TmusicDatabase.create(appContext)
    val library = LibraryRepository(database)
    val settings = SettingsStore(appContext)
}
