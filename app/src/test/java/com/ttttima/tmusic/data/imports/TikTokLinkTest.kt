package com.ttttima.tmusic.data.imports

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 6.2: the share text TikTok sends is rarely a clean URL. */
class TikTokLinkTest {

    @Test fun bareShortLink() = assertEquals(
        "https://vm.tiktok.com/ZMh3kLpQ7/",
        extractTikTokUrl("https://vm.tiktok.com/ZMh3kLpQ7/"),
    )

    @Test fun sentenceContainingLink() = assertEquals(
        "https://vt.tiktok.com/ZSabc123/",
        extractTikTokUrl("Check out @someone's video! #TikTok https://vt.tiktok.com/ZSabc123/ Download TikTok now"),
    )

    @Test fun fullLinkWithTrackingParams_isKeptWhole() = assertEquals(
        "https://www.tiktok.com/@user.name/video/7300000000000000000?is_from_webapp=1&sender_device=pc&web_id=123",
        extractTikTokUrl("https://www.tiktok.com/@user.name/video/7300000000000000000?is_from_webapp=1&sender_device=pc&web_id=123"),
    )

    @Test fun twoLinks_returnsTheFirst() = assertEquals(
        "https://vm.tiktok.com/FIRST/",
        extractTikTokUrl("one https://vm.tiktok.com/FIRST/ and two https://vm.tiktok.com/SECOND/"),
    )

    @Test fun nonTikTokLinkFirst_isSkipped() = assertEquals(
        "https://www.tiktok.com/@a/video/1",
        extractTikTokUrl("see https://example.com/page then https://www.tiktok.com/@a/video/1"),
    )

    @Test fun onlyNonTikTokLink() = assertNull(extractTikTokUrl("https://youtube.com/watch?v=abc"))

    @Test fun lookalikeHost_isRejected() = assertNull(extractTikTokUrl("https://nottiktok.com/x https://tiktok.com.evil.io/y"))

    @Test fun emptyText() {
        assertNull(extractTikTokUrl(""))
        assertNull(extractTikTokUrl("   "))
        assertNull(extractTikTokUrl(null))
    }

    @Test fun trailingPunctuation_isTrimmed() = assertEquals(
        "https://vm.tiktok.com/ZMabc/",
        extractTikTokUrl("watch this (https://vm.tiktok.com/ZMabc/)."),
    )

    @Test fun bareDomainAndMobileHost() {
        assertEquals("https://tiktok.com/@a/video/1", extractTikTokUrl("https://tiktok.com/@a/video/1"))
        assertEquals("https://m.tiktok.com/v/1.html", extractTikTokUrl("http text https://m.tiktok.com/v/1.html"))
    }

    @Test fun uppercaseScheme() = assertEquals(
        "HTTPS://VM.TIKTOK.COM/ZM1/",
        extractTikTokUrl("HTTPS://VM.TIKTOK.COM/ZM1/"),
    )
}
