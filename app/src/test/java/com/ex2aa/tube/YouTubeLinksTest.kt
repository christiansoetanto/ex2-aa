package com.ex2aa.tube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeLinksTest {
    private val watch = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"

    @Test
    fun videoLinksBecomeDesktopWatchPages() {
        listOf(
            "https://youtu.be/dQw4w9WgXcQ?si=abc",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&si=abc",
            "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://youtube.com/shorts/dQw4w9WgXcQ?feature=share",
            "https://www.youtube.com/live/dQw4w9WgXcQ",
            "Look at this: https://youtu.be/dQw4w9WgXcQ",
        ).forEach { assertEquals(it, watch, YouTubeLinks.toCarUrl(it)) }
    }

    @Test
    fun keepsPlaylistAndTimestamp() {
        assertEquals(
            "$watch&list=PL123&t=42s",
            YouTubeLinks.toCarUrl("https://youtu.be/dQw4w9WgXcQ?t=42s&list=PL123"),
        )
    }

    @Test
    fun otherYouTubePagesKeepTheirPath() {
        assertEquals(
            "https://www.youtube.com/playlist?list=PL123",
            YouTubeLinks.toCarUrl("https://m.youtube.com/playlist?list=PL123"),
        )
        assertEquals("https://www.youtube.com/@geely", YouTubeLinks.toCarUrl("https://youtube.com/@geely"))
    }

    @Test
    fun plainTextBecomesASearch() {
        assertEquals(
            "https://www.youtube.com/results?search_query=geely+ex2+%26+review",
            YouTubeLinks.toCarUrl(" geely ex2 & review "),
        )
        assertEquals(YouTubeLinks.HOME, YouTubeLinks.toCarUrl("  "))
    }

    @Test
    fun rejectsLinksThatAreNotYouTube() {
        assertNull(YouTubeLinks.toCarUrl("https://example.com/watch?v=dQw4w9WgXcQ"))
        assertNull(YouTubeLinks.toCarUrl("https://youtube.com.evil.example/watch?v=dQw4w9WgXcQ"))
        assertNull(YouTubeLinks.toCarUrl("https://youtu.be/bad"))
    }

    @Test
    fun signInEndsOnlyOnYouTubeItself() {
        assertTrue(YouTubeLinks.isSignInFinished("https://www.youtube.com/"))
        assertTrue(YouTubeLinks.isSignInFinished("https://m.youtube.com/?app=m"))
        assertFalse(YouTubeLinks.isSignInFinished("https://accounts.google.com/v3/signin/identifier"))
        assertFalse(YouTubeLinks.isSignInFinished("https://accounts.youtube.com/accounts/SetSID?x=1"))
        assertFalse(YouTubeLinks.isSignInFinished("https://www.youtube.com/signin?next=%2F"))
        assertFalse(YouTubeLinks.isSignInFinished("about:blank"))
        assertFalse(YouTubeLinks.isSignInFinished(null))
    }

    @Test
    fun hostCheckIsNotASuffixMatch() {
        assertTrue(YouTubeLinks.isYouTubeHost("m.youtube.com"))
        assertFalse(YouTubeLinks.isYouTubeHost("notyoutube.com"))
        assertFalse(YouTubeLinks.isYouTubeHost(null))
    }
}
