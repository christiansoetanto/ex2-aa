package com.ex2aa.tube

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.json.JSONObject
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension

/** Whether the browser is signed in to YouTube. The answer is kept in [Library.signedIn]. */
object Account {
    private const val CHECK_MS = 20_000L
    private var checking: GeckoSession? = null

    private val onReport = object : WebExtension.MessageDelegate {
        override fun onMessage(
            nativeApp: String,
            message: Any,
            sender: WebExtension.MessageSender,
        ): GeckoResult<Any>? {
            (message as? JSONObject)?.takeIf { it.has("signedIn") }?.let {
                CarPlayer.library.signedIn(it.getBoolean("signedIn"))
                stopChecking()
            }
            return null
        }
    }

    /** Lets every YouTube page in [session] report the status, so it also notices a sign-out. */
    fun watch(context: Context, session: GeckoSession) {
        CarPlayer.runtime(context).webExtensionController
            .ensureBuiltIn("resource://android/assets/account/", "account@ex2tube")
            .accept(
                { extension ->
                    if (extension != null) {
                        session.webExtensionController.setMessageDelegate(extension, onReport, "account")
                    }
                },
                { Log.w("Account", "Cannot tell whether YouTube is signed in", it) },
            )
    }

    /** Opens YouTube out of sight once, for when nothing has reported the status yet. */
    fun checkIfUnknown(context: Context) {
        if (CarPlayer.library.signedIn != null || checking != null) return
        val session = GeckoSession()
        checking = session
        watch(context, session)
        session.open(CarPlayer.runtime(context))
        session.loadUri(YouTubeLinks.HOME)
        Handler(Looper.getMainLooper()).postDelayed({ if (checking === session) stopChecking() }, CHECK_MS)
    }

    private fun stopChecking() {
        checking?.close()
        checking = null
    }

    /** Forgets the login on this phone only. */
    fun signOut(context: Context) {
        val storage = CarPlayer.runtime(context).storageController
        val flags = StorageController.ClearFlags.COOKIES or StorageController.ClearFlags.DOM_STORAGES or
            StorageController.ClearFlags.AUTH_SESSIONS
        storage.clearDataFromBaseDomain("google.com", flags)
        storage.clearDataFromBaseDomain("youtube.com", flags).accept {
            CarPlayer.library.signedIn(false)
            CarPlayer.reload()
        }
    }
}
