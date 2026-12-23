package com.ex2aa.tube

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LibraryTest {
    private val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("test", Context.MODE_PRIVATE)
    private val library = Library(prefs)
    private val a = Video("a", "Video \"A\"", 100, 600)
    private val b = Video("b", "B", 50, 300)

    @Before
    fun clear() = prefs.edit().clear().commit().let { }

    @Test
    fun everythingSurvivesARestart() {
        library.watched(a)
        library.toggleFavorite(b)
        library.enqueue(b)
        library.useDesktopSite(false)
        val restarted = Library(prefs)
        assertEquals(listOf(a), restarted.history)
        assertEquals(listOf(b), restarted.favorites)
        assertEquals(listOf(b), restarted.queue)
        assertFalse(restarted.desktopSite)
    }

    @Test
    fun historyIsNewestFirstWithoutRepeats() {
        library.watched(a)
        library.watched(b)
        library.watched(a.copy(positionSec = 200))
        assertEquals(listOf("a", "b"), library.history.map { it.id })
        assertEquals(200, library.history.first().positionSec)
    }

    @Test
    fun anAdDoesNotOverwriteThePosition() {
        library.watched(a.copy(positionSec = 3, durationSec = 15)) // Ad before the first play.
        library.watched(a)
        library.watched(a.copy(positionSec = 5, durationSec = 15)) // Ad in the middle.
        assertEquals(listOf(a), library.history)
    }

    @Test
    fun continueWatchingSkipsFinishedVideos() {
        library.watched(a)
        library.watched(b.copy(positionSec = 295))
        assertEquals(a, library.continueWatching)
        library.removeFromHistory("a")
        assertNull(library.continueWatching)
    }

    @Test
    fun resumesOnlyWhenItMakesSense() {
        assertEquals(100, a.resumeSec)
        assertEquals(0, a.copy(positionSec = 5).resumeSec)
        assertEquals(0, a.copy(positionSec = 598).resumeSec)
    }

    @Test
    fun signInIsUnknownUntilReported() {
        assertNull(library.signedIn)
        library.signedIn(true)
        assertEquals(true, Library(prefs).signedIn)
        library.signedIn(false)
        assertEquals(false, Library(prefs).signedIn)
    }

    @Test
    fun favoriteToggles() {
        library.toggleFavorite(a)
        assertTrue(library.isFavorite("a"))
        library.toggleFavorite(a)
        assertFalse(library.isFavorite("a"))
    }

    @Test
    fun damagedDataStartsEmpty() {
        prefs.edit().putString("history", "not json").commit()
        assertTrue(Library(prefs).history.isEmpty())
    }
}
