package com.ex2aa.tube

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import android.window.OnBackInvokedDispatcher
import org.mozilla.geckoview.GeckoView

/** The car screen. Android Auto starts it only while parked and closes it when the car moves. */
class CarActivity : Activity() {
    private lateinit var geckoView: GeckoView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        geckoView = GeckoView(this)
        setContentView(geckoView)
        CarPlayer.attach(this, geckoView)

        onBackInvokedDispatcher.registerOnBackInvokedCallback(
            OnBackInvokedDispatcher.PRIORITY_DEFAULT
        ) { if (!CarPlayer.goBack()) finish() }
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
