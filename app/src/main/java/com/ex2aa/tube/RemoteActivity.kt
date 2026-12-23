package com.ex2aa.tube

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.format.DateUtils
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

/** The phone screen: a remote for [CarPlayer]. */
class RemoteActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private var dragging = false

    private val tick = object : Runnable {
        override fun run() {
            renderPosition()
            handler.postDelayed(this, 500)
        }
    }

    private lateinit var status: TextView
    private lateinit var input: EditText
    private lateinit var title: TextView
    private lateinit var time: TextView
    private lateinit var seek: SeekBar
    private lateinit var playPause: Button
    private lateinit var mediaButtons: List<View>
    private lateinit var carButtons: List<View>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_remote)
        status = findViewById(R.id.status)
        input = findViewById(R.id.input)
        title = findViewById(R.id.title)
        time = findViewById(R.id.time)
        seek = findViewById(R.id.seek)
        playPause = button(R.id.play_pause) { CarPlayer.togglePlay() }

        mediaButtons = listOf(
            playPause,
            seek,
            button(R.id.rewind) { CarPlayer.seekBy(-10.0) },
            button(R.id.forward) { CarPlayer.seekBy(10.0) },
            button(R.id.previous) { CarPlayer.previous() },
            button(R.id.next) { CarPlayer.next() },
        )
        carButtons = listOf(
            button(R.id.back) { CarPlayer.goBack() },
            button(R.id.home) { CarPlayer.load(YouTubeLinks.HOME) },
            button(R.id.reload) { CarPlayer.reload() },
            button(R.id.fullscreen) { CarPlayer.toggleFullscreen() },
        )
        button(R.id.send) { sendInput() }
        button(R.id.sign_in) { startActivity(Intent(this, LoginActivity::class.java)) }
        input.setOnEditorActionListener { _, _, _ ->
            sendInput()
            true
        }
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) renderTime(progress)
            }

            override fun onStartTrackingTouch(bar: SeekBar) {
                dragging = true
            }

            override fun onStopTrackingTouch(bar: SeekBar) {
                dragging = false
                CarPlayer.seekTo(bar.progress.toDouble())
            }
        })

        // On recreation (e.g. rotation) the same share intent comes back; do not replay it.
        if (savedInstanceState == null) handleShare(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShare(intent)
    }

    override fun onStart() {
        super.onStart()
        CarPlayer.onChange = ::render
        render()
        handler.post(tick)
    }

    override fun onStop() {
        CarPlayer.onChange = null
        handler.removeCallbacks(tick)
        super.onStop()
    }

    private fun handleShare(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND) return
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        intent.getStringExtra(Intent.EXTRA_TEXT)?.let { send(it) }
    }

    private fun sendInput() {
        if (input.text.isBlank() || !send(input.text.toString())) return
        input.text.clear()
        input.clearFocus()
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(input.windowToken, 0)
    }

    private fun send(text: String): Boolean {
        val url = YouTubeLinks.toCarUrl(text)
        if (url == null) {
            Toast.makeText(this, R.string.not_youtube, Toast.LENGTH_SHORT).show()
            return false
        }
        CarPlayer.load(url)
        return true
    }

    private fun render() {
        status.setText(
            when {
                CarPlayer.carOpen -> R.string.status_car_open
                CarPlayer.hasPending -> R.string.status_queued
                else -> R.string.status_car_closed
            }
        )
        title.text = CarPlayer.title ?: getString(R.string.nothing_playing)
        playPause.setText(if (CarPlayer.playing) R.string.pause else R.string.play)
        carButtons.forEach { it.isEnabled = CarPlayer.carOpen }
        mediaButtons.forEach { it.isEnabled = CarPlayer.carOpen && CarPlayer.hasMedia }
        renderPosition()
    }

    private fun renderPosition() {
        if (dragging) return
        seek.max = CarPlayer.durationSec.toInt()
        seek.progress = CarPlayer.currentPositionSec.toInt()
        renderTime(seek.progress)
    }

    private fun renderTime(positionSec: Int) {
        val position = DateUtils.formatElapsedTime(positionSec.toLong())
        val duration = DateUtils.formatElapsedTime(CarPlayer.durationSec.toLong())
        time.text = getString(R.string.time_format, position, duration)
    }

    private fun button(id: Int, onClick: () -> Unit): Button =
        findViewById<Button>(id).apply { setOnClickListener { onClick() } }
}
