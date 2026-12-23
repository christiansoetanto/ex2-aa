package com.ex2aa.tube

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.util.Log
import androidx.car.app.connection.CarConnection
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Observer
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Lets the sound go on after the car screen closes, and puts play controls in the notification, on
 * the lock screen and on the steering wheel. It starts with playback, while the car screen is still
 * open, because Android does not let an app in the background start one.
 */
class PlaybackService : Service() {
    private val scope = MainScope()
    private lateinit var mediaSession: MediaSession
    private lateinit var carConnection: CarConnection
    private var wasInCar = false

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
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.playback), NotificationManager.IMPORTANCE_LOW)
        )
        registerReceiver(onNoisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        carConnection = CarConnection(this).also { it.type.observeForever(onCarConnection) }

        scope.launch {
            snapshotFlow {
                listOf(CarPlayer.title, CarPlayer.playing, CarPlayer.durationSec, CarPlayer.canControl)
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
                    stopSelf()
                }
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
        carConnection.type.removeObserver(onCarConnection)
        unregisterReceiver(onNoisy)
        mediaSession.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    private fun publish() {
        mediaSession.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title())
                .putLong(MediaMetadata.METADATA_KEY_DURATION, (CarPlayer.durationSec * 1000).toLong())
                .build()
        )
        val state = if (CarPlayer.playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        mediaSession.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SEEK_TO or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_STOP
                )
                .setState(state, (CarPlayer.currentPositionSec * 1000).toLong(), 1f)
                .build()
        )
        if (running) getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification())
    }

    private fun title() = CarPlayer.title ?: getString(R.string.app_name)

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
            if (!CarPlayer.playing) CarPlayer.togglePlay()
        }

        override fun onPause() {
            if (CarPlayer.playing) CarPlayer.togglePlay()
        }

        override fun onStop() = onPause()
        override fun onSkipToNext() = CarPlayer.next()
        override fun onSkipToPrevious() = CarPlayer.previous()
        override fun onSeekTo(pos: Long) = CarPlayer.seekTo(pos / 1000.0)
    }

    companion object {
        private const val CHANNEL = "playback"
        private const val NOTIFICATION = 1
        private const val IDLE_MS = 10 * 60_000L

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
