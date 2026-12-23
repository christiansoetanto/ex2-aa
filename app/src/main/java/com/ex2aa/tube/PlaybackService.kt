package com.ex2aa.tube

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.browse.MediaBrowser.MediaItem
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Process
import android.service.media.MediaBrowserService
import android.util.Log
import androidx.car.app.connection.CarConnection
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.ObserverHandle
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.Observer
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Lets the sound go on after the car screen closes, and puts play controls in the notification, on
 * the lock screen and on the steering wheel. It starts with playback, while the car screen is still
 * open, because Android does not let an app in the background start one.
 *
 * Android Auto also connects to it for its music screen, which works while driving: see [CarMenu].
 */
class PlaybackService : MediaBrowserService() {
    private val scope = MainScope()
    private lateinit var mediaSession: MediaSession
    private lateinit var carConnection: CarConnection
    private lateinit var stateWrites: ObserverHandle
    private var stateQueued = false
    private var wasInCar = false

    /** What the car was last told. */
    internal var lastState: PlaybackState? = null
        private set

    private val onCarConnection = Observer<Int> { type ->
        val inCar = type != CarConnection.CONNECTION_TYPE_NOT_CONNECTED
        if (wasInCar && !inCar) CarPlayer.stopAudio()
        wasInCar = inCar
    }

    /** Headphones or the car's audio went away: do not blast the phone's speaker. */
    private val onNoisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (CarPlayer.playing) CarPlayer.togglePlay()
        }
    }

    override fun onCreate() {
        super.onCreate()
        CarPlayer.init(this)
        mediaSession = MediaSession(this, "EX2 Tube").apply {
            setCallback(controls)
            isActive = true
        }
        sessionToken = mediaSession.sessionToken
        // Android Auto can start us with none of our screens open, and only those announce state
        // changes by themselves. Everything below depends on them.
        stateWrites = Snapshot.registerGlobalWriteObserver {
            if (!stateQueued) {
                stateQueued = true
                scope.launch {
                    stateQueued = false
                    Snapshot.sendApplyNotifications()
                }
            }
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.playback), NotificationManager.IMPORTANCE_LOW)
        )
        registerReceiver(onNoisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        carConnection = CarConnection(this).also { it.type.observeForever(onCarConnection) }

        scope.launch {
            snapshotFlow {
                listOf(
                    title(), videoId(), CarPlayer.playing, CarPlayer.durationSec, CarPlayer.hasMedia,
                    CarPlayer.starting, CarPlayer.problem, CarPlayer.library.isFavorite(videoId()),
                )
            }.collectLatest {
                publish()
                // Seeking changes only the position, which is not observable.
                while (CarPlayer.playing) {
                    delay(5_000)
                    publish()
                }
            }
        }
        scope.launch {
            snapshotFlow { Triple(CarPlayer.carOpen, CarPlayer.audioOnly, CarPlayer.playing) }
                .collectLatest { (carOpen, audioOnly, playing) ->
                    if (carOpen || playing) return@collectLatest
                    if (audioOnly) delay(IDLE_MS)
                    CarPlayer.stopAudio()
                    // Android Auto may stay connected, so this does not always end the service.
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    running = false
                    stopSelf()
                }
        }
        scope.launch {
            snapshotFlow { CarPlayer.starting }.collectLatest {
                if (it == null) return@collectLatest
                delay(START_MS)
                CarPlayer.fail(R.string.sound_failed)
            }
        }
        scope.launch {
            snapshotFlow { with(CarPlayer.library) { Triple(history.map { it.id }, queue, favorites) } }
                .drop(1)
                .collect { CarMenu.lists.forEach(::notifyChildrenChanged) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        running = true
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        scope.cancel()
        stateWrites.dispose()
        carConnection.type.removeObserver(onCarConnection)
        unregisterReceiver(onNoisy)
        mediaSession.release()
        super.onDestroy()
    }

    /** The history is private: only parts of the phone's own system, like Android Auto, may read it. */
    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot? {
        if (!isTrusted(clientPackageName, clientUid)) return null
        Thumbnails.allow(this, clientPackageName)
        val recentOnly = rootHints?.getBoolean(BrowserRoot.EXTRA_RECENT, false) == true
        return BrowserRoot(if (recentOnly) CarMenu.EMPTY else CarMenu.ROOT, null)
    }

    private fun isTrusted(client: String, uid: Int): Boolean {
        if (uid == Process.myUid() || uid == Process.SYSTEM_UID) return true
        if (packageManager.getPackagesForUid(uid)?.contains(client) != true) return false
        return try {
            packageManager.getApplicationInfo(client, 0).flags and ApplicationInfo.FLAG_SYSTEM != 0
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    override fun onLoadChildren(parentId: String, result: Result<List<MediaItem>>) =
        result.sendResult(CarMenu.children(this, CarPlayer.library, parentId))

    private fun publish() {
        mediaSession.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title())
                .putString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI, videoId()?.let { Thumbnails.uri(it).toString() })
                .putLong(MediaMetadata.METADATA_KEY_DURATION, (CarPlayer.durationSec * 1000).toLong())
                .build()
        )
        val state = when {
            CarPlayer.starting != null -> PlaybackState.STATE_BUFFERING
            CarPlayer.playing -> PlaybackState.STATE_PLAYING
            CarPlayer.problem != null -> PlaybackState.STATE_ERROR
            CarPlayer.hasMedia -> PlaybackState.STATE_PAUSED
            else -> PlaybackState.STATE_NONE
        }
        val favorite = CarPlayer.library.isFavorite(videoId())
        val published = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SEEK_TO or
                    PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackState.ACTION_STOP or PlaybackState.ACTION_PLAY_FROM_MEDIA_ID or
                    PlaybackState.ACTION_PLAY_FROM_SEARCH
            )
            .apply {
                if (state == PlaybackState.STATE_ERROR) CarPlayer.problem?.let { setErrorMessage(getString(it)) }
                if (CarPlayer.currentVideo != null) addCustomAction(
                    FAVORITE, getString(R.string.favorite),
                    if (favorite) R.drawable.ic_star_fill else R.drawable.ic_star,
                )
            }
            .setState(state, (CarPlayer.currentPositionSec * 1000).toLong(), 1f)
            .build()
        mediaSession.setPlaybackState(published)
        lastState = published
        if (running) getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification())
    }

    private fun title() = CarPlayer.starting?.title ?: CarPlayer.title ?: getString(R.string.app_name)

    private fun videoId() = CarPlayer.starting?.id ?: CarPlayer.videoId

    private fun notification(): Notification =
        Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_play_circle)
            .setContentTitle(title())
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 0, Intent(this, PhoneActivity::class.java), PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setStyle(Notification.MediaStyle().setMediaSession(mediaSession.sessionToken))
            .build()

    private val controls = object : MediaSession.Callback() {
        override fun onPlay() {
            if (!CarPlayer.resume()) CarPlayer.fail(R.string.nothing_to_play)
        }

        override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
            CarMenu.find(CarPlayer.library, mediaId)?.let { CarPlayer.listen(it) }
                ?: CarPlayer.fail(R.string.not_in_lists)
        }

        /** "Play something" has no words, and means: go on. */
        override fun onPlayFromSearch(query: String?, extras: Bundle?) {
            if (query.isNullOrBlank()) return onPlay()
            CarMenu.search(CarPlayer.library, query)?.let { CarPlayer.listen(it) }
                ?: CarPlayer.fail(R.string.not_in_lists)
        }

        override fun onCustomAction(action: String, extras: Bundle?) {
            if (action == FAVORITE) CarPlayer.currentVideo?.let { CarPlayer.library.toggleFavorite(it) }
        }

        override fun onPause() {
            if (CarPlayer.playing) CarPlayer.togglePlay()
        }

        override fun onStop() = onPause()
        override fun onSkipToNext() {
            CarPlayer.library.queue.firstOrNull()?.let { CarPlayer.listen(it) } ?: CarPlayer.next()
        }

        override fun onSkipToPrevious() = CarPlayer.previous()
        override fun onSeekTo(pos: Long) = CarPlayer.seekTo(pos / 1000.0)
    }

    companion object {
        private const val CHANNEL = "playback"
        private const val NOTIFICATION = 1
        private const val IDLE_MS = 10 * 60_000L
        private const val START_MS = 25_000L
        private const val FAVORITE = "favorite"

        /** True once Android has accepted the service, so playback may outlive the car screen. */
        var running = false
            private set

        fun start(context: Context) {
            if (running) return
            try {
                context.startForegroundService(Intent(context, PlaybackService::class.java))
            } catch (e: IllegalStateException) {
                Log.w("PlaybackService", "Sound will stop with the car screen", e)
            }
        }
    }
}
