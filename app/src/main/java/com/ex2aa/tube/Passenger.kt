package com.ex2aa.tube

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.security.SecureRandom
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit

/** Control from a passenger's phone: they scan [url] and get a small remote in their browser. */
object Passenger {
    private var server: PassengerServer? = null
    private var address: InetAddress? = null

    /** What the QR code holds, or null when it is off. */
    var url by mutableStateOf<String?>(null)
        private set

    /** Returns false if this phone has no Wi-Fi or hotspot for the passenger to join. */
    fun start(context: Context): Boolean {
        val lan = localAddress()
        if (server != null && lan == address) return true
        stop()
        if (lan == null) return false
        // The key follows "#", which browsers keep to themselves: it is not in the page request.
        val key = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        return try {
            val page = context.assets.open("passenger.html").use { it.readBytes() }
            val started = PassengerServer(lan, key, page, api)
            server = started
            address = lan
            url = "http://${lan.hostAddress}:${started.port}/#$key"
            true
        } catch (e: IOException) {
            Log.w("Passenger", "Could not start", e)
            false
        }
    }

    /** Every phone that scanned the code loses access; the next start uses a new key. */
    fun stop() {
        server?.close()
        server = null
        address = null
        url = null
    }

    private val api = object : PassengerServer.Api {
        override fun state() = onMain { describe() }

        override fun command(name: String, value: String) = onMain {
            when (name) {
                "toggle" -> CarPlayer.togglePlay()
                "seekBy" -> value.toDoubleOrNull()?.takeIf { it.isFinite() }?.let { CarPlayer.seekBy(it) }
                "seekTo" -> value.toDoubleOrNull()?.takeIf { it.isFinite() }?.let { CarPlayer.seekTo(it) }
                "next" -> CarPlayer.next()
                "previous" -> CarPlayer.previous()
                "open" -> YouTubeLinks.toCarUrl(value)?.let { CarPlayer.load(it) }
                "takeOver" -> return@onMain takeOver()
                else -> return@onMain null
            }
            describe()
        }
    }

    private fun describe() = JSONObject()
        .put("open", CarPlayer.carOpen)
        .put("audioOnly", CarPlayer.audioOnly)
        .put("canControl", CarPlayer.canControl)
        .put("playing", CarPlayer.playing)
        .put("title", CarPlayer.title ?: "")
        .put("position", CarPlayer.currentPositionSec.toInt())
        .put("duration", CarPlayer.durationSec.toInt())
        .put("video", CarPlayer.videoId ?: "")

    /** Pauses the car and tells the passenger's phone where to go on. */
    private fun takeOver(): JSONObject {
        val video = CarPlayer.currentVideo ?: return describe()
        if (CarPlayer.playing) CarPlayer.togglePlay()
        return describe().put("url", YouTubeLinks.shareUrl(video.id, video.positionSec))
    }

    private fun <T> onMain(block: () -> T): T {
        val task = FutureTask(block)
        Handler(Looper.getMainLooper()).post(task)
        return try {
            task.get(3, TimeUnit.SECONDS)
        } catch (e: Exception) {
            throw IOException(e)
        }
    }

    private fun localAddress(): InetAddress? = runCatching {
        pickAddress(
            NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp }
                .flatMap { nic -> nic.inetAddresses.toList().map { nic.name to it } }
        )
    }.getOrNull()

    /**
     * Wi-Fi and hotspot only, so the server is never reachable over mobile data. The hotspot goes
     * first: that is the network a passenger can join.
     */
    internal fun pickAddress(candidates: List<Pair<String, InetAddress>>): InetAddress? {
        val order = listOf("swlan", "softap", "ap", "wlan")
        return candidates
            .filter { (_, ip) -> ip is Inet4Address && ip.isSiteLocalAddress }
            .mapNotNull { (name, ip) ->
                order.indexOfFirst { name.startsWith(it) }.takeIf { it >= 0 }?.let { it to ip }
            }
            .minByOrNull { it.first }?.second
    }
}
