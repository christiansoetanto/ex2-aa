package com.ex2aa.tube

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/** Turns what the user typed or shared into a youtube.com page for the car. */
object YouTubeLinks {
    const val HOME = "https://www.youtube.com/"

    private val LINK = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val VIDEO_ID = Regex("""[A-Za-z0-9_-]{11}""")
    private val VIDEO_PATHS = setOf("shorts", "live", "embed", "v")

    /** Returns null for a link that is not YouTube's. Text without a link becomes a search. */
    fun toCarUrl(text: String): String? {
        val input = text.trim()
        if (input.isEmpty()) return HOME
        val link = LINK.find(input)?.value
            ?: return "${HOME}results?search_query=${encode(input)}"
        return fromLink(link)
    }

    fun watchUrl(videoId: String, startSec: Int = 0) =
        "${HOME}watch?v=$videoId" + if (startSec > 0) "&t=${startSec}s" else ""

    /** Opens in the YouTube app of whoever scans it. */
    fun shareUrl(videoId: String, startSec: Int) =
        "https://youtu.be/$videoId" + if (startSec > 0) "?t=$startSec" else ""

    fun isVideoId(text: String?) = text != null && VIDEO_ID.matches(text)

    /** The video a page on the main or mobile site is showing, if any. */
    fun videoId(url: String?): String? {
        val uri = runCatching { URI(url.orEmpty()) }.getOrNull() ?: return null
        if (!isMainSite(uri) || uri.path != "/watch") return null
        return parseQuery(uri.rawQuery)["v"]?.takeIf { VIDEO_ID.matches(it) }
    }

    /** "(3) Some video - YouTube" is how the browser tab names "Some video". */
    fun cleanTitle(pageTitle: String?): String? = pageTitle
        ?.replace(Regex("""^\(\d+\+?\) """), "")
        ?.removeSuffix(" - YouTube")
        ?.takeIf { it.isNotBlank() && it != "YouTube" }

    private fun isMainSite(uri: URI) =
        uri.host?.lowercase().let { it == "www.youtube.com" || it == "m.youtube.com" }

    fun isYouTubeHost(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return h == "youtube.com" || h.endsWith(".youtube.com")
    }

    /**
     * True once Google's sign-in has ended on YouTube itself. /signin and accounts.youtube.com come
     * before that and set the login cookies, so they do not count.
     */
    fun isSignInFinished(url: String?): Boolean {
        val uri = runCatching { URI(url.orEmpty()) }.getOrNull() ?: return false
        return isMainSite(uri) && uri.path != "/signin"
    }

    private fun fromLink(link: String): String? {
        val uri = runCatching { URI(link) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        val path = uri.path.orEmpty().trim('/').split('/')
        val query = parseQuery(uri.rawQuery)

        val videoId = when {
            host == "youtu.be" -> path[0]
            !isYouTubeHost(host) -> return null
            path[0] == "watch" -> query["v"]
            path[0] in VIDEO_PATHS -> path.getOrNull(1)
            else -> null
        }
        if (videoId != null) {
            if (!VIDEO_ID.matches(videoId)) return null
            val extras = listOf("list", "t").mapNotNull { key ->
                query[key]?.let { "&$key=${encode(it)}" }
            }
            return "${HOME}watch?v=$videoId${extras.joinToString("")}"
        }
        if (host == "youtu.be") return null
        // Playlists, channels and so on: same page, on the desktop site.
        val rawQuery = uri.rawQuery?.let { "?$it" }.orEmpty()
        return HOME + uri.rawPath.orEmpty().trimStart('/') + rawQuery
    }

    private fun parseQuery(raw: String?): Map<String, String> =
        raw.orEmpty().split('&').filter { '=' in it }.associate {
            it.substringBefore('=') to
                runCatching { URLDecoder.decode(it.substringAfter('='), "UTF-8") }.getOrDefault("")
        }

    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")
}
