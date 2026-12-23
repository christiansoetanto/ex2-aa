package com.ex2aa.tube

import android.app.Notification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlaybackServiceTest {
    @Test
    fun showsMediaControlsWhileItRuns() {
        val controller = Robolectric.buildService(PlaybackService::class.java).create().startCommand(0, 1)
        assertTrue(PlaybackService.running)
        val notification = shadowOf(controller.get()).lastForegroundNotification
        assertEquals("EX2 Tube", notification.extras.getString(Notification.EXTRA_TITLE))
        assertNotNull(notification.extras.get(Notification.EXTRA_MEDIA_SESSION))
        controller.destroy()
        assertFalse(PlaybackService.running)
    }

    @Test
    fun soundDoesNotOutliveTheCarScreenWhenNothingPlays() {
        CarPlayer.init(org.robolectric.RuntimeEnvironment.getApplication())
        CarPlayer.carStarted()
        CarPlayer.carStopped()
        assertFalse(CarPlayer.audioOnly)
    }
}
