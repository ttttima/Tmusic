package com.ttttima.tmusic

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.ttttima.tmusic.data.imports.extractTikTokUrl
import kotlinx.coroutines.launch

/**
 * Share target for TikTok (spec 6.2). Invisible: it pulls the TikTok link out of the shared text,
 * queues an import, shows a toast and finishes at once, so the user lands back in TikTok.
 */
class ShareReceiverActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handle(intent)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun handle(intent: Intent?) {
        val text = if (intent?.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT) ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
        } else {
            null
        }
        val url = extractTikTokUrl(text)
        if (url == null) {
            Toast.makeText(this, "No TikTok link found", Toast.LENGTH_SHORT).show()
            return
        }
        val container = appContainer
        // The activity is gone in a moment; the app scope outlives it.
        container.appScope.launch { container.imports.enqueue(url) }
        Toast.makeText(this, "Adding to Tmusic…", Toast.LENGTH_SHORT).show()
    }
}
