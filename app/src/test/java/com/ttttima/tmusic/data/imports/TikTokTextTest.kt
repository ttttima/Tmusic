package com.ttttima.tmusic.data.imports

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokTextTest {

    // --- default names (spec 6.1) ---------------------------------------------------------------

    private fun meta(
        track: String? = null,
        artist: String? = null,
        description: String? = null,
        uploader: String? = "someone",
    ) = TikTokMeta(
        id = "7300000000000000000", webpageUrl = null, description = description,
        uploader = uploader, track = track, artist = artist, durationSeconds = 30.0,
    )

    @Test fun realTrackName_isUsedWithItsArtist() {
        val n = defaultNames(meta(track = "Espresso", artist = "Sabrina Carpenter"))
        assertEquals("Espresso", n.title)
        assertEquals("Sabrina Carpenter", n.artist)
    }

    @Test fun originalSound_fallsBackToCaptionWithoutHashtags() {
        val n = defaultNames(meta(track = "original sound - someone", description = "late night drive vibes #fyp #cars @friend"))
        assertEquals("late night drive vibes", n.title)
        assertEquals("@someone", n.artist)
    }

    @Test fun longCaption_isCutOnAWordBoundary() {
        val caption = "this is a really long caption that keeps going well past the sixty character limit for titles"
        val title = defaultNames(meta(description = caption)).title
        assertTrue(title, title.length <= 61)
        assertTrue(title, title.endsWith("…"))
        assertTrue(title, !title.removeSuffix("…").endsWith(" "))
    }

    @Test fun nothingUsable_fallsBackToId() {
        val n = defaultNames(meta(track = "original sound", description = "#fyp #viral", uploader = null))
        assertEquals("TikTok 7300000000000000000", n.title)
        assertEquals("TikTok", n.artist)
    }

    @Test fun uploaderAlreadyWithAt_isNotDoubled() =
        assertEquals("@dj", defaultNames(meta(uploader = "@dj")).artist)

    // --- readable errors --------------------------------------------------------------------------

    @Test fun unsupportedUrl() = assertEquals(
        "This link isn't a TikTok video.",
        readableError("ERROR: Unsupported URL: https://www.tiktok.com/foo"),
    )

    @Test fun network() = assertEquals(
        "Couldn't reach TikTok. Check your connection and try again.",
        readableError("WARNING: x\nERROR: [TikTok] 123: Unable to download webpage: <urlopen error>"),
    )

    @Test fun unknownError_keepsYtDlpsLastLine() = assertEquals(
        "Something odd happened",
        readableError("WARNING: ignore me\nERROR: [TikTok] Something odd happened"),
    )

    @Test fun emptyError() = assertEquals("Import failed.", readableError(""))

    @Test fun regionBlocked() = assertEquals(
        "TikTok won't share this video. It may be removed, private, or blocked in your region.",
        readableError("ERROR: [TikTok] 7107337212743830830: Your IP address is blocked from accessing this post"),
    )

    @Test fun unknownError_dropsVideoIdPrefix() = assertEquals(
        "Some new failure",
        readableError("ERROR: [TikTok] 7107337212743830830: Some new failure"),
    )

    // --- link extraction (fuller cases come with the share target in Phase 4) -------------------

    @Test fun findsLinkInsideShareSentence() = assertEquals(
        "https://vm.tiktok.com/ZMabc123/",
        extractTikTokUrl("Check out this video! https://vm.tiktok.com/ZMabc123/ via TikTok"),
    )

    @Test fun ignoresNonTikTokLinks() = assertNull(extractTikTokUrl("https://example.com/x"))
}
