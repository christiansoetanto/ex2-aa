package com.ex2aa.tube

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Video covers for the car's music screen, which only accepts pictures from the phone itself.
 * Private, except to the apps that [allow] lets in.
 */
class Thumbnails : ContentProvider() {
    override fun onCreate() = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val id = uri.lastPathSegment
        if (mode != "r" || uri.pathSegments.size != 2 || !YouTubeLinks.isVideoId(id)) {
            throw FileNotFoundException(uri.toString())
        }
        val file = File(requireContext().cacheDir, "cover-$id.jpg")
        if (!file.exists()) {
            try {
                download(id!!, file)
            } catch (e: IOException) {
                throw FileNotFoundException("No cover for $id: $e")
            }
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private fun download(id: String, target: File) {
        val connection = URL("https://i.ytimg.com/vi/$id/hqdefault.jpg").openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        val full = try {
            connection.inputStream.use { BitmapFactory.decodeStream(it) }
        } finally {
            connection.disconnect()
        } ?: throw IOException("Not a picture")
        val cover = withoutBars(full)
        // Written aside first, so nobody reads half a file.
        val partial = File.createTempFile("cover", null, target.parentFile)
        partial.outputStream().use { cover.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        if (!partial.renameTo(target)) throw IOException("Could not store the cover")
    }

    override fun getType(uri: Uri) = "image/jpeg"
    override fun query(uri: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<String>?) = 0
    override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0

    companion object {
        private const val TIMEOUT_MS = 8_000
        private val ALL = Uri.parse("content://com.ex2aa.tube.thumbnails/cover")

        fun uri(videoId: String): Uri = ALL.buildUpon().appendPath(videoId).build()

        fun allow(context: Context, packageName: String) = context.grantUriPermission(
            packageName, ALL,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
        )

        /** YouTube pads this size to 4:3 with black bars. */
        internal fun withoutBars(full: Bitmap): Bitmap {
            val height = full.width * 9 / 16
            if (height >= full.height) return full
            return Bitmap.createBitmap(full, 0, (full.height - height) / 2, full.width, height)
        }
    }
}
