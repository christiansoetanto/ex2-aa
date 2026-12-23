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

    fun isYouTubeHost(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return h == "youtube.com" || h.endsWith(".youtube.com")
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
