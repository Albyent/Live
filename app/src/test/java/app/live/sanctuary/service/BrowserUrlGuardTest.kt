package app.live.sanctuary.service

import app.live.sanctuary.domain.BlockedDomainModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowserUrlGuardTest {

    private val defaultRules = listOf(
        BlockedDomainModel(domain = "youtube.com", pathPrefix = "/shorts", isEnabled = true),
        BlockedDomainModel(domain = "instagram.com", pathPrefix = "", isEnabled = true),
        BlockedDomainModel(domain = "tiktok.com", pathPrefix = "", isEnabled = true),
        BlockedDomainModel(domain = "reddit.com", pathPrefix = "/r/popular", isEnabled = false)
    )

    @Test
    fun blocksYoutubeShortsWithAndWithoutSchemesAndPrefixes() {
        assertEquals(
            "youtube.com/shorts",
            BrowserUrlGuard.findBlockedDomain("https://youtube.com/shorts", defaultRules)
        )
        assertEquals(
            "youtube.com/shorts",
            BrowserUrlGuard.findBlockedDomain("https://www.youtube.com/shorts/abc123XYZ", defaultRules)
        )
        assertEquals(
            "youtube.com/shorts",
            BrowserUrlGuard.findBlockedDomain("m.youtube.com/shorts/123?feature=share", defaultRules)
        )
        assertEquals(
            "youtube.com/shorts",
            BrowserUrlGuard.findBlockedDomain("http://mobile.youtube.com:443/SHORTS/999#top", defaultRules)
        )
    }

    @Test
    fun allowsNormalYoutubeWatchAndSearchUrls() {
        assertNull(
            BrowserUrlGuard.findBlockedDomain("https://www.youtube.com/watch?v=dQw4w9WgXcQ", defaultRules)
        )
        assertNull(
            BrowserUrlGuard.findBlockedDomain("m.youtube.com/watch?v=sermon123", defaultRules)
        )
        assertNull(
            BrowserUrlGuard.findBlockedDomain("https://youtube.com/results?search_query=psalm+23", defaultRules)
        )
        // Path prefix boundary check: "/shortstory" must NOT match "/shorts".
        assertNull(
            BrowserUrlGuard.findBlockedDomain("https://youtube.com/shortstory/123", defaultRules)
        )
    }

    @Test
    fun blocksFullDomainAcrossSubdomainsAndPaths() {
        assertEquals(
            "instagram.com",
            BrowserUrlGuard.findBlockedDomain("https://www.instagram.com/", defaultRules)
        )
        assertEquals(
            "instagram.com",
            BrowserUrlGuard.findBlockedDomain("m.instagram.com/reels/xyz", defaultRules)
        )
        assertEquals(
            "instagram.com",
            BrowserUrlGuard.findBlockedDomain("https://l.instagram.com/?u=example", defaultRules)
        )
        assertEquals(
            "tiktok.com",
            BrowserUrlGuard.findBlockedDomain("https://www.tiktok.com/@creator/video/12345", defaultRules)
        )
    }

    @Test
    fun allowsBibleAndNonBlockedDomainsAndSearchQueries() {
        assertNull(BrowserUrlGuard.findBlockedDomain("https://www.bible.com/bible/59/PSA.23.ESV", defaultRules))
        assertNull(BrowserUrlGuard.findBlockedDomain("biblegateway.com/passage/?search=Psalm+46", defaultRules))
        assertNull(BrowserUrlGuard.findBlockedDomain("morning bible verses", defaultRules))
        assertNull(BrowserUrlGuard.findBlockedDomain("chrome://newtab", defaultRules))
        assertNull(BrowserUrlGuard.findBlockedDomain("", defaultRules))
    }

    @Test
    fun ignoresDisabledRules() {
        assertNull(
            BrowserUrlGuard.findBlockedDomain("https://www.reddit.com/r/popular/hot", defaultRules)
        )
    }

    @Test
    fun doesNotFalseMatchSuffixOfDifferentDomain() {
        assertNull(
            BrowserUrlGuard.findBlockedDomain("https://notinstagram.com/feed", defaultRules)
        )
        assertNull(
            BrowserUrlGuard.findBlockedDomain("https://fakeyoutube.com/shorts/123", defaultRules)
        )
    }
}
