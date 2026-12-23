package com.ex2aa.tube

import android.app.Activity
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import android.window.OnBackInvokedDispatcher
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView

/** Google sign-in on the phone. Cookies live in the shared runtime, so the car is signed in too. */
class LoginActivity : Activity() {
    private val session = GeckoSession()
    private lateinit var geckoView: GeckoView
    private var canGoBack = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CarPlayer.init(this)
        geckoView = GeckoView(this).apply { fitsSystemWindows = true }
        setContentView(geckoView)

        session.contentDelegate = object : GeckoSession.ContentDelegate {}
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                this@LoginActivity.canGoBack = canGoBack
            }

            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean,
            ) {
                // There is no address bar, so show whose page is asking for the password.
                actionBar?.subtitle = Uri.parse(url.orEmpty()).host
                if (YouTubeLinks.isSignInFinished(url)) {
                    CarPlayer.library.signedIn(true)
                    CarPlayer.reload()
                    Toast.makeText(this@LoginActivity, R.string.signed_in, Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        }
        session.open(CarPlayer.runtime(this))
        geckoView.setSession(session)
        session.loadUri(SIGN_IN)

        onBackInvokedDispatcher.registerOnBackInvokedCallback(
            OnBackInvokedDispatcher.PRIORITY_DEFAULT
        ) { if (canGoBack) session.goBack() else finish() }
    }

    override fun onDestroy() {
        geckoView.releaseSession()
        session.close()
        super.onDestroy()
    }

    private companion object {
        const val SIGN_IN = "https://accounts.google.com/ServiceLogin?service=youtube&continue=" +
            "https%3A%2F%2Fwww.youtube.com%2Fsignin%3Faction_handle_signin%3Dtrue%26app%3Ddesktop%26next%3D%252F"
    }
}
