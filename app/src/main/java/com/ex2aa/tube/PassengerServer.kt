package com.ex2aa.tube

import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * A tiny web server for the passenger's remote. It listens on one local address only, and answers
 * nothing but the (empty) page itself without the key from the QR code.
 */
class PassengerServer(
    address: InetAddress,
    private val key: String,
    private val page: ByteArray,
    private val api: Api,
) : Closeable {
    /** Called on the server's own threads. */
    interface Api {
        fun state(): JSONObject

        /** Returns null for a command that does not exist. */
        fun command(name: String, value: String): JSONObject?
    }

    private val socket = ServerSocket(0, 8, address)
    private val workers = ThreadPoolExecutor(0, 8, 10, TimeUnit.SECONDS, SynchronousQueue())
    val port: Int get() = socket.localPort

    init {
        thread(name = "passenger-server", isDaemon = true) {
            while (!socket.isClosed) {
                val client = try {
                    socket.accept()
                } catch (_: IOException) {
                    continue
                }
                try {
                    workers.execute { client.use(::serve) }
                } catch (_: RejectedExecutionException) {
                    client.close()
                }
            }
        }
    }

    override fun close() {
        // Workers first: a phone can still connect in the instant the socket closes, and must then
        // be hung up on instead of answered.
        workers.shutdownNow()
        socket.close()
    }

    private fun serve(client: Socket) {
        try {
            client.soTimeout = 5_000
            val (status, type, body) = answer(BufferedInputStream(client.getInputStream()))
            val head = "HTTP/1.1 $status\r\n" +
                "Content-Type: $type\r\n" +
                "Content-Length: ${body.size}\r\n" +
                "Cache-Control: no-store\r\n" +
                "X-Content-Type-Options: nosniff\r\n" +
                "Referrer-Policy: no-referrer\r\n" +
                "Content-Security-Policy: default-src 'none'; script-src 'unsafe-inline'; " +
                "style-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'\r\n" +
                "Connection: close\r\n\r\n"
            client.getOutputStream().apply {
                write(head.toByteArray())
                write(body)
                flush()
            }
        } catch (_: IOException) {
            // The phone went away or sent nonsense; there is nobody to tell.
        }
    }

    private fun answer(input: InputStream): Triple<String, String, ByteArray> {
        val request = readHead(input) ?: return text("400 Bad Request")
        val (method, path) = request.lines().first().split(' ').let {
            if (it.size != 3) return text("400 Bad Request")
            it[0] to it[1]
        }
        if (method == "GET" && path == "/") return Triple("200 OK", "text/html; charset=utf-8", page)

        val headers = request.lines().drop(1).associate {
            it.substringBefore(':').trim().lowercase() to it.substringAfter(':', "").trim()
        }
        val given = headers["x-key"].orEmpty()
        if (!MessageDigest.isEqual(given.toByteArray(), key.toByteArray())) return text("403 Forbidden")

        return when ("$method $path") {
            "GET /state" -> json(api.state())
            "POST /command" -> {
                val length = headers["content-length"]?.toIntOrNull() ?: 0
                if (length !in 1..MAX_BODY) return text("413 Content Too Large")
                val body = input.readNBytes(length)
                if (body.size < length) return text("400 Bad Request")
                val command = try {
                    JSONObject(String(body))
                } catch (_: JSONException) {
                    return text("400 Bad Request")
                }
                api.command(command.optString("name"), command.optString("value"))?.let(::json)
                    ?: text("400 Bad Request")
            }
            else -> text("404 Not Found")
        }
    }

    /** The request line and headers, or null if there is no end to them. */
    private fun readHead(input: InputStream): String? {
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) {
            val byte = input.read()
            if (byte < 0 || head.length >= MAX_HEAD) return null
            head.append(byte.toChar())
        }
        return head.trimEnd().toString()
    }

    private fun json(value: JSONObject) =
        Triple("200 OK", "application/json; charset=utf-8", value.toString().toByteArray())

    private fun text(status: String) = Triple(status, "text/plain", status.toByteArray())

    private companion object {
        const val MAX_HEAD = 8_192
        const val MAX_BODY = 4_096
    }
}
