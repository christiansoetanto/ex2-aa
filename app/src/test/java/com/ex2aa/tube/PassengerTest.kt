package com.ex2aa.tube

import com.ex2aa.tube.ui.qrMatrix
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress
import java.net.Socket
import java.net.SocketException

/** Talks to the real server over a real local socket. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PassengerTest {
    private val commands = mutableListOf<Pair<String, String>>()
    private val api = object : PassengerServer.Api {
        override fun state() = JSONObject().put("title", "Vidéo")
        override fun command(name: String, value: String): JSONObject? {
            if (name == "unknown") return null
            commands += name to value
            return state()
        }
    }
    private val server = PassengerServer(InetAddress.getLoopbackAddress(), "secret", "<page>".toByteArray(), api)

    @After
    fun stop() = server.close()

    private fun send(raw: String): String = Socket(InetAddress.getLoopbackAddress(), server.port).use {
        it.soTimeout = 8_000
        it.getOutputStream().write(raw.toByteArray())
        it.getInputStream().readBytes().decodeToString()
    }

    private fun post(body: String, key: String = "secret") = send(
        "POST /command HTTP/1.1\r\nHost: x\r\nX-Key: $key\r\nContent-Length: ${body.toByteArray().size}\r\n\r\n$body"
    )

    @Test
    fun pageNeedsNoKeyButHoldsNothing() {
        val reply = send("GET / HTTP/1.1\r\nHost: x\r\n\r\n")
        assertTrue(reply.startsWith("HTTP/1.1 200"))
        assertTrue(reply.endsWith("<page>"))
    }

    @Test
    fun everythingElseNeedsTheKey() {
        assertTrue(send("GET /state HTTP/1.1\r\n\r\n").startsWith("HTTP/1.1 403"))
        assertTrue(send("GET /state HTTP/1.1\r\nX-Key: wrong\r\n\r\n").startsWith("HTTP/1.1 403"))
        assertTrue(post("""{"name":"toggle"}""", key = "").startsWith("HTTP/1.1 403"))
        assertTrue(commands.isEmpty())
        val reply = send("GET /state HTTP/1.1\r\nx-key: secret\r\n\r\n")
        assertEquals("Vidéo", JSONObject(reply.substringAfter("\r\n\r\n")).getString("title"))
    }

    @Test
    fun commandsArrive() {
        assertTrue(post("""{"name":"open","value":"lagu anak é"}""").startsWith("HTTP/1.1 200"))
        assertEquals(listOf("open" to "lagu anak é"), commands)
    }

    @Test
    fun nonsenseIsRefused() {
        assertTrue(post("""{"name":"unknown"}""").startsWith("HTTP/1.1 400"))
        assertTrue(post("not json").startsWith("HTTP/1.1 400"))
        assertTrue(post("x".repeat(5_000)).startsWith("HTTP/1.1 413"))
        assertTrue(send("hello\r\n\r\n").startsWith("HTTP/1.1 400"))
        assertTrue(send("GET /other HTTP/1.1\r\nX-Key: secret\r\n\r\n").startsWith("HTTP/1.1 404"))
        // Still alive afterwards.
        assertTrue(send("GET / HTTP/1.1\r\n\r\n").startsWith("HTTP/1.1 200"))
    }

    @Test
    fun closingCutsEveryoneOff() = repeat(200) {
        val closed = PassengerServer(InetAddress.getLoopbackAddress(), "secret", "<page>".toByteArray(), api)
        closed.close()
        // Usually refused. Right at closing, Android may still connect, but nobody answers.
        val answer = try {
            Socket(InetAddress.getLoopbackAddress(), closed.port).use {
                it.soTimeout = 2_000
                it.getOutputStream().write("GET / HTTP/1.1\r\n\r\n".toByteArray())
                it.getInputStream().readBytes().decodeToString()
            }
        } catch (_: SocketException) {
            ""
        }
        assertEquals("", answer)
    }

    @Test
    fun neverListensOnMobileData() {
        fun ip(text: String) = InetAddress.getByName(text)
        assertNull(Passenger.pickAddress(listOf("rmnet0" to ip("10.1.2.3"), "tun0" to ip("10.8.0.2"))))
        assertNull(Passenger.pickAddress(listOf("wlan0" to ip("8.8.8.8"), "wlan0" to ip("fe80::1"))))
        assertEquals(
            ip("192.168.43.1"),
            Passenger.pickAddress(
                listOf("rmnet0" to ip("10.1.2.3"), "wlan0" to ip("192.168.1.5"), "swlan0" to ip("192.168.43.1"))
            ),
        )
    }

    @Test
    fun qrCodeReadsBack() {
        val text = "http://192.168.43.1:40123/#0123456789abcdef0123456789abcdef"
        val matrix = qrMatrix(text)
        val scale = 6
        val size = (matrix.width + 8) * scale
        val pixels = IntArray(size * size) {
            val x = it % size / scale - 4
            val y = it / size / scale - 4
            val dark = x in 0 until matrix.width && y in 0 until matrix.height && matrix[x, y]
            if (dark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        val image = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(size, size, pixels)))
        assertEquals(text, QRCodeReader().decode(image).text)
    }

    @Test
    fun passengerLinkStartsAtTheSameMoment() {
        assertEquals("https://youtu.be/dQw4w9WgXcQ?t=95", YouTubeLinks.shareUrl("dQw4w9WgXcQ", 95))
    }
}
