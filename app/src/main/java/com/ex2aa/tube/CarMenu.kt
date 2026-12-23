package com.ex2aa.tube

import android.content.Context
import android.media.MediaDescription
import android.media.browse.MediaBrowser.MediaItem

/**
 * The lists on Android Auto's own music screen, which may be used while driving. Android Auto draws
 * it: it can hold titles, covers and buttons, but no video.
 */
object CarMenu {
    const val ROOT = "root"

    /** For callers that only want something to resume by themselves. We never start on our own. */
    const val EMPTY = "empty"

    /** Android Auto shows at most four tabs. */
    private enum class Tab(val title: Int, val videos: (Library) -> List<Video>) {
        CONTINUE(R.string.continue_watching, { library -> library.history.filter { !it.finished } }),
        QUEUE(R.string.queue, { it.queue }),
        FAVORITES(R.string.favorites, { it.favorites }),
        HISTORY(R.string.history, { it.history }),
    }

    val lists get() = Tab.entries.map { it.name }

    /** Null for a list that does not exist. */
    fun children(context: Context, library: Library, parentId: String): List<MediaItem>? = when (parentId) {
        EMPTY -> emptyList()
        ROOT -> Tab.entries.map {
            val about = MediaDescription.Builder().setMediaId(it.name).setTitle(context.getString(it.title))
            MediaItem(about.build(), MediaItem.FLAG_BROWSABLE)
        }
        else -> Tab.entries.find { it.name == parentId }?.videos?.invoke(library)?.map {
            val about = MediaDescription.Builder().setMediaId(it.id).setTitle(it.title)
                .setIconUri(Thumbnails.uri(it.id))
            MediaItem(about.build(), MediaItem.FLAG_PLAYABLE)
        }
    }

    fun find(library: Library, id: String?): Video? = all(library).find { it.id == id }

    /** For the voice assistant: the first known video with every spoken word in its title. */
    fun search(library: Library, spoken: String): Video? {
        val words = spoken.lowercase().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return null
        return all(library).find { video -> words.all { it in video.title.lowercase() } }
    }

    // History first: it knows how far each video was watched.
    private fun all(library: Library) = library.history + library.queue + library.favorites
}
