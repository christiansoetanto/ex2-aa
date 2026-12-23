package com.ex2aa.tube

import android.app.SearchManager
import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ex2aa.tube.ui.PhoneApp

/** The phone screen, and where shared links arrive. */
class PhoneActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CarPlayer.init(this)
        val bars = SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent {
            PhoneApp(
                onSend = ::send,
                onTouchpad = { startActivity(Intent(this, TouchpadActivity::class.java)) },
                onPassenger = { startActivity(Intent(this, PassengerActivity::class.java)) },
                onSignIn = { startActivity(Intent(this, LoginActivity::class.java)) },
                onSignOut = { Account.signOut(this) },
                onCheckAccount = { Account.checkIfUnknown(this) },
                onTestSound = {
                    if (!CarPlayer.resume()) toast(R.string.nothing_to_play)
                },
                onTestHere = {
                    startActivity(
                        Intent(this, CarActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
            )
        }
        // On recreation (e.g. rotation) the same share intent comes back; do not replay it.
        if (savedInstanceState == null) handleShare(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(intent: Intent) {
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        if (intent.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
            playSpoken(intent.getStringExtra(SearchManager.QUERY).orEmpty())
        }
        if (intent.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        if (intent.component?.className == QUEUE_SHARE) {
            enqueue(text, intent.getStringExtra(Intent.EXTRA_SUBJECT))
        } else {
            send(text)
        }
    }

    /** "Play … on EX2 Tube", said to the phone. A video we do not know becomes a search for the car. */
    private fun playSpoken(words: String) {
        val known = CarMenu.search(CarPlayer.library, words)
        when {
            known != null -> CarPlayer.listen(known)
            words.isNotBlank() -> send(words)
            !CarPlayer.resume() -> toast(R.string.nothing_to_play)
        }
    }

    private fun send(text: String): Boolean {
        val url = YouTubeLinks.toCarUrl(text)
        if (url == null) toast(R.string.not_youtube) else CarPlayer.load(url)
        return url != null
    }

    private fun enqueue(text: String, subject: String?) {
        val id = YouTubeLinks.videoId(YouTubeLinks.toCarUrl(text))
        if (id == null) {
            toast(R.string.not_video)
            return
        }
        CarPlayer.library.enqueue(Video(id, subject?.takeIf { it.isNotBlank() } ?: getString(R.string.untitled)))
        toast(R.string.queued)
    }

    private fun toast(message: Int) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    companion object {
        const val QUEUE_SHARE = "com.ex2aa.tube.QueueShare"
        private const val TRANSPARENT = 0
    }
}
