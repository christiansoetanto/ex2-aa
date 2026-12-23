package com.ex2aa.tube

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.ex2aa.tube.ui.CarHome
import com.ex2aa.tube.ui.CarPassenger
import com.ex2aa.tube.ui.PhoneApp
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws every screen into build/screenshots, to compare with the design. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun fill() {
        CarPlayer.init(RuntimeEnvironment.getApplication())
        CarPlayer.library.apply {
            clearHistory()
            signedIn(true)
            watched(Video("a", "Geely EX2 long distance review", 754, 1830))
            watched(Video("b", "What Can You Do? | Action Song for Kids", 95, 214))
            if (!isFavorite("c")) toggleFavorite(Video("c", "Lo-fi mix for a quiet evening in the car", 0, 0))
            enqueue(Video("d", "Weekend cooking: nasi goreng", 0, 0))
        }
    }

    @Test
    @Config(qualifiers = PHONE)
    fun phone() {
        compose.setContent { PhoneApp({ true }, {}, {}, {}, {}, {}, {}, {}) }
        listOf("Home", "Remote", "Services", "Settings").forEach { tab ->
            compose.onNodeWithText(tab).performClick()
            save("phone-${tab.lowercase()}")
        }
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xhdpi")
    fun touchpad() = draw("phone-touchpad") { TouchpadScreen {} }

    @Test
    @Config(qualifiers = "w1280dp-h720dp-land-hdpi")
    fun car() = draw("car-home") { CarHome(CarPlayer.library) {} }

    @Test
    @Config(qualifiers = "w411dp-h1100dp-xhdpi")
    fun passenger() = draw("phone-passenger") { PassengerScreen({}, {}) }

    @Test
    @Config(qualifiers = "w1280dp-h720dp-land-hdpi")
    fun carPassenger() = draw("car-passenger") { CarPassenger {} }

    @Test
    @Config(qualifiers = "w800dp-h480dp-land-mdpi")
    fun smallCar() = draw("car-home-small") { CarHome(CarPlayer.library) {} }

    private fun draw(name: String, content: @Composable () -> Unit) {
        compose.setContent(content)
        save(name)
    }

    private fun save(name: String) {
        val file = File("build/screenshots/$name.png").apply { parentFile?.mkdirs() }
        file.outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private companion object {
        const val PHONE = "w411dp-h891dp-xhdpi"
    }
}
