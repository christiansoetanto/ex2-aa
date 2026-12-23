package com.ex2aa.tube

import android.content.ComponentName
import android.app.SearchManager
import android.content.Intent
import android.provider.MediaStore
import android.view.MotionEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Runs the phone screens and reads the merged manifest. The browser engine itself cannot run here. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h2000dp")
class PhoneActivityTest {
    @get:Rule
    val compose = createEmptyComposeRule()
    private val context get() = RuntimeEnvironment.getApplication()
    private val video = "https://youtu.be/dQw4w9WgXcQ"

    @After
    fun closeCar() {
        CarPlayer.init(context)
        CarPlayer.carStopped()
        CarPlayer.library.queue.forEach { CarPlayer.library.removeFromQueue(it.id) }
    }

    private fun open(intent: Intent = Intent(context, PhoneActivity::class.java)) {
        Robolectric.buildActivity(PhoneActivity::class.java, intent).setup()
    }

    private fun share(target: String, text: String) = Intent(Intent.ACTION_SEND)
        .setComponent(ComponentName(context, target))
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, text)
        .putExtra(Intent.EXTRA_SUBJECT, "A title")

    private fun launchers(category: String): List<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(category).setPackage(context.packageName)
        return context.packageManager.queryIntentActivities(intent, 0).map { it.activityInfo.name }
    }

    @Test
    fun eachLauncherOpensItsOwnScreen() {
        assertEquals(
            listOf(CarActivity::class.java.name),
            launchers("android.intent.category.CAR_LAUNCHER"),
        )
        assertEquals(listOf(PhoneActivity::class.java.name), launchers(Intent.CATEGORY_LAUNCHER))
    }

    @Test
    fun remoteFollowsTheCarScreen() {
        open()
        compose.onNodeWithText("Remote").performClick()
        compose.onNodeWithContentDescription("Play").assertIsNotEnabled()
        compose.onNodeWithText("Fullscreen").assertIsNotEnabled()
        CarPlayer.carStarted()
        compose.onNodeWithText("Car screen is open").assertIsDisplayed()
        // The car shows its home and nothing plays yet.
        compose.onNodeWithContentDescription("Play").assertIsNotEnabled()
    }

    @Test
    fun nextWorksFromTheQueue() {
        open()
        CarPlayer.library.enqueue(Video("dQw4w9WgXcQ", "Queued"))
        CarPlayer.carStarted()
        compose.onNodeWithText("Remote").performClick()
        compose.onNodeWithContentDescription("Next").assertIsEnabled().performClick()
        assertTrue(CarPlayer.library.queue.isEmpty())
    }

    @Test
    fun sharedVideoWaitsForTheCarScreen() {
        open(share(PhoneActivity::class.java.name, video))
        assertTrue(CarPlayer.hasPending)
        compose.onNodeWithText("Ready to open").assertIsDisplayed()
    }

    @Test
    fun unknownSpokenVideoBecomesASearchForTheCar() {
        open(Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
            .setClass(context, PhoneActivity::class.java).putExtra(SearchManager.QUERY, "go talks"))
        assertTrue(CarPlayer.hasPending)
        assertFalse(CarPlayer.audioOnly)
    }

    @Test
    fun sharingToTheQueueDoesNotPlay() {
        open(share(PhoneActivity.QUEUE_SHARE, video))
        assertEquals(listOf(Video("dQw4w9WgXcQ", "A title")), CarPlayer.library.queue)
        compose.onNodeWithText("A title").assertIsDisplayed()
    }

    @Test
    fun settingsShowTheAccountAndAskBeforeSigningOut() {
        CarPlayer.init(context)
        CarPlayer.library.signedIn(true)
        open()
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Signed in to Google").assertIsDisplayed()
        compose.onNodeWithText("Sign out").performClick()
        compose.onNodeWithText("Sign out of Google?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        CarPlayer.library.signedIn(false)
        compose.onNodeWithText("Sign in to Google").assertIsDisplayed()
    }

    @Test
    fun badLinkStaysInTheBox() {
        open()
        compose.onNodeWithText("Remote").performClick()
        compose.onNodeWithContentDescription("Search YouTube or paste a link")
            .performTextInput("https://example.com/")
        compose.onNodeWithContentDescription("Send to car").performClick()
        compose.onNodeWithText("https://example.com/").assertIsDisplayed()
    }

    @Test
    fun touchpadScalesToTheCarScreen() {
        val touch = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 100f, 50f, 0)
        val scaled = scaleTouch(touch, 1920f / 800, 1080f / 450)
        assertEquals(240f, scaled.x, 0.01f)
        assertEquals(120f, scaled.y, 0.01f)
    }
}
