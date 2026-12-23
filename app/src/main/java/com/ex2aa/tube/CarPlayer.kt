package com.ex2aa.tube

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.MediaSession

/**
 * The browser tab shown in the car, and the car home over it. The phone and car screens run in the
 * same process, so both simply read and call this object. Main thread only.
 */
@SuppressLint("StaticFieldLeak") // Holds the application context, and the car view until detach().
object CarPlayer {
    private const val TAG = "CarPlayer"

    private lateinit var appContext: Context
    lateinit var library: Library
        private set
    private var runtime: GeckoRuntime? = null
    private var session: GeckoSession? = null
    private var carView: GeckoView? = null
    private var carRoot: View? = null
    private var media: MediaSession? = null
    private var canGoBack = false
    private var resumeOnFocus = false
    private var leaving = false

    private var positionSec = 0.0
    private var positionAt = 0L
    private var playbackRate = 1.0

    // Compose state: the screens redraw when these change.
    private var pendingUrl by mutableStateOf<String?>(null)
    private var mediaTitle by mutableStateOf<String?>(null)
    private var pageTitle by mutableStateOf<String?>(null)
    var carOpen by mutableStateOf(false)
        private set

    /** The car screen closed during playback, as it does when the car moves, and the sound goes on. */
    var audioOnly by mutableStateOf(false)
        private set
    var showHome by mutableStateOf(true)
        private set
    var hasMedia by mutableStateOf(false)
        private set
    var playing by mutableStateOf(false)
        private set
    var durationSec by mutableStateOf(0.0)
        private set
    var fullscreen by mutableStateOf(false)
        private set
    var videoId by mutableStateOf<String?>(null)
        private set

    /** Width divided by height of the car screen, for the touchpad. */
    var carAspect by mutableStateOf(16f / 9f)
        private set

    /** Where the touchpad is touching the car screen, in its pixels. */
    var touchPoint by mutableStateOf<Offset?>(null)
        private set

    /** Whether play, seek and so on have something to act on. */
    val canControl get() = (carOpen || audioOnly) && hasMedia

    /** A video asked for without a picture, until its sound starts. */
    var starting by mutableStateOf<Video?>(null)
        private set

    /** What went wrong on the car's music screen, as a string resource. */
    var problem by mutableStateOf<Int?>(null)
        private set
    val hasPending get() = pendingUrl != null
    val title get() = mediaTitle ?: pageTitle

    val currentVideo: Video?
        get() = videoId?.let { id ->
            title?.let { Video(id, it, currentPositionSec.toInt(), durationSec.toInt()) }
        }

    val currentPositionSec: Double
        get() {
            val elapsed =
                if (playing) (SystemClock.elapsedRealtime() - positionAt) / 1000.0 * playbackRate else 0.0
            val position = positionSec + elapsed
            return if (durationSec > 0) position.coerceIn(0.0, durationSec) else position
        }

    /** Every screen calls this first. */
    fun init(context: Context) {
        if (::library.isInitialized) return
        appContext = context.applicationContext
        library = Library(appContext.getSharedPreferences("library", Context.MODE_PRIVATE))
    }

    /** One runtime per process. The sign-in screen uses it too, which is how the login is shared. */
    fun runtime(context: Context): GeckoRuntime =
        runtime ?: GeckoRuntime.create(context.applicationContext).also { runtime = it }

    // --- Car screen lifecycle ---

    fun attach(context: Context, view: GeckoView, root: View) {
        val tab = openSession(context)
        // A tab can only be in one view, and an old car screen may not be destroyed yet.
        carView?.releaseSession()
        view.setSession(tab)
        carView = view
        carRoot = root
    }

    private fun openSession(context: Context): GeckoSession = session ?: newSession().also {
        Account.watch(context, it)
        it.open(runtime(context))
        session = it
    }

    fun detach(view: GeckoView) {
        if (carView !== view) return
        view.releaseSession()
        carView = null
        carRoot = null
    }

    fun carStarted() {
        carOpen = true
        audioOnly = false
        leaving = false
        session?.setActive(true)
        pendingUrl?.let { load(it) }
    }

    fun carResized(width: Int, height: Int) {
        if (width > 0 && height > 0) carAspect = width.toFloat() / height
    }

    /** The user is closing the car screen, so do not keep the sound. */
    fun leave() {
        leaving = true
    }

    /**
     * The car moved off, or the user left. The picture is gone either way. The sound may go on, but
     * only with the service running: without it Android would cut the app off at some random moment.
     */
    fun carStopped() {
        saveProgress()
        audioOnly = playing && library.keepAudio && !leaving && PlaybackService.running
        carOpen = false
        touchPoint = null
        if (!audioOnly) {
            media?.pause()
            abandonFocus()
        }
        session?.setActive(false)
    }

    /** Ends playback that outlived the car screen. */
    fun stopAudio() {
        if (!audioOnly) return
        starting = null
        saveProgress()
        audioOnly = false
        media?.pause()
        abandonFocus()
    }

    // --- The car's music screen: sound only, so it also works while driving ---

    /** Plays [video] in the car screen if that is open, and otherwise only its sound. */
    fun listen(video: Video) {
        problem = null
        if (!carOpen) {
            soundOnly()
            openSession(appContext).setActive(false)
            starting = video
        }
        play(video)
    }

    /** Picks up where the user left off. Returns false if there is nothing to play. */
    fun resume(): Boolean {
        if (playing) return true
        if (hasMedia) {
            problem = null
            if (!carOpen) soundOnly()
            togglePlay()
            return true
        }
        val video = library.continueWatching ?: library.queue.firstOrNull()
            ?: library.favorites.firstOrNull() ?: return false
        listen(video)
        return true
    }

    /** Shows [message] on the music screen instead of the sound that was asked for. */
    fun fail(message: Int) {
        starting = null
        problem = message
    }

    private fun soundOnly() {
        audioOnly = true
        leaving = false
        // Now, not once it plays: Android allows this only right after the user's tap.
        PlaybackService.start(appContext)
    }

    // --- Commands ---

    /** Opens [url] in the car now, or as soon as the car screen is opened. */
    fun load(url: String) {
        val tab = session
        // Without a picture only a video makes sense; anything else waits for the car screen.
        val now = carOpen || (audioOnly && YouTubeLinks.videoId(url) != null)
        if (now && tab != null) {
            pendingUrl = null
            saveProgress()
            showHome = false
            tab.loadUri(url)
        } else {
            pendingUrl = url
        }
    }

    fun play(video: Video) {
        library.removeFromQueue(video.id)
        load(YouTubeLinks.watchUrl(video.id, video.resumeSec))
    }

    fun goHome() {
        saveProgress()
        media?.pause()
        if (fullscreen) session?.exitFullScreen()
        showHome = true
    }

    fun togglePlay() {
        if (playing) {
            media?.pause()
        } else if (canControl) {
            showHome = false
            media?.play()
        }
    }

    fun seekBy(seconds: Double) = seekTo(currentPositionSec + seconds)

    fun seekTo(seconds: Double) {
        val target = seconds.coerceAtLeast(0.0)
            .let { if (durationSec > 0) it.coerceAtMost(durationSec) else it }
        media?.seekTo(target, false) ?: return
        setPosition(target)
    }

    /** Our own queue goes first, then whatever YouTube suggests. */
    fun next() {
        library.queue.firstOrNull()?.let { play(it) } ?: media?.nextTrack()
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

    /** Returns false on the car home, where there is nothing to go back to. */
    fun goBack(): Boolean {
        val tab = session ?: return false
        when {
            showHome -> return false
            fullscreen -> tab.exitFullScreen()
            canGoBack -> tab.goBack()
            else -> goHome()
        }
        return true
    }

    /** The desktop site suits a big screen; the mobile site has larger buttons. */
    fun useDesktopSite(desktop: Boolean) {
        library.useDesktopSite(desktop)
        val tab = session ?: return
        applySiteMode(tab)
        if (showHome) return
        load(currentVideo?.let { YouTubeLinks.watchUrl(it.id, it.resumeSec) } ?: YouTubeLinks.HOME)
    }

    /** Replays a touch on the phone's touchpad at the same spot of the car screen. */
    fun touch(event: MotionEvent, padWidth: Int, padHeight: Int) {
        val root = carRoot
        if (!carOpen || root == null || padWidth <= 0 || padHeight <= 0) {
            touchPoint = null
            return
        }
        val scaled = scaleTouch(event, root.width.toFloat() / padWidth, root.height.toFloat() / padHeight)
        val lifted = scaled.actionMasked == MotionEvent.ACTION_UP ||
            scaled.actionMasked == MotionEvent.ACTION_CANCEL
        touchPoint = if (lifted) null else Offset(scaled.x, scaled.y)
        root.dispatchTouchEvent(scaled)
        scaled.recycle()
    }

    private fun saveProgress(knownTitle: String? = title) {
        val id = videoId ?: return
        if (!hasMedia || durationSec <= 0 || knownTitle == null) return
        library.watched(Video(id, knownTitle, currentPositionSec.toInt(), durationSec.toInt()))
    }

    // --- Browser callbacks ---

    private fun newSession(): GeckoSession {
        return GeckoSession().apply {
            applySiteMode(this)
            contentDelegate = content
            navigationDelegate = navigation
            permissionDelegate = permissions
            mediaSessionDelegate = mediaEvents
        }
    }

    private fun applySiteMode(tab: GeckoSession) {
        val desktop = library.desktopSite
        tab.settings.userAgentMode =
            if (desktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
            else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        tab.settings.viewportMode =
            if (desktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
            else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
    }

    private val content = object : GeckoSession.ContentDelegate {
        override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
            fullscreen = fullScreen
        }

        override fun onTitleChange(session: GeckoSession, title: String?) {
            pageTitle = YouTubeLinks.cleanTitle(title)
        }

        override fun onCrash(session: GeckoSession) = recover()

        override fun onKill(session: GeckoSession) = recover()
    }

    /** The content process died, which closes the session. Reopen it and show the car home. */
    private fun recover() {
        Log.w(TAG, "Content process gone, reopening")
        clearMedia()
        if (starting != null) fail(R.string.sound_failed)
        fullscreen = false
        canGoBack = false
        videoId = null
        showHome = true
        session?.open(runtime(appContext))
    }

    private val navigation = object : GeckoSession.NavigationDelegate {
        override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
            this@CarPlayer.canGoBack = canGoBack
        }

        // YouTube changes page without reloading, so this also marks the switch to another video.
        override fun onLocationChange(
            session: GeckoSession,
            url: String?,
            perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
            hasUserGesture: Boolean,
        ) {
            val newId = YouTubeLinks.videoId(url)
            if (newId == videoId) return
            // The title may already be the next video's, so keep the one saved with this video.
            library.history.find { it.id == videoId }?.let { saveProgress(it.title) }
            videoId = newId
            mediaTitle = null
            durationSec = 0.0
            setPosition(0.0)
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
            hasMedia = true
        }

        override fun onDeactivated(session: GeckoSession, mediaSession: MediaSession) {
            clearMedia()
        }

        override fun onMetadata(
            session: GeckoSession,
            mediaSession: MediaSession,
            meta: MediaSession.Metadata,
        ) {
            mediaTitle = meta.title
        }

        override fun onPositionState(
            session: GeckoSession,
            mediaSession: MediaSession,
            state: MediaSession.PositionState,
        ) {
            durationSec = state.duration.takeIf { it.isFinite() } ?: 0.0
            playbackRate = state.playbackRate
            setPosition(state.position)
            saveProgress()
        }

        override fun onPlay(session: GeckoSession, mediaSession: MediaSession) {
            if (showHome || !(carOpen || audioOnly)) {
                mediaSession.pause()
                return
            }
            setPosition(positionSec)
            playing = true
            starting = null
            problem = null
            requestFocus()
            if (library.keepAudio || audioOnly) PlaybackService.start(appContext)
        }

        override fun onPause(session: GeckoSession, mediaSession: MediaSession) = stopped()

        override fun onStop(session: GeckoSession, mediaSession: MediaSession) = stopped()
    }

    private fun stopped() {
        setPosition(currentPositionSec)
        playing = false
        saveProgress()
    }

    private fun setPosition(seconds: Double) {
        positionSec = seconds
        positionAt = SystemClock.elapsedRealtime()
    }

    private fun clearMedia() {
        media = null
        hasMedia = false
        playing = false
        mediaTitle = null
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
                    if (resumeOnFocus && (carOpen || audioOnly)) media?.play()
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
}

/** A copy of [event], with every finger moved from touchpad to car screen coordinates. */
internal fun scaleTouch(event: MotionEvent, scaleX: Float, scaleY: Float): MotionEvent =
    MotionEvent.obtain(event).apply { transform(Matrix().apply { setScale(scaleX, scaleY) }) }
