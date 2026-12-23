package com.ex2aa.tube

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

data class Video(
    val id: String,
    val title: String,
    val positionSec: Int = 0,
    val durationSec: Int = 0,
) {
    val finished get() = durationSec > 0 && positionSec >= durationSec - 10

    /** Where to pick up again: from the start if it was barely begun or already finished. */
    val resumeSec get() = if (finished || positionSec < 10) 0 else positionSec
}

/** History, favourites, queue and settings. Stored only on this phone. */
class Library(private val prefs: SharedPreferences) {
    var history by mutableStateOf(read("history"))
        private set
    var favorites by mutableStateOf(read("favorites"))
        private set
    var queue by mutableStateOf(read("queue"))
        private set
    var desktopSite by mutableStateOf(prefs.getBoolean("desktopSite", true))
        private set
    var keepAudio by mutableStateOf(prefs.getBoolean("keepAudio", true))
        private set

    /** Null until a YouTube page has told us. */
    var signedIn by mutableStateOf(
        if (prefs.contains("signedIn")) prefs.getBoolean("signedIn", false) else null
    )
        private set

    val continueWatching: Video? get() = history.firstOrNull { !it.finished }

    fun watched(video: Video) {
        val old = history.find { it.id == video.id }
        // Ads report their own, shorter length under the video's title. Do not let them overwrite
        // the real position.
        if (old != null && video.durationSec < old.durationSec) return
        history = (listOf(video) + history.filter { it.id != video.id }).take(MAX_HISTORY)
        write("history", history)
    }

    fun isFavorite(id: String?) = favorites.any { it.id == id }

    fun toggleFavorite(video: Video) {
        favorites = if (isFavorite(video.id)) favorites.filter { it.id != video.id }
        else listOf(video) + favorites
        write("favorites", favorites)
    }

    fun enqueue(video: Video) {
        queue = queue.filter { it.id != video.id } + video
        write("queue", queue)
    }

    fun removeFromQueue(id: String) {
        queue = queue.filter { it.id != id }
        write("queue", queue)
    }

    fun removeFromHistory(id: String) {
        history = history.filter { it.id != id }
        write("history", history)
    }

    fun clearHistory() {
        history = emptyList()
        write("history", history)
    }

    fun useDesktopSite(value: Boolean) {
        desktopSite = value
        prefs.edit { putBoolean("desktopSite", value) }
    }

    fun keepAudio(value: Boolean) {
        keepAudio = value
        prefs.edit { putBoolean("keepAudio", value) }
    }

    fun signedIn(value: Boolean) {
        signedIn = value
        prefs.edit { putBoolean("signedIn", value) }
    }

    private fun write(key: String, videos: List<Video>) {
        val json = JSONArray(videos.map {
            JSONObject().put("id", it.id).put("title", it.title)
                .put("position", it.positionSec).put("duration", it.durationSec)
        })
        prefs.edit { putString(key, json.toString()) }
    }

    private fun read(key: String): List<Video> = runCatching {
        val json = JSONArray(prefs.getString(key, "[]"))
        List(json.length()) {
            val o = json.getJSONObject(it)
            Video(o.getString("id"), o.getString("title"), o.optInt("position"), o.optInt("duration"))
        }
    }.getOrDefault(emptyList())

    private companion object {
        const val MAX_HISTORY = 50
    }
}
