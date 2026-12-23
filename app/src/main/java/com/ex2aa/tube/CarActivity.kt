package com.ex2aa.tube

import android.os.Bundle
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.compose.ui.platform.ComposeView
import com.ex2aa.tube.ui.CarOverlay
import org.mozilla.geckoview.GeckoView

/** The car screen. Android Auto starts it only while parked and closes it when the car moves. */
class CarActivity : ComponentActivity() {
    private lateinit var geckoView: GeckoView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CarPlayer.init(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        geckoView = GeckoView(this)
        val root = FrameLayout(this).apply {
            addView(geckoView)
            addView(ComposeView(this@CarActivity).apply { setContent { CarOverlay() } })
            addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                CarPlayer.carResized(view.width, view.height)
            }
        }
        setContentView(root)
        CarPlayer.attach(this, geckoView, root)

        onBackPressedDispatcher.addCallback(this) {
            if (!CarPlayer.goBack()) {
                CarPlayer.leave()
                finish()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        CarPlayer.carStarted()
    }

    override fun onStop() {
        CarPlayer.carStopped()
        super.onStop()
    }

    override fun onDestroy() {
        CarPlayer.detach(geckoView)
        super.onDestroy()
    }
}
