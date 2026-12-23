package com.ex2aa.tube

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.MediaSession

/**
 * The browser tab shown in the car. The phone remote and the car screen run in the same process,
 * so the remote simply calls this object. Main thread only.
 */
@SuppressLint("StaticFieldLeak") // Holds the application context, and the car view until detach().
object CarPlayer {
    private const val TAG = "CarPlayer"

    private lateinit var appContext: Context
    private var runtime: GeckoRuntime? = null
    private var session: GeckoSession? = null
    private var carView: GeckoView? = null
    private var media: MediaSession? = null
    private var pendingUrl: String? = null
    private var canGoBack = false
    private var resumeOnFocus = false

    private var positionSec = 0.0
    private var positionAt = 0L
    private var playbackRate = 1.0

    /** Called after any change below. Only the phone remote listens. */
    var onChange: (() -> Unit)? = null

    var carOpen = false
        private set
    var playing = false
        private set
    var title: String? = null
        private set
    var durationSec = 0.0
        private set
    var fullscreen = false
        private set

    val hasMedia get() = media != null
    val hasPending get() = pendingUrl != null

    val currentPositionSec: Double
        get() {
            val elapsed =
                if (playing) (SystemClock.elapsedRealtime() - positionAt) / 1000.0 * playbackRate else 0.0
            val position = positionSec + elapsed
            return if (durationSec > 0) position.coerceIn(0.0, durationSec) else position
        }

    /** One runtime per process. The sign-in screen uses it too, which is how the login is shared. */
    fun runtime(context: Context): GeckoRuntime =
        runtime ?: GeckoRuntime.create(context.applicationContext).also { runtime = it }

    // --- Car screen lifecycle ---

    fun attach(context: Context, view: GeckoView) {
        appContext = context.applicationContext
        val tab = session ?: newSession().also {
            it.open(runtime(context))
            session = it
            if (pendingUrl == null) pendingUrl = YouTubeLinks.HOME
        }
        // A tab can only be in one view, and an old car screen may not be destroyed yet.
        carView?.releaseSession()
        view.setSession(tab)
        carView = view
    }

    fun detach(view: GeckoView) {
        if (carView !== view) return
        view.releaseSession()
        carView = null
    }

    fun carStarted() {
        carOpen = true
        session?.setActive(true)
        pendingUrl?.let { load(it) }
        changed()
    }

    /** The car moved off, or the user left the app: nothing may keep playing. */
    fun carStopped() {
        carOpen = false
        media?.pause()
        session?.setActive(false)
        abandonFocus()
        changed()
    }

    // --- Commands ---

    /** Opens [url] in the car now, or as soon as the car screen is opened. */
    fun load(url: String) {
        val tab = session
        if (carOpen && tab != null) {
            pendingUrl = null
            tab.loadUri(url)
        } else {
            pendingUrl = url
        }
        changed()
    }

    fun togglePlay() {
        if (playing) media?.pause() else if (carOpen) media?.play()
    }

    fun seekBy(seconds: Double) = seekTo(currentPositionSec + seconds)

    fun seekTo(seconds: Double) {
        val target = seconds.coerceAtLeast(0.0)
            .let { if (durationSec > 0) it.coerceAtMost(durationSec) else it }
        media?.seekTo(target, false) ?: return
        setPosition(target)
        changed()
    }

    fun next() {
        media?.nextTrack()
    }

    fun previous() {
        media?.previousTrack()
    }

    /** Pages may only go fullscreen after real input, so press YouTube's own "f" shortcut. */
    fun toggleFullscreen() {
        val tab = session ?: return
        if (fullscreen) {
            tab.exitFullScreen()
            return
        }
        val now = SystemClock.uptimeMillis()
        val key = KeyEvent.KEYCODE_F
        tab.textInput.onKeyDown(key, KeyEvent(now, now, KeyEvent.ACTION_DOWN, key, 0))
        tab.textInput.onKeyUp(key, KeyEvent(now, now, KeyEvent.ACTION_UP, key, 0))
    }

    fun reload() {
        session?.reload()
    }

    /** Returns false when there is nothing to go back to. */
    fun goBack(): Boolean {
        val tab = session ?: return false
        when {
            fullscreen -> tab.exitFullScreen()
            canGoBack -> tab.goBack()
            else -> return false
        }
        return true
    }

    // --- Browser callbacks ---

    private fun newSession(): GeckoSession {
        val settings = GeckoSessionSettings.Builder()
            .userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_DESKTOP)
            .viewportMode(GeckoSessionSettings.VIEWPORT_MODE_DESKTOP)
            .build()
        return GeckoSession(settings).apply {
            contentDelegate = content
            navigationDelegate = navigation
            permissionDelegate = permissions
            mediaSessionDelegate = mediaEvents
        }
    }

    private val content = object : GeckoSession.ContentDelegate {
        override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
            fullscreen = fullScreen
            changed()
        }

        override fun onCrash(session: GeckoSession) = recover()

        override fun onKill(session: GeckoSession) = recover()
    }

    /** The content process died, which closes the session. Reopen it on the home page. */
    private fun recover() {
        Log.w(TAG, "Content process gone, reopening")
        clearMedia()
        fullscreen = false
        canGoBack = false
        session?.open(runtime(appContext))
        load(YouTubeLinks.HOME)
    }

    private val navigation = object : GeckoSession.NavigationDelegate {
        override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
            this@CarPlayer.canGoBack = canGoBack
        }

        // There are no tabs, so open "new window" links in place.
        override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
            session.loadUri(uri)
            return null
        }

        override fun onLoadRequest(
            session: GeckoSession,
            request: GeckoSession.NavigationDelegate.LoadRequest,
        ): GeckoResult<AllowOrDeny>? = GeckoResult.allow()
    }

    private val permissions = object : GeckoSession.PermissionDelegate {
        // Autoplay lets a video sent from the phone start without touching the car screen.
        override fun onContentPermissionRequest(
            session: GeckoSession,
            perm: GeckoSession.PermissionDelegate.ContentPermission,
        ): GeckoResult<Int>? {
            val allowed = when (perm.permission) {
                GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE,
                GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE,
                GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> true
                else -> false
            }
            return GeckoResult.fromValue(
                if (allowed) GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                else GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
            )
        }
    }

    private val mediaEvents = object : MediaSession.Delegate {
        override fun onActivated(session: GeckoSession, mediaSession: MediaSession) {
            media = mediaSession
            changed()
        }

        override fun onDeactivated(session: GeckoSession, mediaSession: MediaSession) {
            clearMedia()
            changed()
        }

        override fun onMetadata(
            session: GeckoSession,
            mediaSession: MediaSession,
            meta: MediaSession.Metadata,
        ) {
            title = meta.title
            changed()
        }

        override fun onPositionState(
            session: GeckoSession,
            mediaSession: MediaSession,
            state: MediaSession.PositionState,
        ) {
            durationSec = state.duration.takeIf { it.isFinite() } ?: 0.0
            playbackRate = state.playbackRate
            setPosition(state.position)
            changed()
        }

        override fun onPlay(session: GeckoSession, mediaSession: MediaSession) {
            if (!carOpen) {
                mediaSession.pause()
                return
            }
            setPosition(positionSec)
            playing = true
            requestFocus()
            changed()
        }

        override fun onPause(session: GeckoSession, mediaSession: MediaSession) = stopped()

        override fun onStop(session: GeckoSession, mediaSession: MediaSession) = stopped()
    }

    private fun stopped() {
        setPosition(currentPositionSec)
        playing = false
        changed()
    }

    private fun setPosition(seconds: Double) {
        positionSec = seconds
        positionAt = SystemClock.elapsedRealtime()
    }

    private fun clearMedia() {
        media = null
        playing = false
        title = null
        durationSec = 0.0
        setPosition(0.0)
        abandonFocus()
    }

    // --- Audio focus: pause for calls, and let the car know media is playing ---

    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                .build()
        )
        .setOnAudioFocusChangeListener { change ->
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    if (resumeOnFocus && carOpen) media?.play()
                    resumeOnFocus = false
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    resumeOnFocus = playing
                    media?.pause()
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    resumeOnFocus = false
                    media?.pause()
                }
            }
        }
        .build()

    private fun audioManager() = appContext.getSystemService(AudioManager::class.java)

    private fun requestFocus() {
        val result = audioManager().requestAudioFocus(focusRequest)
        if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) Log.w(TAG, "Audio focus refused")
    }

    private fun abandonFocus() {
        resumeOnFocus = false
        audioManager().abandonAudioFocusRequest(focusRequest)
    }

    private fun changed() {
        onChange?.invoke()
    }
}
