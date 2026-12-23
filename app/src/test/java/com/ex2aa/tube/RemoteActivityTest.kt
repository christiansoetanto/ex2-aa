package com.ex2aa.tube

import android.content.Intent
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Runs the phone screen and reads the merged manifest. The browser engine itself cannot run here. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RemoteActivityTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test
    fun carLauncherOpensOnlyTheCarScreen() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.CAR_LAUNCHER")
            .setPackage(context.packageName)
        val found = context.packageManager.queryIntentActivities(intent, 0)
        assertEquals(listOf(CarActivity::class.java.name), found.map { it.activityInfo.name })
    }

    @Test
    fun phoneLauncherOpensOnlyTheRemote() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setPackage(context.packageName)
        val found = context.packageManager.queryIntentActivities(intent, 0)
        assertEquals(listOf(RemoteActivity::class.java.name), found.map { it.activityInfo.name })
    }

    @Test
    fun controlsAreOffUntilTheCarScreenIsOpen() {
        val remote = Robolectric.buildActivity(RemoteActivity::class.java).setup().get()
        listOf(R.id.play_pause, R.id.next, R.id.fullscreen, R.id.home).forEach {
            assertFalse(remote.findViewById<Button>(it).isEnabled)
        }
        assertTrue(remote.findViewById<Button>(R.id.sign_in).isEnabled)
    }

    @Test
    fun sharedVideoWaitsForTheCarScreen() {
        val share = Intent(context, RemoteActivity::class.java).setAction(Intent.ACTION_SEND)
            .setType("text/plain").putExtra(Intent.EXTRA_TEXT, "https://youtu.be/dQw4w9WgXcQ")
        val remote = Robolectric.buildActivity(RemoteActivity::class.java, share).setup().get()
        assertTrue(CarPlayer.hasPending)
        assertEquals(
            context.getString(R.string.status_queued),
            remote.findViewById<TextView>(R.id.status).text.toString(),
        )
    }

    @Test
    fun badLinkStaysInTheBox() {
        val remote = Robolectric.buildActivity(RemoteActivity::class.java).setup().get()
        val input = remote.findViewById<EditText>(R.id.input)
        input.setText("https://example.com/")
        remote.findViewById<Button>(R.id.send).performClick()
        assertEquals("https://example.com/", input.text.toString())
    }
}
