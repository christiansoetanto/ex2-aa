package com.ex2aa.tube

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.media.browse.MediaBrowser.MediaItem
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.os.Process
import android.service.media.MediaBrowserService.BrowserRoot
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileNotFoundException

/** The music screen Android Auto shows while driving. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DrivingScreenTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val library get() = CarPlayer.library
    private val half = Video("aaaaaaaaaaa", "Lagu Anak Balonku", 60, 200)
    private val done = Video("bbbbbbbbbbb", "Rain Sounds", 199, 200)
    private val queued = Video("ccccccccccc", "Go Concurrency Talk")

    @Before
    fun fill() {
        CarPlayer.init(context)
        clear()
        library.watched(done)
        library.watched(half)
        library.enqueue(queued)
        library.toggleFavorite(done)
    }

    @After
    fun clear() {
        library.clearHistory()
        library.queue.forEach { library.removeFromQueue(it.id) }
        library.favorites.forEach { library.toggleFavorite(it) }
    }

    private fun ids(parent: String) =
        CarMenu.children(context, library, parent)!!.map { it.mediaId }

    @Test
    fun atMostFourTabsAndOnlyListsAtTheTop() {
        val tabs = CarMenu.children(context, library, CarMenu.ROOT)!!
        assertTrue(tabs.size <= 4)
        assertTrue(tabs.all { it.flags == MediaItem.FLAG_BROWSABLE })
        assertEquals(CarMenu.lists, tabs.map { it.mediaId })
    }

    @Test
    fun listsHoldTheRightVideos() {
        assertEquals(listOf(half.id), ids("CONTINUE"))
        assertEquals(listOf(queued.id), ids("QUEUE"))
        assertEquals(listOf(done.id), ids("FAVORITES"))
        assertEquals(listOf(half.id, done.id), ids("HISTORY"))
        assertNull(CarMenu.children(context, library, "nonsense"))
        val item = CarMenu.children(context, library, "QUEUE")!!.single()
        assertEquals(MediaItem.FLAG_PLAYABLE, item.flags)
        assertEquals("content", item.description.iconUri!!.scheme)
    }

    @Test
    fun voiceFindsKnownVideosOnly() {
        assertEquals(half.id, CarMenu.search(library, "balonku lagu")?.id)
        assertEquals(60, CarMenu.search(library, "Balonku")?.positionSec)
        assertNull(CarMenu.search(library, "something else"))
        assertNull(CarMenu.search(library, "  "))
    }

    @Test
    fun onlyThePhonesOwnSystemMayReadTheLists() {
        val service = Robolectric.buildService(PlaybackService::class.java).create().get()
        fun install(name: String, appUid: Int, system: Boolean) {
            shadowOf(context.packageManager).installPackage(PackageInfo().apply {
                packageName = name
                applicationInfo = ApplicationInfo().apply {
                    packageName = name
                    uid = appUid
                    flags = if (system) ApplicationInfo.FLAG_SYSTEM else 0
                }
            })
            shadowOf(context.packageManager).setPackagesForUid(appUid, name)
        }
        install("com.google.android.projection.gearhead", 10_100, system = true)
        install("com.example.nosy", 10_200, system = false)

        assertEquals(CarMenu.ROOT, service.onGetRoot("com.google.android.projection.gearhead", 10_100, null)?.rootId)
        assertNull(service.onGetRoot("com.example.nosy", 10_200, null))
        // Pretending to be Android Auto does not help.
        assertNull(service.onGetRoot("com.google.android.projection.gearhead", 10_200, null))
        val recent = Bundle().apply { putBoolean(BrowserRoot.EXTRA_RECENT, true) }
        assertEquals(CarMenu.EMPTY, service.onGetRoot(context.packageName, Process.myUid(), recent)?.rootId)
    }

    @Test
    fun startsSilentAndReportsProblemsWithNoScreenOpen() {
        val service = Robolectric.buildService(PlaybackService::class.java).create()
        shadowOf(Looper.getMainLooper()).idle()
        assertNotNull(service.get().sessionToken)
        assertEquals(PlaybackState.STATE_NONE, service.get().lastState?.state)
        assertFalse(CarPlayer.playing)
        assertFalse(PlaybackService.running)

        CarPlayer.fail(R.string.not_in_lists)
        shadowOf(Looper.getMainLooper()).idle()
        val state = service.get().lastState!!
        assertEquals(PlaybackState.STATE_ERROR, state.state)
        assertEquals(context.getString(R.string.not_in_lists), state.errorMessage)
        val needed = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_STOP or
            PlaybackState.ACTION_PLAY_FROM_MEDIA_ID or PlaybackState.ACTION_PLAY_FROM_SEARCH
        assertEquals(needed, state.actions and needed)
        service.destroy()
    }

    @Test
    fun coversComeOnlyFromVideoIds() {
        val provider = Robolectric.setupContentProvider(Thumbnails::class.java)
        for (bad in listOf("cover/..%2F..%2Fshared_prefs", "cover/short", "other/x/aaaaaaaaaaa", "aaaaaaaaaaa")) {
            assertThrows(FileNotFoundException::class.java) {
                provider.openFile(Uri.parse("content://com.ex2aa.tube.thumbnails/$bad"), "r")
            }
        }
        File(context.cacheDir, "cover-aaaaaaaaaaa.jpg").writeText("jpeg")
        provider.openFile(Thumbnails.uri("aaaaaaaaaaa"), "r").use { assertEquals(4, it.statSize) }
        assertThrows(FileNotFoundException::class.java) { provider.openFile(Thumbnails.uri("aaaaaaaaaaa"), "w") }
    }

    @Test
    fun coversLoseTheirBlackBars() {
        val cut = Thumbnails.withoutBars(Bitmap.createBitmap(480, 360, Bitmap.Config.ARGB_8888))
        assertEquals(480 to 270, cut.width to cut.height)
        val wide = Thumbnails.withoutBars(Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888))
        assertEquals(320 to 180, wide.width to wide.height)
    }
}
